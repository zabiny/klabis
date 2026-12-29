import type {ReactElement} from 'react';
import {Banknote, Dumbbell, Heart, KeyRound, Pencil, Shield, UserPlus, UserX, Wallet} from 'lucide-react';
import {Badge, Button, PageHeader} from '../../components/UI';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {halResource, type HalTemplateAction} from '../../api/halResource';
import {labels} from '../../localization';
import {type MemberDetail, type MemberLinks, memberRel} from './memberDetailFields';

interface MemberDetailHeaderProps {
    member: MemberDetail;
    isEditing: boolean;
    editsAllFields: boolean;
    onEdit: () => void;
    onChangePassword: () => void;
    onOpenRel: (rel: keyof MemberLinks) => void;
    onOpenPermissions: () => void;
    onSuspend: (action: HalTemplateAction) => void;
    onSendActivation: (action: HalTemplateAction) => void;
}

export const MemberDetailHeader = ({
    member,
    isEditing,
    editsAllFields,
    onEdit,
    onChangePassword,
    onOpenRel,
    onOpenPermissions,
    onSuspend,
    onSendActivation,
}: MemberDetailHeaderProps): ReactElement => {
    const memberActions = halResource(member);
    const accountActivationAction = memberActions.template('sendMemberAccountActivation');
    const suspendAction = memberActions.template('suspendMember');
    const canChangePassword = !!member._links?.[memberRel('changePassword')];
    const hasEditTemplate = !!member._templates?.updateMember;

    return (
        <PageHeader
            breadcrumbs={<BackLink parent={{path: '/members', title: labels.nav.members}}/>}
            title={formatPersonName(member)}
            badges={isEditing ? editsAllFields && (
                <Badge variant="warning" size="sm">{labels.ui.adminEditBadge}</Badge>
            ) : (
                <>
                    {member.active !== undefined && (
                        <Badge variant={member.active ? 'success' : 'default'} size="sm">
                            {member.active ? labels.enums.memberStatus.active : labels.enums.memberStatus.inactive}
                        </Badge>
                    )}
                    <SyncStatusIndicator syncLink={member._links?.sync} mode="icon+date"/>
                </>
            )}
            meta={<span className="num text-sm text-text-muted">{member.registrationNumber}</span>}
            actions={!isEditing && (
                <>
                    {hasEditTemplate && (
                        <Button
                            variant="primary"
                            onClick={onEdit}
                            startIcon={<Pencil className="w-4 h-4"/>}
                        >
                            {labels.templates.updateMember}
                        </Button>
                    )}
                    {canChangePassword && (
                        <Button
                            variant="secondary"
                            onClick={onChangePassword}
                            startIcon={<KeyRound className="w-4 h-4"/>}
                        >
                            {labels.changePassword.sectionButtonLabel}
                        </Button>
                    )}
                    {member._links?.[memberRel('account')] && (
                        <Button
                            variant="secondary"
                            onClick={() => onOpenRel(memberRel('account'))}
                            startIcon={<Banknote className="w-4 h-4"/>}
                        >
                            {labels.finance.openMemberAccount}
                        </Button>
                    )}
                    {member.active !== false && member._links?.[memberRel('feeHistory')] && (
                        <Button
                            variant="secondary"
                            onClick={() => onOpenRel(memberRel('feeHistory'))}
                            startIcon={<Wallet className="w-4 h-4"/>}
                        >
                            {labels.memberFee.pageTitle}
                        </Button>
                    )}
                    {member._links?.[memberRel('trainingGroup')] && (
                        <Button
                            variant="secondary"
                            onClick={() => onOpenRel(memberRel('trainingGroup'))}
                            startIcon={<Dumbbell className="w-4 h-4"/>}
                        >
                            {labels.links.trainingGroup}
                        </Button>
                    )}
                    {member._links?.[memberRel('legalGuardianGroup')] && (
                        <Button
                            variant="secondary"
                            onClick={() => onOpenRel(memberRel('legalGuardianGroup'))}
                            startIcon={<Heart className="w-4 h-4"/>}
                        >
                            {labels.links.legalGuardians}
                        </Button>
                    )}
                    {hasEditTemplate && member._links?.[memberRel('permissions')] && (
                        <Button
                            variant="secondary"
                            onClick={onOpenPermissions}
                            startIcon={<Shield className="w-4 h-4"/>}
                        >
                            {labels.permissions['MEMBERS:PERMISSIONS'].label}
                        </Button>
                    )}
                    {hasEditTemplate && suspendAction && (
                        <Button
                            variant="danger-ghost"
                            onClick={() => onSuspend(suspendAction)}
                            startIcon={<UserX className="w-4 h-4"/>}
                        >
                            {labels.templates.suspendMember}
                        </Button>
                    )}
                    {hasEditTemplate && <HalFormButton name="resumeMember" modal={true}/>}
                    {accountActivationAction && (
                        <Button
                            variant="secondary"
                            onClick={() => onSendActivation(accountActivationAction)}
                            startIcon={<UserPlus className="w-4 h-4"/>}
                        >
                            {labels.templates.sendMemberAccountActivation}
                        </Button>
                    )}
                </>
            )}
        />
    );
};
