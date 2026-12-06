import {type ReactNode, useState} from 'react';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import type {HalTemplateAction} from '../../api/halResource';
import {formatPersonName} from '../../components/members/formatPersonName';
import {useSuspendMemberAction} from './useSuspendMemberAction';
import {labels} from '../../localization';
import {SuspensionWarningDialog} from './SuspensionWarningDialog';

const SuspendFormNote = () => (
    <p className="text-text-secondary">{labels.suspensionWarning.suspendFormGuardianNote}</p>
);

type PersonName = Parameters<typeof formatPersonName>[0];

export interface MembershipSuspension {
    open: (suspendAction: HalTemplateAction, member: PersonName) => void;
    dialog: ReactNode;
}

export const useMembershipSuspension = (): MembershipSuspension => {
    const [memberName, setMemberName] = useState('');
    const suspension = useSuspendMemberAction(memberName);
    const formDialog = useTemplateDialog({
        size: '2xl',
        note: <SuspendFormNote/>,
        onSubmitError: suspension.onSubmitError,
    });

    return {
        open: (suspendAction, member) => {
            setMemberName(formatPersonName(member));
            formDialog.open(suspendAction);
        },
        dialog: (
            <>
                <SuspensionWarningDialog
                    warning={suspension.warning}
                    resolvedGroupIds={suspension.resolvedGroupIds}
                    cascadeGroupIds={suspension.cascadeGroupIds}
                    suspendedMemberName={suspension.suspendedMemberName}
                    isFinishing={suspension.isFinishing}
                    onClose={suspension.clearWarning}
                    onGroupResolved={suspension.markGroupResolved}
                    onCascadeChosen={suspension.chooseCascade}
                    onCascadeCancelled={suspension.cancelCascade}
                    onFinish={suspension.finishSuspension}
                />
                {formDialog.dialog}
            </>
        ),
    };
};
