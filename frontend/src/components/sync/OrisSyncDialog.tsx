import type {ReactElement, ReactNode} from 'react';
import type {UseMutationResult} from '@tanstack/react-query';
import {Modal} from '../UI/Modal';
import {Button} from '../UI/Button';
import {Spinner} from '../UI/Spinner';
import type {MutationResult} from '../../hooks/useAuthorizedFetch';
import type {ApiError} from '../../api/apiError';
import {describeError, labels} from '../../localization';

interface OrisSyncDialogProps {
    title: string;
    sync: Pick<UseMutationResult<MutationResult, ApiError>, 'isPending' | 'isSuccess' | 'isError' | 'data' | 'error'>;
    onClose: () => void;
    children: (result: unknown) => ReactNode;
}

export const OrisSyncDialog = ({title, sync, onClose, children}: OrisSyncDialogProps): ReactElement => {
    const {isPending, isSuccess, isError, data, error} = sync;

    return (
        <Modal
            isOpen
            onClose={onClose}
            title={title}
            closeButton={!isPending}
            closeOnBackdropClick={!isPending}
            size="md"
            footer={
                (isSuccess || isError) ? (
                    <Button variant="secondary" onClick={onClose}>
                        {labels.buttons.close}
                    </Button>
                ) : undefined
            }
        >
            {isPending && (
                <div className="flex flex-col items-center gap-4 py-4">
                    <Spinner size="lg"/>
                    <p className="text-text-secondary">{labels.bulkSync.progress}</p>
                </div>
            )}
            {isSuccess && children(data?.data)}
            {isError && <p className="text-red-600">{describeError(error)}</p>}
        </Modal>
    );
};
