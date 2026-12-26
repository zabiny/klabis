import type {ReactNode} from 'react'
import {X} from 'lucide-react'
import {labels} from '../../localization'

interface ModalProps {
    isOpen: boolean
    onClose: () => void
    title?: string
    children: ReactNode
    footer?: ReactNode
    closeButton?: boolean
    size?: 'sm' | 'md' | 'lg' | 'xl' | '2xl' | '4xl'
    className?: string
    closeOnBackdropClick?: boolean
    headerIcon?: ReactNode
    context?: ReactNode
    footerNote?: ReactNode
}

const sizeClasses = {
    sm: 'max-w-sm',
    md: 'max-w-md',
    lg: 'max-w-lg',
    xl: 'max-w-xl',
    '2xl': 'max-w-2xl',
    '4xl': 'max-w-4xl',
}

export const Modal = ({
                          isOpen,
                          onClose,
                          title,
                          children,
                          footer,
                          closeButton = true,
                          size = 'md',
                          className = '',
                          closeOnBackdropClick = true,
                          headerIcon,
                          context,
                          footerNote,
                      }: ModalProps) => {

    const handleBackdropClick = () => {
        if (closeOnBackdropClick) {
            onClose()
        }
    }

    const handleContentClick = (e: React.MouseEvent) => {
        e.stopPropagation()
    }

    if (!isOpen) return null

    return (
        <>
            <div
                className="fixed inset-0 z-40 bg-black bg-opacity-60 transition-opacity duration-base"
                onClick={handleBackdropClick}
                aria-hidden="true"
                data-testid="modal-backdrop"
            />

            <div
                className="fixed inset-0 z-50 flex items-center justify-center p-4"
                role="dialog"
                aria-modal="true"
                aria-labelledby={title ? 'modal-title' : undefined}
            >
                <div
                    className={`bg-surface-raised rounded-md shadow-lg w-full ${sizeClasses[size]} animate-scale-in ${className} flex flex-col max-h-[90vh]`}
                    onClick={handleContentClick}
                >
                    {(title || closeButton) && (
                        <div
                            className={`flex items-center justify-between border-b border-border px-6 py-4 rounded-t-md flex-shrink-0 gap-3 ${headerIcon ? 'bg-primary-subtle' : 'bg-surface-base'}`}
                            data-testid="modal-header"
                        >
                            <div className="flex items-center gap-3 min-w-0">
                                {headerIcon}
                                {title && (
                                    <h2 id="modal-title" className="text-lg font-semibold text-text-primary font-display" data-testid="modal-title">
                                        {title}
                                    </h2>
                                )}
                            </div>
                            {closeButton && (
                                <button
                                    onClick={onClose}
                                    className={
                                        headerIcon
                                            ? 'ml-auto flex h-8 w-8 flex-shrink-0 items-center justify-center rounded-md bg-surface text-text-secondary hover:text-text-primary transition-colors duration-base'
                                            : 'ml-auto text-text-secondary hover:text-text-primary transition-colors duration-base'
                                    }
                                    aria-label={labels.ui.closeDialog}
                                    data-testid="modal-close-button"
                                >
                                    {headerIcon ? <X className="w-4 h-4"/> : <X className="w-6 h-6"/>}
                                </button>
                            )}
                        </div>
                    )}

                    <div className="overflow-y-auto flex-1 min-h-0">
                        {context && (
                            <div
                                className="bg-bg-subtle border-b border-border px-6 py-4 flex-shrink-0"
                                data-testid="modal-context"
                            >
                                {context}
                            </div>
                        )}
                        <div className="px-6 py-4 text-text-primary">{children}</div>
                    </div>

                    {(footer || footerNote) && (
                        <div className="border-t border-border px-6 py-4 flex justify-end gap-3 flex-shrink-0">
                            {footerNote && (
                                <div className="mr-auto inline-flex items-center" data-testid="modal-footer-note">
                                    {footerNote}
                                </div>
                            )}
                            {footer}
                        </div>
                    )}
                </div>
            </div>
        </>
    )
}

Modal.displayName = 'Modal'
