import type {ReactElement} from 'react';
import {Pencil} from 'lucide-react';
import {Button, SectionCard} from '../UI';
import {useTemplateDialog} from '../HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import {useLegalGuardians} from '../../hooks/useLegalGuardians.ts';
import type {HalEnvelope, HalResourceLinks} from '../../api';
import {MemberDisplay} from '../members/MemberDisplay.tsx';
import {labels} from '../../localization';

interface LegalGuardiansSectionProps {
    guardiansLink?: HalResourceLinks;
    /** Page resource holding the guardians-replacing template; the edit action is offered only when it has it. */
    resource?: HalEnvelope | null;
    editTemplateName?: string;
    onEditStarted?: () => void;
}

export const LegalGuardiansSection = ({
                                          guardiansLink,
                                          resource,
                                          editTemplateName = '',
                                          onEditStarted,
                                      }: LegalGuardiansSectionProps): ReactElement => {
    const {guardians, isLoading} = useLegalGuardians(guardiansLink);
    const editAction = halResource(resource).template(editTemplateName);
    const editLabel = editAction?.label ?? '';
    const editDialog = useTemplateDialog({
        initialData: {legalGuardians: guardians.map(guardian => ({userId: guardian.userId}))},
    });

    const openEditDialog = () => {
        if (!editAction) return;
        onEditStarted?.();
        editDialog.open(editAction, {
            successMessage: labels.ui.savedSuccessfully,
        });
    };

    return (
        <SectionCard
            caption
            title={labels.sections.legalGuardians}
            actions={editAction && (
                <Button
                    type="button"
                    variant="secondary"
                    size="sm"
                    disabled={isLoading}
                    onClick={openEditDialog}
                    startIcon={<Pencil className="w-4 h-4"/>}
                >
                    {editLabel}
                </Button>
            )}
        >
            {guardians.length === 0 ? (
                <p className="text-sm text-text-muted">{labels.ui.noLegalGuardians}</p>
            ) : (
                <ul className="divide-y divide-border">
                    {guardians.map(guardian => {
                        const link = (guardian._links?.member ?? guardian._links?.legalGuardian) as HalResourceLinks | undefined;
                        return (
                            <li key={guardian.userId} className="flex flex-col py-2 text-[15px] [overflow-wrap:anywhere]">
                                <span>
                                    <MemberDisplay member={guardian} link={link} linkToDetail/>
                                </span>
                                {guardian.email && <span className="text-sm text-text-muted">{guardian.email}</span>}
                                {guardian.phone && <span className="num text-sm text-text-muted">{guardian.phone}</span>}
                            </li>
                        );
                    })}
                </ul>
            )}
            {editDialog.dialog}
        </SectionCard>
    );
};
