import type {ReactNode} from 'react'
import clsx from 'clsx'
import {CircleAlert, CircleCheck, Info, TriangleAlert, X} from 'lucide-react'
import {labels} from '../../localization'

interface AlertProps {
    severity?: 'success' | 'error' | 'warning' | 'info'
    children: ReactNode
    className?: string
    onClose?: () => void
}

const severityStyles = {
    success: {container: 'bg-success-subtle', icon: CircleCheck, iconClass: 'text-success'},
    error: {container: 'bg-danger-subtle', icon: CircleAlert, iconClass: 'text-danger'},
    warning: {container: 'bg-warning-subtle', icon: TriangleAlert, iconClass: 'text-warning'},
    info: {container: 'bg-info-subtle', icon: Info, iconClass: 'text-info'},
}

export const Alert = ({
                          severity = 'info',
                          children,
                          className,
                          onClose,
                      }: AlertProps) => {
    const {container, icon: Icon, iconClass} = severityStyles[severity]

    return (
        <div
            className={clsx('w-full flex items-start gap-3 rounded-lg px-4 py-3 text-sm text-text animate-fade-in', container, className)}
            role="alert"
        >
            <Icon className={clsx('w-5 h-5 flex-shrink-0', iconClass)} aria-hidden="true"/>
            <div className="flex-1 min-w-0">{children}</div>
            {onClose && (
                <button
                    onClick={onClose}
                    className="flex-shrink-0 rounded-sm text-text-muted hover:text-text focus-visible:outline focus-visible:outline-2 focus-visible:outline-focus-ring"
                    aria-label={labels.ui.closeAlert}
                >
                    <X className="w-4 h-4" aria-hidden="true"/>
                </button>
            )}
        </div>
    )
}

Alert.displayName = 'Alert'
