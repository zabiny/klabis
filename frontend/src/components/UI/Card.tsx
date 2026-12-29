import type {ReactNode} from 'react'
import clsx from 'clsx'
import {twMerge} from 'tailwind-merge'

interface CardProps {
    children: ReactNode
    className?: string
    hoverable?: boolean
    shadow?: 'sm' | 'md' | 'lg' | 'none'
    'data-testid'?: string
}

/**
 * Card - Container component for grouping related content
 * Refined design with subtle border and hover effects
 */
export const Card = ({
                         children,
                         className = '',
                         hoverable = false,
                         shadow = 'sm',
                         'data-testid': testId
                     }: CardProps) => {
    const shadowClass = {
        none: '',
        sm: 'shadow-sm',
        md: 'shadow-md',
        lg: 'shadow-lg'
    }[shadow]

    const hoverClass = hoverable ? 'hover:shadow-md hover:border-border-strong cursor-pointer' : ''
    const transitionClass = hoverable ? 'transition-all duration-base' : ''

    const classes = twMerge(clsx(
        'min-w-0 bg-surface rounded-lg border border-border',
        shadowClass,
        hoverClass,
        transitionClass,
        className
    ))

    return (
        <div className={classes} data-testid={testId}>
            {children}
        </div>
    )
}

Card.displayName = 'Card'
