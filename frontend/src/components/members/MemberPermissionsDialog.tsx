import {usePermissionsEditor} from '../../hooks/usePermissionsEditor';
import {PermissionsDialog} from './PermissionsDialog';

export interface MemberPermissionsDialogProps {
    permissionsUrl: string;
    memberName: string;
    memberRegistrationNumber?: string;
    onClose: () => void;
}

/** Holds the editor state of one opening, so a request of a closed dialog cannot affect the next one. */
export const MemberPermissionsDialog = ({permissionsUrl, onClose, ...member}: MemberPermissionsDialogProps) => {
    const editor = usePermissionsEditor(permissionsUrl, {onSaved: onClose});

    return <PermissionsDialog onClose={onClose} {...member} {...editor}/>;
};
