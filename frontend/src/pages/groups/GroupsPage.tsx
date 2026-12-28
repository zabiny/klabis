import {type ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {TableCell} from '../../components/KlabisTable';
import {Button, ListItem, PageHeader, SectionCard} from '../../components/UI';
import type {GetPendingInvitationsItemResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {describeError, labels} from '../../localization';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {toHref} from '../../api/hateoas.ts';
import {halResource} from '../../api/halResource';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {useToast} from '../../contexts/toastContext';
import {Check, X} from 'lucide-react';
import {DelegatedAuthoritiesNotice} from '../../components/groups/DelegatedAuthorities.tsx';
import {groupFormFieldsFactory} from '../../components/groups/groupFormFieldsFactory.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type GroupSummary = components['schemas']['EntityModelGroupSummaryResponse'];

const PendingInvitationsSection = (): ReactElement | null => {
    const {items: invitations} = useHalCollection<GetPendingInvitationsItemResource>('/api/invitations/pending');

    const {mutate} = useAuthorizedMutation({
        method: 'POST',
    });
    const {addToast} = useToast();
    const rejectDialog = useTemplateDialog({navigateOnSuccess: false, title: labels.templates.rejectInvitation});

    if (invitations.length === 0) {
        return null;
    }

    const handleAction = (url: string) => {
        mutate({url}, {onError: (error) => addToast(describeError(error), 'error')});
    };

    return (
        <SectionCard caption title={labels.sections.pendingInvitations}>
            <ul className="divide-y divide-border">
                {invitations.map((invitation) => {
                    const acceptLink = invitation._links?.accept;
                    const rejectAction = halResource(invitation).template('rejectInvitation');
                    return (
                        <li key={invitation.invitationId}
                            className="flex flex-col gap-3 py-3 sm:flex-row sm:items-center sm:justify-between">
                            <div className="min-w-0 text-sm text-text [overflow-wrap:anywhere]">
                                <div className="text-[15px] font-medium">{invitation.groupName}</div>
                                {invitation.invitedByName && (
                                    <div className="text-text-muted">
                                        {labels.groupDelegation.invitedBy} {invitation.invitedByName}
                                    </div>
                                )}
                                {invitation.owners && invitation.owners.length > 0 && (
                                    <div className="text-text-muted">
                                        {labels.groupDelegation.invitationOwners} {invitation.owners.join(', ')}
                                    </div>
                                )}
                                <DelegatedAuthoritiesNotice
                                    authorities={invitation.delegatedAuthorities}
                                    audience="invitee"
                                />
                            </div>
                            <div className="flex flex-none gap-2">
                                {acceptLink && (
                                    <Button
                                        variant="primary"
                                        size="sm"
                                        onClick={() => handleAction(toHref(acceptLink))}
                                        startIcon={<Check className="w-4 h-4"/>}
                                    >
                                        {labels.buttons.accept}
                                    </Button>
                                )}
                                {rejectAction && (
                                    <Button
                                        variant="secondary"
                                        size="sm"
                                        onClick={() => rejectDialog.open(rejectAction)}
                                        startIcon={<X className="w-4 h-4"/>}
                                    >
                                        {labels.buttons.reject}
                                    </Button>
                                )}
                            </div>
                        </li>
                    );
                })}
            </ul>
            {rejectDialog.dialog}
        </SectionCard>
    );
};

const GroupsPageContent = (): ReactElement => {
    usePageTitle(labels.sections.groups);
    const {navigateToResource} = useHalPageData();

    return (
        <div className="flex flex-col gap-4">
            <PageHeader title={labels.sections.groups}/>

            <PendingInvitationsSection/>

            <SectionCard
                flush
                title={labels.sections.groupsList}
                actions={<HalFormButton name="createGroup" modal={true} fieldsFactory={groupFormFieldsFactory}/>}
            >
                <HalEmbeddedTable<GroupSummary>
                    tableId="groups.free"
                    defaultOrderBy="name"
                    onRowClick={navigateToResource}
                    emptyMessage={labels.ui.noOwnGroups}
                    renderMobileItem={(group) => <ListItem title={group.name} chevron/>}
                >
                    <TableCell sortable column="name">{labels.fields.name}</TableCell>
                </HalEmbeddedTable>
            </SectionCard>
        </div>
    );
};

export const GroupsPage = (): ReactElement => (
    <HalPageGate>
        {() => <GroupsPageContent/>}
    </HalPageGate>
);
