import {type ReactElement, useMemo, useState} from 'react';
import {useNavigate} from 'react-router-dom';
import {Badge, Button, Tooltip} from '../../components/UI';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {createMemberFilteredFactory} from '../../components/KlabisFieldsFactory.tsx';
import type {
    GetTrainingGroupResource,
} from '../../api';
import {labels} from '../../localization';
import {halResource, type HalTemplateAction} from '../../api/halResource';
import {Pencil, Trash2, UserPlus} from 'lucide-react';
import {GroupDetailHeader} from '../../components/groups/GroupDetailHeader.tsx';
import {GroupEditCard} from '../../components/groups/GroupEditCard.tsx';
import {GroupLeadersCard} from '../../components/groups/GroupLeadersCard.tsx';
import {GroupMembersSection} from '../../components/groups/GroupMembersSection.tsx';
import {memberIdsOf} from '../../components/groups/memberIds.ts';
import {MemberRowWithRemove} from '../../components/groups/MemberRowWithRemove.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

const TrainingGroupDetailContent = ({resourceData}: {resourceData: GetTrainingGroupResource}): ReactElement => {
    usePageTitle(resourceData.name);
    const navigate = useNavigate();
    const [isEditing, setIsEditing] = useState(false);

    const editTemplate = resourceData._templates?.updateTrainingGroup ?? null;

    const trainers = resourceData.trainers ?? [];
    const members = resourceData.members ?? [];

    const editResourceData = useMemo(
        () => ({...resourceData, trainers: memberIdsOf(resourceData.trainers)}),
        [resourceData],
    );

    const trainingGroup = resourceData;
    const trainingGroupActions = halResource(trainingGroup);
    const addMemberAction = trainingGroupActions.template('addTrainingGroupMember');
    const addTrainerAction = trainingGroupActions.template('addTrainer');
    const deleteTrainingGroupAction = trainingGroupActions.template('deleteTrainingGroup');

    const actionDialog = useTemplateDialog();

    const openAddMember = (action: HalTemplateAction) => {
        // A trainer is never a trainee of the group they train, so the picker must not offer them.
        const nonTraineeIds = [...memberIdsOf(members), ...memberIdsOf(trainers)];
        actionDialog.open(action, {fieldsFactory: createMemberFilteredFactory(nonTraineeIds)});
    };

    const openAddTrainer = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            successMessage: labels.ui.savedSuccessfully,
            fieldsFactory: createMemberFilteredFactory(memberIdsOf(trainers)),
        });
    };

    const openDeleteTrainingGroup = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            title: (template) => template.title ?? labels.templates.deleteTrainingGroup,
            onSubmitSuccess: () => navigate('/training-groups', {replace: true}),
        });
    };

    const openRemoveMember = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            title: (template) => template.title ?? labels.templates.removeTrainingGroupMember,
        });
    };

    const openMoveMember = (action: HalTemplateAction) => {
        actionDialog.open(action, {
            title: (template) => template.title ?? labels.templates.moveTrainingGroupMember,
            successMessage: labels.ui.savedSuccessfully,
        });
    };

    const showTrainers = trainers.length > 0 || !!addTrainerAction;

    return (
        <div className="flex flex-col gap-4">
            <GroupDetailHeader
                parent={{path: '/training-groups', title: labels.nav['training-groups']}}
                actions={(
                    <>
                        {editTemplate && !isEditing && (
                            <Button
                                variant="secondary"
                                onClick={() => setIsEditing(true)}
                                startIcon={<Pencil className="w-4 h-4"/>}
                            >
                                {labels.templates.updateTrainingGroup}
                            </Button>
                        )}
                        {deleteTrainingGroupAction && (
                            <Button
                                variant="danger-ghost"
                                onClick={() => openDeleteTrainingGroup(deleteTrainingGroupAction)}
                                startIcon={<Trash2 className="w-4 h-4"/>}
                            >
                                {labels.templates.deleteTrainingGroup}
                            </Button>
                        )}
                    </>
                )}
                title={resourceData.name}
                meta={resourceData.ageRange && (
                    <span className="text-sm text-text-muted">{labels.fields.ageRange}: {resourceData.ageRange.minAge}–{resourceData.ageRange.maxAge}</span>
                )}
            />

            {isEditing && editTemplate && (
                <GroupEditCard
                    template={editTemplate}
                    templateName="updateTrainingGroup"
                    resourceData={editResourceData}
                    onClose={() => setIsEditing(false)}
                />
            )}

            <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-3">
                {showTrainers && (
                    <div className={`min-w-0 ${resourceData.members ? 'lg:col-start-3 lg:row-start-1' : 'lg:col-span-3'}`}>
                        <GroupLeadersCard
                            title={labels.sections.trainingGroupTrainers}
                            addLabel={labels.templates.addTrainer}
                            addIcon={<UserPlus className="w-4 h-4"/>}
                            onAdd={addTrainerAction ? () => openAddTrainer(addTrainerAction) : undefined}
                        >
                            {trainers.map((trainer) => {
                                const removeTrainerAction = halResource(trainer).template('removeTrainer');
                                const canRemove = removeTrainerAction !== undefined && trainer._links?.self !== undefined;
                                return (
                                    <MemberRowWithRemove
                                        key={trainer.memberId}
                                        memberLink={trainer._links?.member}
                                        removeAriaLabel={labels.templates.removeTrainer}
                                        onRemove={canRemove && removeTrainerAction ? () => actionDialog.open(removeTrainerAction) : undefined}
                                    />
                                );
                            })}
                        </GroupLeadersCard>
                    </div>
                )}

                {resourceData.members && (
                    <GroupMembersSection
                        className={showTrainers ? 'lg:col-span-2 lg:col-start-1 lg:row-start-1' : 'lg:col-span-3'}
                        title={labels.sections.trainingGroupMembers}
                        searchPlaceholder={labels.trainingGroupMembership.searchTraineesPlaceholder}
                        searchAriaLabel={labels.trainingGroupMembership.searchTrainees}
                        actions={addMemberAction && (
                            <Button
                                variant="primary"
                                onClick={() => openAddMember(addMemberAction)}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.addTrainingGroupMember}
                            </Button>
                        )}
                        members={members}
                        toRow={(member) => {
                            const removeMemberAction = halResource(member).template('removeTrainingGroupMember');
                            const canRemove = removeMemberAction !== undefined && member._links?.self !== undefined;
                            const moveMemberAction = halResource(member).template('moveTrainingGroupMember');
                            const range = resourceData.ageRange;
                            const showOutsideAge = member.outsideAgeRange === true;
                            return {
                                memberId: member.memberId ?? '',
                                member,
                                badge: showOutsideAge ? (
                                    <Tooltip content={member.ageThisYear != null && range
                                        ? labels.trainingGroupMembership.outsideAgeRangeTooltip(member.ageThisYear, range.minAge ?? 0, range.maxAge ?? 0)
                                        : labels.trainingGroupMembership.outsideAgeRange}>
                                        <Badge variant="warning" size="sm">{labels.trainingGroupMembership.outsideAgeRange}</Badge>
                                    </Tooltip>
                                ) : undefined,
                                joinedAt: member.joinedAt ?? '',
                                memberLink: member._links?.member,
                                removeAriaLabel: labels.templates.removeTrainingGroupMember,
                                moveAriaLabel: labels.templates.moveTrainingGroupMember,
                                onMove: moveMemberAction ? () => openMoveMember(moveMemberAction) : undefined,
                                onRemove: canRemove && removeMemberAction ? () => openRemoveMember(removeMemberAction) : undefined,
                            };
                        }}
                    />
                )}
            </div>

            {actionDialog.dialog}
        </div>
    );
};

export const TrainingGroupDetailPage = (): ReactElement => (
    <HalPageGate<GetTrainingGroupResource>>
        {(resourceData) => <TrainingGroupDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
