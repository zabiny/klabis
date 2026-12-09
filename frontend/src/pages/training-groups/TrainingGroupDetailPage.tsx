import {type ReactElement, useMemo, useState} from 'react';
import {Link, useNavigate} from 'react-router-dom';
import {Badge, Button, Card, Tooltip} from '../../components/UI';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {createMemberFilteredFactory} from '../../components/KlabisFieldsFactory.tsx';
import type {
    GetTrainingGroupMembersItemResource,
    GetTrainingGroupResource,
    GetTrainingGroupTrainersItemResource,
    HalFormsTemplate,
} from '../../api';
import {labels} from '../../localization';
import {halResource, type HalTemplateAction} from '../../api/halResource';
import {Pencil, Trash2, UserPlus} from 'lucide-react';
import {GroupMembersTable} from '../../components/groups/GroupMembersTable.tsx';
import {MemberRowWithRemove} from '../../components/groups/MemberRowWithRemove.tsx';
import {FulltextSearchInput} from '../../components/UI/FulltextSearchInput.tsx';
import {matchesNameSearch} from '../../utils/nameSearch.ts';
import {HalPageGate} from '../HalPageGate.tsx';

const TrainingGroupDetailContent = ({resourceData}: {resourceData: GetTrainingGroupResource}): ReactElement => {
    const navigate = useNavigate();
    const [isEditing, setIsEditing] = useState(false);
    const [traineeSearch, setTraineeSearch] = useState('');

    const editTemplate = resourceData._templates?.updateTrainingGroup ?? null;

    const trainers = useMemo<GetTrainingGroupTrainersItemResource[]>(() => resourceData.trainers ?? [], [resourceData.trainers]);
    const members = useMemo<GetTrainingGroupMembersItemResource[]>(() => resourceData.members ?? [], [resourceData.members]);

    const visibleMembers = useMemo(
        () => members.filter(m => matchesNameSearch(traineeSearch, m.firstName, m.lastName)),
        [members, traineeSearch],
    );

    const trainerIds = useMemo(() => trainers.flatMap(t => t.memberId ? [t.memberId] : []), [trainers]);
    const memberIds = useMemo(() => members.flatMap(m => m.memberId ? [m.memberId] : []), [members]);
    // A trainer is never a trainee of the group they train, so the picker must not offer them.
    const nonTraineeIds = useMemo(() => [...memberIds, ...trainerIds], [memberIds, trainerIds]);

    const editResourceData = useMemo(
        () => ({...resourceData, trainers: trainerIds}) as unknown as Record<string, unknown>,
        [resourceData, trainerIds],
    );

    const addMemberFactory = useMemo(() => createMemberFilteredFactory(nonTraineeIds), [nonTraineeIds]);
    const addTrainerFactory = useMemo(() => createMemberFilteredFactory(trainerIds), [trainerIds]);

    const trainingGroup = resourceData;
    const trainingGroupActions = halResource(trainingGroup);
    const addMemberAction = trainingGroupActions.template('addTrainingGroupMember');
    const addTrainerAction = trainingGroupActions.template('addTrainer');
    const deleteTrainingGroupAction = trainingGroupActions.template('deleteTrainingGroup');

    const addMemberDialog = useTemplateDialog({fieldsFactory: addMemberFactory});
    const removeMemberDialog = useTemplateDialog();
    const addTrainerDialog = useTemplateDialog({fieldsFactory: addTrainerFactory});
    const moveMemberDialog = useTemplateDialog();
    const removeTrainerDialog = useTemplateDialog();
    const deleteDialog = useTemplateDialog({
        onSubmitSuccess: () => navigate('/training-groups'),
    });

    const openRemoveMember = (action: HalTemplateAction) => {
        removeMemberDialog.open(action, {
            title: (template) => template.title ?? labels.templates.removeTrainingGroupMember,
        });
    };

    const openMoveMember = (action: HalTemplateAction) => {
        moveMemberDialog.open(action, {
            title: (template) => template.title ?? labels.templates.moveTrainingGroupMember,
            successMessage: labels.ui.savedSuccessfully,
        });
    };

    const openRemoveTrainer = (action: HalTemplateAction) => {
        removeTrainerDialog.open(action);
    };

    return (
        <div className="flex flex-col gap-8">
            <div>
                <Link to="/training-groups" className="text-sm text-primary hover:text-primary-light">
                    {labels.ui.backToList}
                </Link>
            </div>

            <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                <div>
                    <h1 className="text-3xl font-bold text-text-primary">{resourceData.name}</h1>
                    {resourceData.ageRange && (
                        <p className="text-sm text-text-secondary mt-1">
                            {labels.fields.ageRange}: {resourceData.ageRange.minAge}–{resourceData.ageRange.maxAge}
                        </p>
                    )}
                </div>

                <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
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
                            variant="danger"
                            onClick={() => deleteDialog.open(deleteTrainingGroupAction, {
                                title: (template) => template.title ?? labels.templates.deleteTrainingGroup,
                            })}
                            startIcon={<Trash2 className="w-4 h-4"/>}
                        >
                            {labels.templates.deleteTrainingGroup}
                        </Button>
                    )}
                </div>
            </div>

            {isEditing && editTemplate && (
                <Card className="p-6">
                    <HalFormDisplay
                        template={editTemplate as HalFormsTemplate}
                        templateName="updateTrainingGroup"
                        resourceData={editResourceData}
                        onClose={() => setIsEditing(false)}
                        successMessage={labels.ui.savedSuccessfully}
                        submitButtonLabel={labels.buttons.saveChanges}
                    />
                </Card>
            )}

            <hr className="border-border"/>

            {(trainers.length > 0 || addTrainerAction) && (
                <Card className="p-6">
                    <div className="flex items-center justify-between mb-4">
                        <h3 className="text-xs uppercase font-semibold text-text-secondary">
                            {labels.sections.trainingGroupTrainers}
                        </h3>
                        {addTrainerAction && (
                            <Button
                                variant="secondary"
                                size="sm"
                                onClick={() => addTrainerDialog.open(addTrainerAction, {
                                    successMessage: labels.ui.savedSuccessfully,
                                })}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.addTrainer}
                            </Button>
                        )}
                    </div>
                    <dl>
                        {trainers.map((trainer) => {
                            const removeTrainerAction = halResource(trainer).template('removeTrainer');
                            const canRemove = removeTrainerAction !== undefined && trainer._links?.self !== undefined;
                            return (
                                <MemberRowWithRemove
                                    key={trainer.memberId}
                                    memberId={trainer.memberId ?? ''}
                                    memberLink={trainer._links?.member}
                                    removeAriaLabel={labels.templates.removeTrainer}
                                    onRemove={canRemove && removeTrainerAction ? () => openRemoveTrainer(removeTrainerAction) : undefined}
                                />
                            );
                        })}
                    </dl>
                </Card>
            )}

            <div className="flex flex-col gap-4">
                <div className="flex items-center justify-between">
                    <h2 className="text-xl font-bold text-text-primary">{labels.sections.trainingGroupMembers}</h2>
                    {addMemberAction && (
                        <Button
                            variant="primary"
                            onClick={() => addMemberDialog.open(addMemberAction)}
                            startIcon={<UserPlus className="w-4 h-4"/>}
                        >
                            {labels.templates.addTrainingGroupMember}
                        </Button>
                    )}
                </div>

                {members.length > 0 && (
                    <FulltextSearchInput
                        value={traineeSearch}
                        onChange={setTraineeSearch}
                        placeholder={labels.trainingGroupMembership.searchTraineesPlaceholder}
                        ariaLabel={labels.trainingGroupMembership.searchTrainees}
                        minChars={1}
                    />
                )}

                <GroupMembersTable
                    emptyMessage="Skupina nemá žádné členy."
                    members={visibleMembers.map((member) => {
                        const removeMemberAction = halResource(member).template('removeTrainingGroupMember');
                        const canRemove = removeMemberAction !== undefined && member._links?.self !== undefined;
                        const moveMemberAction = halResource(member).template('moveTrainingGroupMember');
                        const range = resourceData.ageRange;
                        const showOutsideAge = member.outsideAgeRange === true;
                        return {
                            memberId: member.memberId ?? '',
                            memberName: `${member.firstName ?? ''} ${member.lastName ?? ''}`.trim(),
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
                    })}
                />
            </div>

            {addMemberDialog.dialog}
            {removeMemberDialog.dialog}
            {moveMemberDialog.dialog}
            {addTrainerDialog.dialog}
            {removeTrainerDialog.dialog}
            {deleteDialog.dialog}
        </div>
    );
};

export const TrainingGroupDetailPage = (): ReactElement => (
    <HalPageGate<GetTrainingGroupResource>>
        {(resourceData) => <TrainingGroupDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
