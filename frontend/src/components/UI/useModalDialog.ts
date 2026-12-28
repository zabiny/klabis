import {useLayoutEffect, useRef} from 'react';

/**
 * Keeps a `<dialog>` open as a modal for as long as it is mounted. A browser may close it despite a prevented
 * `cancel` (repeated Escape), so the owner calls `reopenIfClosed` from `onClose`.
 */
export const useModalDialog = () => {
    const dialogRef = useRef<HTMLDialogElement>(null);

    useLayoutEffect(() => {
        const dialog = dialogRef.current!;
        dialog.showModal();
        return () => dialog.close();
    }, []);

    const reopenIfClosed = (): boolean => {
        const dialog = dialogRef.current;
        if (!dialog || dialog.open || !dialog.isConnected) return false;
        dialog.showModal();
        return true;
    };

    return {dialogRef, reopenIfClosed};
};
