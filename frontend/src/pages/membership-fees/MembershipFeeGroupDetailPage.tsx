import {type ReactElement, useState} from 'react';
import {embeddedItems} from '../../hooks/useHalCollection.ts';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import type {GetFeeGroupResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {getEnumLabel, labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import {Pencil, UserPlus} from 'lucide-react';
import {formatDate} from '../../utils/dateUtils.ts';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {Badge, Button, DetailRow, ListItem, PageHeader, SectionCard} from '../../components/UI';
import {KlabisTable, TableCell} from '../../components/KlabisTable';
import {RulesTable} from '../../components/membership-fees/RulesTable.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath.ts';
import {MemberDisplay} from '../../components/members/MemberDisplay.tsx';
import {useGroupSnapshotForm} from './useGroupSnapshotForm.ts';

type MembershipFeeGroupDetail = GetFeeGroupResource;
type MembershipFeeGroupMember = components['schemas']['MemberInGroupResponse'];

const MemberSourceBadge = ({source}: {source: 'MEMBER_CHOICE' | 'ADMIN_ASSIGNMENT'}): ReactElement => (
    <Badge size="sm" variant={source === 'MEMBER_CHOICE' ? 'success' : 'primary'}>
        {getEnumLabel('feeMemberSource', source)}
    </Badge>
);

const StatusBadge = ({status}: {status: 'EDITABLE' | 'FROZEN'}): ReactElement => (
    <Badge size="sm" variant={status === 'EDITABLE' ? 'success' : 'default'}>
        {getEnumLabel('feeGroupStatus', status)}
    </Badge>
);

const MembershipFeeGroupDetailContent = ({resourceData}: {resourceData: MembershipFeeGroupDetail}): ReactElement => {
    usePageTitle(resourceData.name);
    const [isEditing, setIsEditing] = useState(false);
    const snapshotForm = useGroupSnapshotForm(resourceData);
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

    const memberRows = members.map((member) => ({...member, id: member.memberId}));

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                breadcrumbs={<BackLink parent={parent}/>}
                title={resourceData.name}
                actions={((canEdit && !isEditing) || assignMemberAction) && (
                    <>
                        {canEdit && !isEditing && (
                            <Button
                                type="button"
                                variant="secondary"
                                onClick={() => setIsEditing(true)}
                                startIcon={<Pencil className="w-4 h-4"/>}
                            >
                                {labels.buttons.edit}
                            </Button>
                        )}
                        {assignMemberAction && (
                            <Button
                                type="button"
                                onClick={() => assignMemberDialog.open(assignMemberAction, {
                                    successMessage: labels.ui.savedSuccessfully,
                                })}
                                startIcon={<UserPlus className="w-4 h-4"/>}
                            >
                                {labels.templates.assignMember}
                            </Button>
                        )}
                    </>
                )}
            />

            <SectionCard title={labels.sections.basicInfo}>
                {isEditing && editTemplate ? (
                    <HalFormDisplay
                        template={editTemplate}
                        templateName="editSnapshot"
                        resourceData={snapshotForm.initialData}
                        postprocessPayload={snapshotForm.postprocessPayload}
                        onClose={() => setIsEditing(false)}
                        successMessage={labels.ui.savedSuccessfully}
                        submitButtonLabel={labels.buttons.saveChanges}
                    />
                ) : (
                    <dl className="grid grid-cols-1 gap-x-5 sm:grid-cols-2">
                        <DetailRow label={labels.fields.yearlyFee}>
                            <span className="num">{formatMoney(resourceData.yearlyFee)}</span>
                        </DetailRow>
                        <DetailRow label={labels.tables.status}>
                            {resourceData.status && <StatusBadge status={resourceData.status}/>}
                        </DetailRow>
                    </dl>
                )}
            </SectionCard>

            <HalSubresourceProvider subresourceLinkName="rules">
                <RulesTable/>
            </HalSubresourceProvider>

            <SectionCard caption flush title={labels.sections.membershipFeeGroupMembers}>
                <KlabisTable<MembershipFeeGroupMember>
                    data={memberRows}
                    emptyMessage={labels.membershipFees.noGroupMembers}
                    renderMobileItem={(member) => (
                        <ListItem
                            title={<MemberDisplay member={member}/>}
                            meta={<span className="num">{member.registrationNumber ?? '—'} · {formatDate(member.joinedAt)}</span>}
                            trailing={member.source && <MemberSourceBadge source={member.source}/>}
                        />
                    )}
                >
                    <TableCell<MembershipFeeGroupMember>
                        column="memberId"
                        dataRender={({item}) => <MemberDisplay member={item}/>}
                    >
                        {labels.fields.memberId}
                    </TableCell>
                    <TableCell<MembershipFeeGroupMember>
                        column="registrationNumber"
                        dataRender={({item}) => <span className="num">{item.registrationNumber ?? '—'}</span>}
                    >
                        {labels.fields.registrationNumber}
                    </TableCell>
                    <TableCell<MembershipFeeGroupMember>
                        column="joinedAt"
                        dataRender={({item}) => <span className="num">{formatDate(item.joinedAt)}</span>}
                    >
                        {labels.tables.joinedAt}
                    </TableCell>
                    <TableCell<MembershipFeeGroupMember>
                        column="source"
                        dataRender={({item}) => item.source && <MemberSourceBadge source={item.source}/>}
                    >
                        {labels.fields.source}
                    </TableCell>
                </KlabisTable>
            </SectionCard>

            {assignMemberDialog.dialog}
        </div>
    );
};

export const MembershipFeeGroupDetailPage = (): ReactElement => (
    <HalPageGate<MembershipFeeGroupDetail>>
        {(resourceData) => <MembershipFeeGroupDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
