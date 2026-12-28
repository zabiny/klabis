import {type ReactElement, useState} from 'react';
import {useNavigate} from 'react-router-dom';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import type {GetFeeTypeResource} from '../../api';
import {labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import {Pencil, Save, Trash2} from 'lucide-react';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {Button, DetailRow, PageHeader, SectionCard} from '../../components/UI';
import {RulesTable} from '../../components/membership-fees/RulesTable.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type FeeTypeDetail = GetFeeTypeResource;

const FeeTypeDetailContent = ({resourceData}: {resourceData: FeeTypeDetail}): ReactElement => {
    usePageTitle(resourceData.name);
    const navigate = useNavigate();
    const [isEditing, setIsEditing] = useState(false);
    const deleteFeeTypeAction = halResource(resourceData).template('deleteFeeType');
    const deleteDialog = useTemplateDialog({
        onSubmitSuccess: () => navigate('/membership-fee-types', {replace: true}),
    });

    const editTemplate = resourceData._templates?.editFeeType ?? null;

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                breadcrumbs={<BackLink parent={{path: '/membership-fee-types', title: labels.nav['membership-fees']}}/>}
                title={resourceData.name}
                actions={!isEditing && (editTemplate || deleteFeeTypeAction) && (
                    <>
                        {editTemplate && (
                            <Button
                                type="button"
                                variant="secondary"
                                onClick={() => setIsEditing(true)}
                                startIcon={<Pencil className="w-4 h-4"/>}
                            >
                                {labels.buttons.edit}
                            </Button>
                        )}
                        {deleteFeeTypeAction && (
                            <Button
                                type="button"
                                variant="danger-ghost"
                                onClick={() => deleteDialog.open(deleteFeeTypeAction, {
                                    title: (template) => template.title ?? labels.templates.deleteMembershipFeeType,
                                })}
                                startIcon={<Trash2 className="w-4 h-4"/>}
                            >
                                {labels.templates.deleteMembershipFeeType}
                            </Button>
                        )}
                    </>
                )}
            />

            <SectionCard title={labels.sections.basicInfo}>
                {!isEditing ? (
                    <dl className="grid grid-cols-1 gap-x-5 sm:grid-cols-2">
                        <DetailRow label={labels.membershipFees.feeTypeName}>{resourceData.name}</DetailRow>
                        <DetailRow label={labels.fields.yearlyFee}>
                            <span className="num">{formatMoney(resourceData.yearlyFee)}</span>
                        </DetailRow>
                    </dl>
                ) : (
                    editTemplate && (
                        <HalFormDisplay
                            template={editTemplate}
                            templateName="editFeeType"
                            resourceData={resourceData}
                            onClose={() => setIsEditing(false)}
                            successMessage={labels.ui.savedSuccessfully}
                            submitButtonLabel={labels.buttons.saveChanges}
                            submitIcon={<Save className="w-4 h-4"/>}
                            navigateOnSuccess={false}
                        />
                    )
                )}
            </SectionCard>

            <HalSubresourceProvider subresourceLinkName="rules">
                <RulesTable/>
            </HalSubresourceProvider>

            {deleteDialog.dialog}
        </div>
    );
};

export const MembershipFeeTypeDetailPage = (): ReactElement => (
    <HalPageGate<FeeTypeDetail>>
        {(resourceData) => <FeeTypeDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
