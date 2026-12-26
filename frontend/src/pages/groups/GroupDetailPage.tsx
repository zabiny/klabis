import {type ReactElement, useState} from 'react';
import {useNavigate} from 'react-router-dom';
import {Button, Card} from '../../components/UI';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {createMemberFilteredFactory} from '../../components/KlabisFieldsFactory.tsx';
import type {
    GetGroupResource,
    HalFormsTemplate,
} from '../../api';
import {halResource, type HalTemplateAction} from '../../api/halResource';
import {labels} from '../../localization';
import {Ban, Crown, LogOut, Pencil, Trash2, Undo2, UserPlus} from 'lucide-react';
import {GroupDetailHeader} from '../../components/groups/GroupDetailHeader.tsx';
import {GroupEditCard} from '../../components/groups/GroupEditCard.tsx';
import {GroupLeadersCard} from '../../components/groups/GroupLeadersCard.tsx';
import {GroupMembersSection} from '../../components/groups/GroupMembersSection.tsx';
import {memberIdsOf} from '../../components/groups/memberIds.ts';
import {
    DelegatedAuthoritiesNotice,
    DelegatedAuthoritiesReadOnly,
} from '../../components/groups/DelegatedAuthorities.tsx';
import {MemberRowWithRemove} from '../../components/groups/MemberRowWithRemove.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {FulltextSearchInput} from '../../components/UI/FulltextSearchInput.tsx';
import {formatPersonName, hasPersonName} from '../../components/members/formatPersonName.ts';
import {matchesNameSearch} from '../../utils/nameSearch.ts';

// Spring HATEOAS does not emit properties for DELETE affordances. The backend does
// accept a reason body — inject the property client-side so the form renders the field.
const withReasonProperty = (template: HalFormsTemplate, prompt: string = labels.fields.reason): HalFormsTemplate => {
    const hasReason = template.properties.some(p => p.name === 'reason');
    return {
        ...template,
        properties: hasReason
            ? template.properties.map(p => p.name === 'reason' ? {...p, prompt} : p)
            : [...template.properties, {name: 'reason', prompt, type: 'textarea', required: false}],
    };
};

const GroupDetailContent = ({resourceData}: {resourceData: GetGroupResource}): ReactElement => {
    usePageTitle(resourceData.name);
    const navigate = useNavigate();
    const [isEditingName, setIsEditingName] = useState(false);

    const editTemplate = resourceData._templates?.updateGroup ?? null;

    const [invitationSearch, setInvitationSearch] = useState('');

    const pendingInvitations = resourceData.pendingInvitations ?? [];
    const visibleInvitations = pendingInvitations.filter(
        i => matchesNameSearch(invitationSearch, i.firstName, i.lastName),
    );

    const group = resourceData;
    const groupActions = halResource(group);
    const addMemberAction = groupActions.template('addGroupMember');
    const inviteMemberAction = groupActions.template('inviteMember');
    const addOwnerAction = groupActions.template('addGroupOwner');
    const deleteGroupAction = groupActions.template('deleteGroup');
    const leaveGroupAction = groupActions.template('removeGroupMember');

    const actionDialog = useTemplateDialog();

    const openAddMember = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            successMessage: labels.ui.savedSuccessfully,
            fieldsFactory: createMemberFilteredFactory(memberIdsOf(resourceData.members)),
        });
    };

    const openInviteMember = (action: HalTemplateAction) => {
        const unavailableIds = [
            ...memberIdsOf(resourceData.members),
            ...memberIdsOf(resourceData.owners),
            ...memberIdsOf(pendingInvitations),
        ];
        actionDialog.open(action, {fieldsFactory: createMemberFilteredFactory(unavailableIds)});
    };

    const openDeleteGroup = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            title: (template) => template.title ?? labels.templates.deleteGroup,
            onSubmitSuccess: () => navigate('/groups', {replace: true}),
        });
    };

    const openReturnOwnerToMembers = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            title: labels.templates.removeGroupOwner,
            note: <span className="text-sm text-text-secondary">{labels.templates.removeGroupOwnerStaysAsMember}</span>,
        });
    };

    const openRemoveMember = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            title: (template) => template.title ?? labels.templates.removeGroupMember,
            template: withReasonProperty(action.template, labels.fields.removalReason),
        });
    };

    // The backend sends the caller's own removeGroupMember on the group when the caller is a member but not
    // an owner. It means "leave this group", so it is rendered under its own label.
    const openLeaveGroup = () => {
        if (!leaveGroupAction) return;
        actionDialog.open(leaveGroupAction, {
            title: labels.templates.leaveGroup,
            template: withReasonProperty(leaveGroupAction.template, labels.fields.leaveReason),
            note: <span className="text-sm text-text-secondary">{labels.templates.leaveGroupConfirm}</span>,
            navigateOnSuccess: false,
            onSubmitSuccess: () => navigate('/groups', {replace: true}),
        });
    };

    const openCancelInvitation = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            navigateOnSuccess: false,
            title: (current) => current.title ?? labels.templates.cancelInvitation,
            successMessage: labels.ui.savedSuccessfully,
            template: withReasonProperty(action.template),
        });
    };

    return (
        <div className="flex flex-col gap-8">
            <GroupDetailHeader
                parent={{path: '/groups', title: labels.nav.groups}}
                actions={(
                    <>
                        {editTemplate && !isEditingName && (
                            <Button
                                variant="secondary"
                                onClick={() => setIsEditingName(true)}
                                startIcon={<Pencil className="w-4 h-4"/>}
                            >
                                {labels.templates.updateGroup}
                            </Button>
                        )}
                        {deleteGroupAction && (
                            <Button
                                variant="danger"
                                onClick={() => openDeleteGroup(deleteGroupAction)}
                                startIcon={<Trash2 className="w-4 h-4"/>}
                            >
                                {labels.templates.deleteGroup}
                            </Button>
                        )}
                        {leaveGroupAction && (
                            <Button
                                variant="secondary"
                                onClick={openLeaveGroup}
                                startIcon={<LogOut className="w-4 h-4"/>}
                            >
                                {labels.templates.leaveGroup}
                            </Button>
                        )}
                    </>
                )}
            >
                <div className="flex flex-col gap-2">
                    <h1 className="text-3xl font-bold text-text-primary">{resourceData.name}</h1>
                    <DelegatedAuthoritiesNotice authorities={resourceData.delegatedAuthorities} audience="owners"/>
                </div>
            </GroupDetailHeader>

            {isEditingName && editTemplate && (
                <GroupEditCard
                    template={editTemplate}
                    templateName="updateGroup"
                    resourceData={resourceData}
                    onClose={() => setIsEditingName(false)}
                >
                    <DelegatedAuthoritiesReadOnly authorities={resourceData.delegatedAuthorities}/>
                </GroupEditCard>
            )}

            <hr className="border-border"/>

            {(resourceData.owners && resourceData.owners.length > 0 || addOwnerAction) && (
                <GroupLeadersCard
                    title={labels.sections.groupOwners}
                    addLabel={labels.templates.addOwner}
                    addIcon={<Crown className="w-4 h-4"/>}
                    onAdd={addOwnerAction ? () => actionDialog.open(addOwnerAction) : undefined}
                >
                    {(resourceData.owners ?? []).map((owner) => {
                        const removeOwnerAction = halResource(owner).template('removeGroupOwner');
                        return (
                            <MemberRowWithRemove
                                key={owner.memberId}
                                memberLink={owner._links?.member}
                                member={hasPersonName(owner) ? owner : undefined}
                                removeAriaLabel={labels.templates.removeGroupOwner}
                                removeIcon={<Undo2 className="w-4 h-4"/>}
                                onRemove={removeOwnerAction ? () => openReturnOwnerToMembers(removeOwnerAction) : undefined}
                            />
                        );
                    })}
                </GroupLeadersCard>
            )}

            {pendingInvitations.length > 0 && (
                <Card className="p-6">
                    <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">
                        {labels.sections.pendingInvitations}
                    </h3>
                    <div className="mb-4">
                        <FulltextSearchInput
                            value={invitationSearch}
                            onChange={setInvitationSearch}
                            placeholder={labels.groupSearch.placeholder}
                            ariaLabel={labels.groupSearch.searchInvitations}
                            minChars={1}
                        />
                    </div>
                    <ul className="flex flex-col gap-2">
                        {visibleInvitations.map((invitation) => {
                            const cancelInvitationAction = halResource(invitation).template('cancelInvitation');
                            return (
                                <li key={invitation.invitationId} className="flex items-center justify-between text-sm text-text-primary">
                                    <span>
                                        {hasPersonName(invitation) ? formatPersonName(invitation) : invitation.invitationId}
                                    </span>
                                    {cancelInvitationAction && (
                                        <Button
                                            variant="ghost"
                                            size="sm"
                                            className="text-red-600"
                                            aria-label={labels.templates.cancelInvitation}
                                            onClick={() => openCancelInvitation(cancelInvitationAction)}
                                        >
                                            <Ban className="w-4 h-4"/>
                                            <span className="ml-1">{labels.templates.cancelInvitation}</span>
                                        </Button>
                                    )}
                                </li>
                            );
                        })}
                    </ul>
                </Card>
            )}

            <GroupMembersSection
                title={labels.sections.groupMembers}
                searchPlaceholder={labels.groupSearch.placeholder}
                searchAriaLabel={labels.groupSearch.searchMembers}
                actions={(
                    <div className="flex gap-2">
                        {inviteMemberAction && (
                            <Button
                                variant="secondary"
                                onClick={() => openInviteMember(inviteMemberAction)}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.inviteMember}
                            </Button>
                        )}
                        {addMemberAction && (
                            <Button
                                variant="primary"
                                onClick={() => openAddMember(addMemberAction)}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.addGroupMember}
                            </Button>
                        )}
                    </div>
                )}
                members={resourceData.members ?? []}
                toRow={(member) => {
                    const removeMemberAction = halResource(member).template('removeGroupMember');
                    return {
                        memberId: member.memberId ?? '',
                        joinedAt: member.joinedAt ?? '',
                        memberLink: member._links?.member,
                        member: hasPersonName(member) ? member : undefined,
                        removeAriaLabel: labels.templates.removeGroupMember,
                        onRemove: removeMemberAction ? () => openRemoveMember(removeMemberAction) : undefined,
                    };
                }}
            />

            {actionDialog.dialog}
        </div>
    );
};

export const GroupDetailPage = (): ReactElement => (
    <HalPageGate<GetGroupResource>>
        {(resourceData) => <GroupDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
