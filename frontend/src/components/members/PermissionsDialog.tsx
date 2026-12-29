import {useState} from 'react';
import {Alert, Button, Modal, Spinner, Toggle} from '../UI';
import {describeError, getPermissionInfo, labels} from '../../localization';
import {resolvePermissionErrorMessage} from '../../hooks/usePermissionsEditor';

export interface PermissionsDialogProps {
    onClose: () => void;
    memberName: string;
    memberRegistrationNumber?: string;
    permissions: string[] | undefined;
    assignableAuthorities: string[];
    isLoading: boolean;
    isSaving: boolean;
    loadError: Error | null | undefined;
    error: Error | null | undefined;
    onSave: (selectedAuthorities: string[]) => void;
}

interface PermissionInfo {
    label: string;
    description: string;
}

function resolvePermissionInfo(authority: string): PermissionInfo {
    const known = getPermissionInfo(authority);
    return {
        label: known?.label ?? authority,
        description: known?.description ?? '',
    };
}

/** Mounted only while open, so every opening starts from the permissions of the member. */
export const PermissionsDialog = ({onClose, memberName, memberRegistrationNumber, permissions, assignableAuthorities, isLoading, isSaving, loadError, error, onSave}: PermissionsDialogProps) => {
    // Untouched toggles follow the loaded permissions, which may still arrive or be refreshed.
    const [editedAuthorities, setEditedAuthorities] = useState<Set<string>>();
    const selectedAuthorities = editedAuthorities ?? new Set(permissions);

    const toggleAuthority = (authority: string) => {
        setEditedAuthorities(prev => {
            const next = new Set(prev ?? permissions);
            if (next.has(authority)) {
                next.delete(authority);
            } else {
                next.add(authority);
            }
            return next;
        });
    };

    const handleSave = () => {
        if (permissions === undefined || isSaving) return;
        onSave(Array.from(selectedAuthorities));
    };

    const dialogTitle = memberRegistrationNumber
        ? `${memberName} – ${memberRegistrationNumber}`
        : memberName;

    return (
        <Modal
            isOpen
            onClose={onClose}
            title={dialogTitle}
            size="lg"
            footer={
                <>
                    <Button
                        variant="secondary"
                        onClick={onClose}
                    >
                        {labels.buttons.cancel}
                    </Button>
                    <Button
                        variant="primary"
                        onClick={handleSave}
                        disabled={permissions === undefined}
                        loading={isSaving}
                    >
                        {labels.buttons.savePermissions}
                    </Button>
                </>
            }
        >
            <p className="text-sm text-text-muted mb-4">
                {labels.ui.permissionsDescription}
            </p>

            {isLoading ? (
                <div className="flex justify-center py-8">
                    <Spinner/>
                </div>
            ) : (
                <div>
                    {loadError && permissions === undefined && (
                        <Alert severity="error" className="mb-4">
                            {describeError(loadError)}
                        </Alert>
                    )}
                    {error && (
                        <Alert severity="error" className="mb-4">
                            {resolvePermissionErrorMessage(error)}
                        </Alert>
                    )}
                    <div className="divide-y divide-border">
                        {assignableAuthorities.map((authority) => {
                            const info = resolvePermissionInfo(authority);
                            return (
                                <div key={authority} className="flex items-center gap-4 py-3">
                                    <div className="flex-1 min-w-0">
                                        <p className="text-sm font-medium text-text">{info.label}</p>
                                        {info.description && (
                                            <p className="text-xs text-text-muted">{info.description}</p>
                                        )}
                                    </div>
                                    <Toggle
                                        label={info.label}
                                        checked={selectedAuthorities.has(authority)}
                                        onChange={() => toggleAuthority(authority)}
                                        disabled={isLoading || isSaving}
                                    />
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}
        </Modal>
    );
};

PermissionsDialog.displayName = 'PermissionsDialog';
