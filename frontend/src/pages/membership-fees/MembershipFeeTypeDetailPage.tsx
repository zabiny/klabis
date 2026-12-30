import type {ReactElement} from 'react';
import {useNavigate} from 'react-router-dom';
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
import {useInlineEditing} from '../../hooks/useInlineEditing.tsx';

type FeeTypeDetail = GetFeeTypeResource;

const FeeTypeDetailContent = ({resourceData}: {resourceData: FeeTypeDetail}): ReactElement => {
    usePageTitle(resourceData.name);
    const navigate = useNavigate();
    const edit = useInlineEditing(resourceData, 'editFeeType', {submitIcon: <Save className="w-4 h-4"/>});
    const deleteFeeTypeAction = halResource(resourceData).template('deleteFeeType');
    const deleteDialog = useTemplateDialog({
        onSubmitSuccess: () => navigate('/membership-fee-types', {replace: true}),
    });

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                breadcrumbs={<BackLink parent={{path: '/membership-fee-types', title: labels.nav['membership-fees']}}/>}
                title={resourceData.name}
                actions={!edit.isEditing && (edit.action || deleteFeeTypeAction) && (
                    <>
                        {edit.action && (
                            <Button
                                type="button"
                                variant="secondary"
                                onClick={edit.start}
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
                {!edit.isEditing ? (
                    <dl className="grid grid-cols-1 gap-x-5 sm:grid-cols-2">
                        <DetailRow label={labels.membershipFees.feeTypeName}>{resourceData.name}</DetailRow>
                        <DetailRow label={labels.fields.yearlyFee}>
                            <span className="num">{formatMoney(resourceData.yearlyFee)}</span>
                        </DetailRow>
                    </dl>
                ) : edit.form()}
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
