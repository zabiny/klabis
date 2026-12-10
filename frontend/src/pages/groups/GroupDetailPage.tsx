import {type ReactElement, useMemo, useState} from 'react';
import {Link, useNavigate} from 'react-router-dom';
import {Button, Card} from '../../components/UI';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {createMemberFilteredFactory} from '../../components/KlabisFieldsFactory.tsx';
import type {
    GetGroupResource,
    HalFormsTemplate,
} from '../../api';
import {halResource, type HalTemplateAction} from '../../api/halResource';
import {labels} from '../../localization';
import {Ban, Crown, LogOut, Pencil, Trash2, Undo2, UserPlus} from 'lucide-react';
import {GroupMembersTable} from '../../components/groups/GroupMembersTable.tsx';
import {
    DelegatedAuthoritiesNotice,
    DelegatedAuthoritiesReadOnly,
    MembersMayInviteNotice,
    MembersMayInviteReadOnly,
} from '../../components/groups/DelegatedAuthorities.tsx';
import {MemberRowWithRemove} from '../../components/groups/MemberRowWithRemove.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {FulltextSearchInput} from '../../components/UI/FulltextSearchInput.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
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
    const navigate = useNavigate();
    const [isEditingName, setIsEditingName] = useState(false);

    const editTemplate = resourceData._templates?.updateGroup ?? null;

    const [memberSearch, setMemberSearch] = useState('');
    const [invitationSearch, setInvitationSearch] = useState('');

    const pendingInvitations = useMemo(() => resourceData.pendingInvitations ?? [], [resourceData.pendingInvitations]);
    const visibleInvitations = useMemo(
        () => pendingInvitations.filter(i => matchesNameSearch(invitationSearch, i.firstName, i.lastName)),
        [pendingInvitations, invitationSearch]
    );
    const visibleMembers = useMemo(
        () => (resourceData.members ?? []).filter(m => matchesNameSearch(memberSearch, m.firstName, m.lastName)),
        [resourceData.members, memberSearch]
    );

    const currentMemberIds = useMemo(
        () => (resourceData.members ?? []).flatMap(m => m.memberId ? [m.memberId] : []),
        [resourceData.members]
    );
    const addMemberFactory = useMemo(() => createMemberFilteredFactory(currentMemberIds), [currentMemberIds]);

    const unavailableForInvitationIds = useMemo(() => {
        const ownerIds = (resourceData.owners ?? []).flatMap(o => o.memberId ? [o.memberId] : []);
        const inviteeIds = pendingInvitations.flatMap(i => i.memberId ? [i.memberId] : []);
        return [...currentMemberIds, ...ownerIds, ...inviteeIds];
    }, [currentMemberIds, resourceData.owners, pendingInvitations]);
    const inviteMemberFactory = useMemo(
        () => createMemberFilteredFactory(unavailableForInvitationIds),
        [unavailableForInvitationIds]
    );

    const group = resourceData;
    const groupActions = halResource(group);
    const addMemberAction = groupActions.template('addGroupMember');
    const inviteMemberAction = groupActions.template('inviteMember');
    const addOwnerAction = groupActions.template('addGroupOwner');
    const deleteGroupAction = groupActions.template('deleteGroup');
    const leaveGroupAction = groupActions.template('removeGroupMember');

    const addMemberDialog = useTemplateDialog({fieldsFactory: addMemberFactory});
    const inviteMemberDialog = useTemplateDialog({fieldsFactory: inviteMemberFactory});
    const addOwnerDialog = useTemplateDialog();
    const removeMemberDialog = useTemplateDialog();
    const removeOwnerDialog = useTemplateDialog();
    const deleteDialog = useTemplateDialog({onSubmitSuccess: () => navigate('/groups')});
    const cancelInvitationDialog = useTemplateDialog({navigateOnSuccess: false});

    const openReturnOwnerToMembers = (action: HalTemplateAction) => {
        removeOwnerDialog.open(action, {
            title: labels.templates.removeGroupOwner,
            note: <span className="text-sm text-text-secondary">{labels.templates.removeGroupOwnerStaysAsMember}</span>,
        });
    };

    const openRemoveMember = (action: HalTemplateAction) => {
        removeMemberDialog.open(action, {
            title: (template) => template.title ?? labels.templates.removeGroupMember,
            template: withReasonProperty(action.template, labels.fields.removalReason),
        });
    };

    // The backend sends the caller's own removeGroupMember on the group when the caller is a member but not
    // an owner. It means "leave this group", so it is rendered under its own label.
    const openLeaveGroup = () => {
        if (!leaveGroupAction) return;
        removeMemberDialog.open(leaveGroupAction, {
            title: labels.templates.leaveGroup,
            template: withReasonProperty(leaveGroupAction.template, labels.fields.leaveReason),
            note: <span className="text-sm text-text-secondary">{labels.templates.leaveGroupConfirm}</span>,
            navigateOnSuccess: false,
            onSubmitSuccess: () => navigate('/groups'),
        });
    };

    const openCancelInvitation = (action: HalTemplateAction) => {
        cancelInvitationDialog.open(action, {
            title: (current) => current.title ?? labels.templates.cancelInvitation,
            successMessage: labels.ui.savedSuccessfully,
            template: withReasonProperty(action.template),
        });
    };

    return (
        <div className="flex flex-col gap-8">
            <div>
                <Link to="/groups" className="text-sm text-primary hover:text-primary-light">
                    {labels.ui.backToList}
                </Link>
            </div>

            <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                <div className="flex flex-col gap-2">
                    <h1 className="text-3xl font-bold text-text-primary">{resourceData.name}</h1>
                    <DelegatedAuthoritiesNotice authorities={resourceData.delegatedAuthorities} audience="owners"/>
                    <MembersMayInviteNotice membersMayInvite={resourceData.membersMayInvite}/>
                </div>

                <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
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
                            onClick={() => deleteDialog.open(deleteGroupAction, {
                                title: (template) => template.title ?? labels.templates.deleteGroup,
                            })}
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
                </div>
            </div>

            {isEditingName && editTemplate && (
                <Card className="p-6">
                    <DelegatedAuthoritiesReadOnly authorities={resourceData.delegatedAuthorities}/>
                    <MembersMayInviteReadOnly membersMayInvite={resourceData.membersMayInvite}/>
                    <HalFormDisplay
                        template={editTemplate}
                        templateName="updateGroup"
                        resourceData={resourceData as unknown as Record<string, unknown>}
                        onClose={() => setIsEditingName(false)}
                        successMessage={labels.ui.savedSuccessfully}
                        submitButtonLabel={labels.buttons.saveChanges}
                    />
                </Card>
            )}

            <hr className="border-border"/>

            {(resourceData.owners && resourceData.owners.length > 0 || addOwnerAction) && (
                <Card className="p-6">
                    <div className="flex items-center justify-between mb-4">
                        <h3 className="text-xs uppercase font-semibold text-text-secondary">
                            {labels.sections.groupOwners}
                        </h3>
                        {addOwnerAction && (
                            <Button
                                variant="secondary"
                                size="sm"
                                onClick={() => addOwnerDialog.open(addOwnerAction)}
                                startIcon={<Crown className="w-4 h-4"/>}
                            >
                                {labels.templates.addOwner}
                            </Button>
                        )}
                    </div>
                    <dl>
                        {(resourceData.owners ?? []).map((owner) => {
                            const removeOwnerAction = halResource(owner).template('removeGroupOwner');
                            return (
                                <MemberRowWithRemove
                                    key={owner.memberId}
                                    memberId={owner.memberId ?? ''}
                                    memberLink={owner._links?.member}
                                    memberName={formatPersonName(owner) || undefined}
                                    removeAriaLabel={labels.templates.removeGroupOwner}
                                    removeIcon={<Undo2 className="w-4 h-4"/>}
                                    onRemove={removeOwnerAction ? () => openReturnOwnerToMembers(removeOwnerAction) : undefined}
                                />
                            );
                        })}
                    </dl>
                </Card>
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
                                        {formatPersonName(invitation) || invitation.invitationId}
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

            <div className="flex flex-col gap-4">
                <div className="flex items-center justify-between">
                    <h2 className="text-xl font-bold text-text-primary">{labels.sections.groupMembers}</h2>
                    <div className="flex gap-2">
                        {inviteMemberAction && (
                            <Button
                                variant="secondary"
                                onClick={() => inviteMemberDialog.open(inviteMemberAction)}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.inviteMember}
                            </Button>
                        )}
                        {addMemberAction && (
                            <Button
                                variant="primary"
                                onClick={() => addMemberDialog.open(addMemberAction, {
                                    successMessage: labels.ui.savedSuccessfully,
                                })}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.addGroupMember}
                            </Button>
                        )}
                    </div>
                </div>

                {(resourceData.members ?? []).length > 0 && (
                    <FulltextSearchInput
                        value={memberSearch}
                        onChange={setMemberSearch}
                        placeholder={labels.groupSearch.placeholder}
                        ariaLabel={labels.groupSearch.searchMembers}
                        minChars={1}
                    />
                )}

                <GroupMembersTable
                    emptyMessage="Skupina nemá žádné členy."
                    members={visibleMembers.map((member) => {
                        const removeMemberAction = halResource(member).template('removeGroupMember');
                        return {
                            memberId: member.memberId ?? '',
                            joinedAt: member.joinedAt ?? '',
                            memberLink: member._links?.member,
                            memberName: formatPersonName(member) || undefined,
                            removeAriaLabel: labels.templates.removeGroupMember,
                            onRemove: removeMemberAction ? () => openRemoveMember(removeMemberAction) : undefined,
                        };
                    })}
                />
            </div>

            {addMemberDialog.dialog}
            {inviteMemberDialog.dialog}
            {addOwnerDialog.dialog}
            {removeMemberDialog.dialog}
            {removeOwnerDialog.dialog}
            {deleteDialog.dialog}
            {cancelInvitationDialog.dialog}
        </div>
    );
};

export const GroupDetailPage = (): ReactElement => (
    <HalPageGate<GetGroupResource>>
        {(resourceData) => <GroupDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
