import clsx from 'clsx'
import type {HTMLAttributes, ReactNode} from 'react'

interface BadgeProps extends Omit<HTMLAttributes<HTMLSpanElement>, 'children'> {
    children: ReactNode
    variant?: 'default' | 'primary' | 'success' | 'warning' | 'error' | 'info' | 'orange' | 'blue'
    size?: 'sm' | 'md' | 'lg'
    className?: string
}

const subtle = 'border-transparent'

const variantClasses = {
    default: 'bg-surface-sunken text-text-muted border-border',
    primary: `bg-primary-subtle text-primary-subtle-text ${subtle}`,
    success: `bg-success-subtle text-success ${subtle}`,
    warning: `bg-warning-subtle text-warning ${subtle}`,
    error: `bg-danger-subtle text-danger ${subtle}`,
    info: `bg-info-subtle text-info ${subtle}`,
    // The design system has no extra hues; these two keep two licence kinds apart.
    orange: `bg-warning-subtle text-warning ${subtle}`,
    blue: `bg-info-subtle text-info ${subtle}`,
}

const sizeClasses = {
    sm: 'h-[22px] px-2 text-xs',
    md: 'h-[22px] px-2 text-xs',
    lg: 'h-7 px-3 text-sm',
}

export const Badge = ({
                          children,
                          variant = 'default',
                          size = 'md',
                          className,
                          ...rest
                      }: BadgeProps) => {
    return (
        <span className={clsx('inline-flex items-center gap-1 rounded-sm border font-medium whitespace-nowrap', variantClasses[variant], sizeClasses[size], className)} {...rest}>
      {children}
    </span>
    )
}

Badge.displayName = 'Badge'
