import {type ReactNode, type SyntheticEvent, useLayoutEffect, useRef, useState} from 'react'
import {X} from 'lucide-react'
import {labels} from '../../localization'
import {registerModalDialog} from './topLayer.ts'

interface ModalProps {
    isOpen: boolean
    onClose: () => void
    title?: string
    children: ReactNode
    footer?: ReactNode
    closeButton?: boolean
    /** Accessible name of the close button. */
    closeLabel?: string
    size?: 'sm' | 'md' | 'lg' | 'xl' | '2xl' | '4xl'
    className?: string
    headerIcon?: ReactNode
    context?: ReactNode
    footerNote?: ReactNode
}

const sizeClasses = {
    sm: 'md:max-w-sm',
    md: 'md:max-w-md',
    lg: 'md:max-w-lg',
    xl: 'md:max-w-xl',
    '2xl': 'md:max-w-2xl',
    '4xl': 'md:max-w-4xl',
}

/**
 * A bottom sheet on small screens, a centred dialog from the `md` breakpoint up. Closes by its close
 * button and Escape, not by a click outside, which would lose typed input.
 */
export const Modal = (props: ModalProps) => props.isOpen ? <ModalDialog {...props}/> : null

const ModalDialog = ({
                         onClose,
                         title,
                         children,
                         footer,
                         closeButton = true,
                         closeLabel = labels.ui.closeDialog,
                         size = 'md',
                         className = '',
                         headerIcon,
                         context,
                         footerNote,
                     }: ModalProps) => {
    const dialogRef = useRef<HTMLDialogElement>(null)
    // Read while rendering: once the dialog is open, the focus is already inside it.
    const [trigger] = useState(() => document.activeElement as HTMLElement | null)

    useLayoutEffect(() => {
        const dialog = dialogRef.current!
        dialog.showModal()
        const unregister = registerModalDialog(dialog)
        return () => {
            unregister()
            dialog.close()
            if (trigger?.isConnected) trigger.focus()
        }
    }, [trigger])

    // `cancel` and `close` of nested elements (file inputs, inner dialogs) bubble through React.
    const isOwnEvent = (e: SyntheticEvent) => e.target === e.currentTarget

    const handleCancel = (e: SyntheticEvent) => {
        if (!isOwnEvent(e)) return
        e.preventDefault()
        onClose()
    }

    // A browser may close the dialog despite a prevented `cancel` (repeated Escape); the owner still decides.
    const handleNativeClose = (e: SyntheticEvent) => {
        const dialog = dialogRef.current
        if (!isOwnEvent(e) || !dialog || dialog.open || !dialog.isConnected) return
        dialog.showModal()
        onClose()
    }

    return (
        <dialog
            ref={dialogRef}
            role="dialog"
            aria-modal="true"
            aria-labelledby={title ? 'modal-title' : undefined}
            onCancel={handleCancel}
            onClose={handleNativeClose}
            className="fixed inset-0 z-50 m-0 flex h-full max-h-none w-full max-w-none items-end justify-center border-0 bg-overlay p-0 text-text backdrop:bg-transparent md:items-center md:p-6"
        >
            <div
                className={`flex max-h-[88vh] w-full flex-col rounded-t-xl border border-border bg-surface shadow-lg animate-slide-up md:max-h-full md:rounded-lg md:animate-scale-in ${sizeClasses[size]} ${className}`}
            >
                <div className="mx-auto mt-2 h-1 w-9 flex-shrink-0 rounded-full bg-border-strong md:hidden" aria-hidden="true"/>
                {(title || closeButton) && (
                    <div
                        className={`flex items-center justify-between gap-3 px-4 pb-3 pt-3 md:px-6 md:pt-5 flex-shrink-0 ${headerIcon ? 'border-b border-border bg-primary-subtle md:rounded-t-lg md:pb-5' : ''}`}
                        data-testid="modal-header"
                    >
                        <div className="flex items-center gap-3 min-w-0">
                            {headerIcon}
                            {title && (
                                <h2 id="modal-title" className="text-lg font-semibold text-text" data-testid="modal-title">
                                    {title}
                                </h2>
                            )}
                        </div>
                        {closeButton && (
                            <button
                                type="button"
                                onClick={onClose}
                                className={`ml-auto flex h-control-sm w-control-sm flex-shrink-0 items-center justify-center rounded-md text-text-muted hover:bg-surface-hover hover:text-text transition-colors duration-fast focus-visible:outline focus-visible:outline-2 focus-visible:outline-focus-ring ${headerIcon ? 'bg-surface' : ''}`}
                                aria-label={closeLabel}
                                data-testid="modal-close-button"
                            >
                                <X className="w-4 h-4" aria-hidden="true"/>
                            </button>
                        )}
                    </div>
                )}

                <div className="overflow-y-auto flex-1 min-h-0">
                    {context && (
                        <div
                            className="bg-surface-sunken border-b border-border px-4 py-4 md:px-6 flex-shrink-0"
                            data-testid="modal-context"
                        >
                            {context}
                        </div>
                    )}
                    <div className="px-4 py-4 md:px-6 text-text">{children}</div>
                </div>

                {(footer || footerNote) && (
                    <div className="border-t border-border bg-surface-sunken px-4 py-4 md:px-6 flex justify-end gap-3 flex-shrink-0 md:rounded-b-lg pb-[max(1rem,env(safe-area-inset-bottom))]">
                        {footerNote && (
                            <div className="mr-auto inline-flex items-center" data-testid="modal-footer-note">
                                {footerNote}
                            </div>
                        )}
                        {footer}
                    </div>
                )}
            </div>
        </dialog>
    )
}

Modal.displayName = 'Modal'
