import {useLayoutEffect, useRef} from 'react';
import {Loader2} from 'lucide-react';
import {useTokenRenewalVisibility} from '../../hooks/useTokenRenewalVisibility';

export const TokenRenewalOverlay = () => {
    const visible = useTokenRenewalVisibility();
    return visible ? <BlockingOverlay/> : null;
};

/** A modal dialog of its own: it lands on top of any dialog already open and blocks that one too. */
const BlockingOverlay = () => {
    const dialogRef = useRef<HTMLDialogElement>(null);

    useLayoutEffect(() => {
        const dialog = dialogRef.current!;
        dialog.showModal();
        return () => dialog.close();
    }, []);

    // Only the renewal ends the overlay, never Escape; a browser may close it despite a prevented `cancel`.
    const reopen = () => {
        const dialog = dialogRef.current;
        if (dialog && !dialog.open && dialog.isConnected) dialog.showModal();
    };

    return (
        <dialog
            ref={dialogRef}
            onCancel={(e) => e.preventDefault()}
            onClose={reopen}
            className="fixed inset-0 z-50 m-0 flex h-full max-h-none w-full max-w-none items-center justify-center border-0 bg-overlay p-0 backdrop:bg-transparent"
        >
            <div
                className="flex flex-col items-center gap-3 text-on-primary"
                role="status"
                aria-label="Obnovuji přihlášení..."
                aria-live="assertive"
            >
                <Loader2 className="w-10 h-10 animate-spin" aria-hidden="true"/>
                <span className="text-lg font-medium">Obnovuji přihlášení...</span>
            </div>
        </dialog>
    );
};
