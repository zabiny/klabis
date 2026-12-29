import {useEffect} from 'react'
import {CircleAlert, CircleCheck, Info, TriangleAlert, X} from 'lucide-react'
import {labels} from '../../localization'

export interface ToastMessage {
    id: string
    message: string
    type: 'success' | 'error' | 'warning' | 'info'
    duration?: number
    action?: {
        label: string
        onClick: () => void
    }
}

interface ToastProps {
    toast: ToastMessage
    onClose: (id: string) => void
}

const typeStyles = {
    success: {icon: CircleCheck, iconClass: 'text-success'},
    error: {icon: CircleAlert, iconClass: 'text-danger'},
    warning: {icon: TriangleAlert, iconClass: 'text-warning'},
    info: {icon: Info, iconClass: 'text-info'},
}

/**
 * Toast - Notification component
 * Individual toast message display
 */
export const Toast = ({toast, onClose}: ToastProps) => {
    useEffect(() => {
        if (!toast.duration) return

        const timer = setTimeout(() => {
            onClose(toast.id)
        }, toast.duration)

        return () => clearTimeout(timer)
    }, [toast.id, toast.duration, onClose])

    const {icon: Icon, iconClass} = typeStyles[toast.type]

    return (
        <div className="flex w-[360px] max-w-full items-start gap-3 rounded-lg border border-border bg-surface px-4 py-3 text-sm shadow-md animate-slide-up">
            <Icon className={`w-5 h-5 flex-shrink-0 ${iconClass}`} aria-hidden="true"/>
            <p className="m-0 flex-1 min-w-0 text-sm leading-5 font-semibold text-text">{toast.message}</p>
            {toast.action && (
                <button
                    onClick={toast.action.onClick}
                    className="text-sm font-medium text-link hover:underline"
                >
                    {toast.action.label}
                </button>
            )}
            <button
                onClick={() => onClose(toast.id)}
                className="flex-shrink-0 rounded-sm text-text-muted hover:text-text focus-visible:outline focus-visible:outline-2 focus-visible:outline-focus-ring"
                aria-label={labels.ui.closeNotification}
            >
                <X className="w-4 h-4" aria-hidden="true"/>
            </button>
        </div>
    )
}
