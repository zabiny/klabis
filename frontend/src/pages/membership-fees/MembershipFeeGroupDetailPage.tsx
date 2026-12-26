import {type ReactElement, useState} from 'react';
import {embeddedItems} from '../../hooks/useHalCollection.ts';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import type {GetFeeGroupResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {getEnumLabel, labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import {ChevronRight, Pencil, UserPlus, Users} from 'lucide-react';
import {formatDate} from '../../utils/dateUtils.ts';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {Badge, Button} from '../../components/UI';
import {RulesTable} from '../../components/membership-fees/RulesTable.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath.ts';
import {MemberDisplay} from '../../components/members/MemberDisplay.tsx';

type MembershipFeeGroupDetail = GetFeeGroupResource;
type MembershipFeeGroupMember = components['schemas']['MemberInGroupResponse'];

// `!` is needed where the class competes with one of the Badge size or variant.
const MemberSourceBadge = ({source}: {source: 'MEMBER_CHOICE' | 'ADMIN_ASSIGNMENT'}): ReactElement => (
    <Badge
        size="sm"
        variant={source === 'MEMBER_CHOICE' ? 'success' : 'primary'}
        className="!py-0.5"
    >
        {getEnumLabel('feeMemberSource', source)}
    </Badge>
);

const StatusBadge = ({status}: {status: 'EDITABLE' | 'FROZEN'}): ReactElement => (
    <Badge
        size="sm"
        variant={status === 'EDITABLE' ? 'success' : 'default'}
        className={status === 'EDITABLE' ? '!py-0.5' : '!py-0.5 !border-0 !bg-secondary-subtle !text-text-secondary'}
    >
        {getEnumLabel('feeGroupStatus', status)}
    </Badge>
);

const MembershipFeeGroupDetailContent = ({resourceData}: {resourceData: MembershipFeeGroupDetail}): ReactElement => {
    usePageTitle(resourceData.name);
    const [isEditing, setIsEditing] = useState(false);
    const assignMemberAction = halResource(resourceData).template('assignMember');
    const assignMemberDialog = useTemplateDialog({
        navigateOnSuccess: false,
    });

    const editTemplate = resourceData._templates?.editSnapshot ?? null;
    const members = embeddedItems<MembershipFeeGroupMember>(resourceData);
    const canEdit = resourceData.status === 'EDITABLE' && !!editTemplate;
    const sourceTypeLink = resourceData._links?.sourceType;
    const parent = sourceTypeLink
        ? {path: toRoutePath(toHref(sourceTypeLink)), title: labels.sections.membershipFeeType}
        : {path: '/membership-fee-types', title: labels.nav['membership-fees']};

    return (
        <div className="flex flex-col gap-6">
            <nav className="flex items-center gap-1 text-sm text-text-secondary">
                <BackLink parent={parent}/>
                <ChevronRight className="w-4 h-4 text-text-tertiary"/>
                <span className="font-medium text-text-primary">{resourceData.name}</span>
            </nav>

            <h1 className="sr-only">{resourceData.name}</h1>

            <div className="rounded-lg border border-border-subtle bg-surface p-6">
                <div className="flex items-center justify-between mb-4">
                    <h2 className="text-base font-bold text-text-primary">
                        {labels.sections.basicInfo}
                    </h2>
                    <div className="flex gap-3">
                        {canEdit && !isEditing && (
                            <Button
                                type="button"
                                variant="secondary"
                                size="sm"
                                onClick={() => setIsEditing(true)}
                                startIcon={<Pencil className="w-4 h-4"/>}
                            >
                                {labels.buttons.edit}
                            </Button>
                        )}
                        {assignMemberAction && (
                            <Button
                                type="button"
                                size="sm"
                                onClick={() => assignMemberDialog.open(assignMemberAction, {
                                    successMessage: labels.ui.savedSuccessfully,
                                })}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.assignMember}
                            </Button>
                        )}
                    </div>
                </div>
                <hr className="border-border-subtle mb-5"/>

                {isEditing && editTemplate ? (
                    <HalFormDisplay
                        template={editTemplate}
                        templateName="editSnapshot"
                        resourceData={resourceData}
                        onClose={() => setIsEditing(false)}
                        successMessage={labels.ui.savedSuccessfully}
                        submitButtonLabel={labels.buttons.saveChanges}
                    />
                ) : (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">
                        <div>
                            <label className="block text-xs font-bold text-text-secondary mb-1">
                                {labels.fields.yearlyFee}
                            </label>
                            <div className="h-[38px] flex items-center px-3 border border-border-subtle rounded-md text-sm text-text-primary">
                                {formatMoney(resourceData.yearlyFee)}
                            </div>
                        </div>
                        <div>
                            <label className="block text-xs font-bold text-text-secondary mb-1">
                                {labels.tables.status}
                            </label>
                            <div className="h-[38px] flex items-center">
                                {resourceData.status && <StatusBadge status={resourceData.status}/>}
                            </div>
                        </div>
                    </div>
                )}
            </div>

            <HalSubresourceProvider subresourceLinkName="rules">
                <RulesTable/>
            </HalSubresourceProvider>

            <div className="rounded-lg border border-border-subtle bg-surface overflow-hidden">
                <div className="px-6 py-4">
                    <h2 className="text-base font-bold text-text-primary">
                        {labels.sections.membershipFeeGroupMembers}
                    </h2>
                </div>
                <hr className="border-border-subtle"/>

                {members.length === 0 ? (
                    <div className="flex flex-col items-center justify-center py-12 gap-3">
                        <Users className="w-7 h-7 text-text-tertiary"/>
                        <p className="text-sm text-text-secondary">{labels.membershipFees.noGroupMembers}</p>
                    </div>
                ) : (
                    <table className="w-full text-sm">
                        <thead>
                            <tr className="bg-bg-subtle h-11">
                                <th className="px-5 text-left text-xs font-semibold text-text-secondary">
                                    {labels.fields.memberId}
                                </th>
                                <th className="px-5 text-left text-xs font-semibold text-text-secondary">
                                    {labels.fields.registrationNumber}
                                </th>
                                <th className="px-5 text-left text-xs font-semibold text-text-secondary">
                                    {labels.tables.joinedAt}
                                </th>
                                <th className="px-5 text-left text-xs font-semibold text-text-secondary">
                                    {labels.fields.source}
                                </th>
                            </tr>
                        </thead>
                        <tbody>
                            {members.map((member) => (
                                <tr key={member.memberId} className="border-t border-border-subtle h-[60px]">
                                    <td className="px-5 font-medium text-text-primary">
                                        <MemberDisplay member={member}/>
                                    </td>
                                    <td className="px-5 text-text-primary">{member.registrationNumber ?? '—'}</td>
                                    <td className="px-5 text-text-primary">{formatDate(member.joinedAt)}</td>
                                    <td className="px-5">
                                        {member.source && <MemberSourceBadge source={member.source}/>}
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                )}
            </div>

            {assignMemberDialog.dialog}
        </div>
    );
};

export const MembershipFeeGroupDetailPage = (): ReactElement => (
    <HalPageGate<MembershipFeeGroupDetail>>
        {(resourceData) => <MembershipFeeGroupDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
