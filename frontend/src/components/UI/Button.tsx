import type {ButtonHTMLAttributes, ReactNode} from 'react'
import clsx from 'clsx'
import {LoaderCircle} from 'lucide-react'
import {twMerge} from 'tailwind-merge'

export type ButtonVariant = 'primary' | 'secondary' | 'danger' | 'warning' | 'ghost' | 'danger-ghost' | 'primary-ghost' | 'warning-ghost'

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
    variant?: ButtonVariant
    size?: 'sm' | 'md' | 'lg'
    fullWidth?: boolean
    loading?: boolean
    children: ReactNode
    startIcon?: ReactNode
    endIcon?: ReactNode
}

const variantClasses: Record<ButtonVariant, string> = {
    primary: 'bg-primary text-on-primary hover:bg-primary-hover',
    secondary: 'bg-surface text-text border-border-strong hover:bg-surface-hover',
    ghost: 'bg-transparent text-text hover:bg-surface-hover',
    danger: 'bg-danger text-on-danger hover:brightness-90',
    'danger-ghost': 'bg-transparent text-danger border-border-strong hover:bg-danger-subtle',
    warning: 'bg-warning text-surface hover:brightness-90',
    'primary-ghost': 'bg-primary-subtle text-primary-subtle-text hover:brightness-95',
    'warning-ghost': 'bg-warning-subtle text-warning hover:brightness-95',
}

const sizeClasses = {
    sm: 'min-h-control-sm px-3 text-sm gap-1.5',
    md: 'min-h-control-md px-4 text-sm gap-2',
    lg: 'min-h-control-lg px-5 text-base gap-2',
}

export const Button = ({
                           variant = 'primary',
                           size = 'md',
                           fullWidth = false,
                           loading = false,
                           disabled = false,
                           children,
                           startIcon,
                           endIcon,
                           className,
                           ...props
                       }: ButtonProps) => {
    const classes = twMerge(clsx(
        'inline-flex items-center justify-center rounded-md border border-transparent font-medium',
        'transition-colors duration-fast',
        'focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus-ring',
        'disabled:cursor-not-allowed disabled:opacity-[0.45] disabled:pointer-events-none',
        variantClasses[variant],
        sizeClasses[size],
        fullWidth && 'w-full',
        className
    ))

    return (
        <button
            className={classes}
            disabled={disabled || loading}
            aria-busy={loading || undefined}
            {...props}
        >
            {loading && <LoaderCircle className="w-4 h-4 flex-shrink-0 animate-spin motion-reduce:[animation-duration:2.4s]" aria-hidden="true"/>}
            {!loading && startIcon && <span className="flex items-center justify-center">{startIcon}</span>}
            <span>{children}</span>
            {!loading && endIcon && <span className="flex items-center justify-center">{endIcon}</span>}
        </button>
    )
}

Button.displayName = 'Button'
