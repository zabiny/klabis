import clsx from 'clsx'
import type {HTMLAttributes, ReactNode} from 'react'

interface BadgeProps extends Omit<HTMLAttributes<HTMLSpanElement>, 'children'> {
    children: ReactNode
    variant?: 'default' | 'primary' | 'success' | 'warning' | 'error' | 'info' | 'orange' | 'blue'
    size?: 'sm' | 'md' | 'lg'
    className?: string
}

const variantClasses = {
    default: 'bg-surface-raised text-text-primary border border-border',
    primary: 'bg-primary-subtle text-primary-on-subtle',
    success: 'bg-success-bg text-success',
    warning: 'bg-warning-bg text-warning',
    error: 'bg-error-bg text-error',
    info: 'bg-info-bg text-info',
    orange: 'bg-orange-50 text-orange-700',
    blue: 'bg-blue-50 text-blue-700',
}

const sizeClasses = {
    sm: 'px-2 py-1 text-xs font-medium rounded',
    md: 'px-3 py-1.5 text-sm font-medium rounded-md',
    lg: 'px-4 py-2 text-base font-medium rounded-lg',
}

export const Badge = ({
                          children,
                          variant = 'default',
                          size = 'md',
                          className,
                          ...rest
                      }: BadgeProps) => {
    return (
        <span className={clsx('inline-block', variantClasses[variant], sizeClasses[size], className)} {...rest}>
      {children}
    </span>
    )
}

Badge.displayName = 'Badge'
