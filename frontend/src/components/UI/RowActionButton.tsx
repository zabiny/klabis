import clsx from 'clsx'
import type {LucideIcon} from 'lucide-react'
import {twMerge} from 'tailwind-merge'
import {Button, type ButtonVariant} from './Button'

interface RowActionButtonProps {
    icon: LucideIcon
    label: string
    onClick: () => void
    variant?: ButtonVariant
    className?: string
}

/** Icon-only action of a table row; its click never opens the row. */
export const RowActionButton = ({icon: Icon, label, onClick, variant = 'ghost', className}: RowActionButtonProps) => (
    <Button
        variant={variant}
        size="sm"
        className={twMerge(clsx(
            'w-control-sm px-0',
            variant === 'ghost' && 'text-text-muted hover:text-text',
            variant === 'danger-ghost' && 'border-transparent',
            className,
        ))}
        aria-label={label}
        title={label}
        onClick={(e) => {
            e.stopPropagation()
            onClick()
        }}
    >
        <Icon className="w-4 h-4"/>
    </Button>
)
