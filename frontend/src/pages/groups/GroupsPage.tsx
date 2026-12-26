import {type ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {TableCell} from '../../components/KlabisTable';
import {Button, Card} from '../../components/UI';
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
        <div className="flex flex-col gap-4">
            <h2 className="text-xs uppercase font-semibold text-text-secondary">
                {labels.sections.pendingInvitations}
            </h2>
            <Card className="p-0 overflow-hidden">
                <table className="w-full text-sm">
                    <tbody>
                    {invitations.map((invitation) => {
                        const acceptLink = invitation._links?.accept;
                        const rejectAction = halResource(invitation).template('rejectInvitation');
                        return (
                        <tr key={invitation.invitationId}
                            className="border-b border-border last:border-0">
                            <td className="px-4 py-3 text-text-primary">
                                <div className="font-medium">{invitation.groupName}</div>
                                {invitation.invitedByName && (
                                    <div className="text-text-secondary">
                                        {labels.groupDelegation.invitedBy} {invitation.invitedByName}
                                    </div>
                                )}
                                {invitation.owners && invitation.owners.length > 0 && (
                                    <div className="text-text-secondary">
                                        {labels.groupDelegation.invitationOwners} {invitation.owners.join(', ')}
                                    </div>
                                )}
                                <DelegatedAuthoritiesNotice
                                    authorities={invitation.delegatedAuthorities}
                                    audience="invitee"
                                />
                            </td>
                            <td className="px-4 py-3 text-right">
                                <div className="flex justify-end gap-2">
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
                                            variant="danger"
                                            size="sm"
                                            onClick={() => rejectDialog.open(rejectAction)}
                                            startIcon={<X className="w-4 h-4"/>}
                                        >
                                            {labels.buttons.reject}
                                        </Button>
                                    )}
                                </div>
                            </td>
                        </tr>
                        );
                    })}
                    </tbody>
                </table>
            </Card>
            {rejectDialog.dialog}
        </div>
    );
};

const GroupsPageContent = (): ReactElement => {
    usePageTitle(labels.sections.groups);
    const {navigateToResource} = useHalPageData();

    return (
        <div className="flex flex-col gap-8">
            <h1 className="text-3xl font-bold text-text-primary">{labels.sections.groups}</h1>

            <PendingInvitationsSection/>

            <div className="flex flex-col gap-4">
                <div className="flex items-center justify-between">
                    <h2 className="text-xl font-bold text-text-primary">{labels.sections.groupsList}</h2>
                    <HalFormButton name="createGroup" modal={true} fieldsFactory={groupFormFieldsFactory}/>
                </div>
                <HalEmbeddedTable<GroupSummary>
                    tableId="groups.free"
                    defaultOrderBy="name"
                    onRowClick={navigateToResource}
                    emptyMessage={labels.ui.noOwnGroups}
                >
                    <TableCell sortable column="name">{labels.fields.name}</TableCell>
                </HalEmbeddedTable>
            </div>
        </div>
    );
};

export const GroupsPage = (): ReactElement => (
    <HalPageGate>
        {() => <GroupsPageContent/>}
    </HalPageGate>
);
