import type {ReactElement} from 'react';
import {Banknote, Dumbbell, Heart, KeyRound, Pencil, Shield, UserPlus, UserX, Wallet} from 'lucide-react';
import {Badge, Button} from '../../components/UI';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {halResource, type HalTemplateAction} from '../../api/halResource';
import {labels} from '../../localization';
import {type MemberDetail, type MemberLinks, memberRel} from './memberDetailFields';

interface MemberDetailHeaderProps {
    member: MemberDetail;
    isEditing: boolean;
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
        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div className="flex flex-col gap-1">
                <div className="flex items-center gap-4">
                    <h1 className="text-3xl font-bold text-text-primary">
                        {formatPersonName(member)}
                    </h1>
                    {!isEditing && member.active !== undefined && (
                        <Badge variant={member.active ? 'success' : 'default'} size="sm">
                            {member.active ? labels.enums.memberStatus.active : labels.enums.memberStatus.inactive}
                        </Badge>
                    )}
                    {!isEditing && (
                        <SyncStatusIndicator syncLink={member._links?.sync} mode="icon+date"/>
                    )}
                </div>
                <span className="text-sm text-text-secondary">{member.registrationNumber}</span>
            </div>

            {!isEditing && (
                <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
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
                            variant="danger"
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
                </div>
            )}
        </div>
    );
};
