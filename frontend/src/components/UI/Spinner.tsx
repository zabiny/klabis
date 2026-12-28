import clsx from 'clsx'
import {labels} from '../../localization'

interface SpinnerProps {
    size?: 'sm' | 'md' | 'lg'
    className?: string
}

const sizeClasses = {
    sm: 'w-4 h-4 border-2',
    md: 'w-6 h-6 border-2',
    lg: 'w-8 h-8 border-[3px]',
}

/**
 * Spinner component - Replaces MUI CircularProgress
 * Loading indicator spinner
 */
export const Spinner = ({
                            size = 'md',
                            className = '',
                        }: SpinnerProps) => {
    const classes = clsx(
        'inline-block rounded-full border-current border-t-transparent',
        'animate-spin motion-reduce:[animation-duration:2.4s]',
        sizeClasses[size],
        className
    )

    return (
        <div
            className={classes}
            role="status"
            aria-label={labels.ui.loadingIndicator}
        >
            <span className="sr-only">{labels.ui.loadingIndicator}</span>
        </div>
    )
}

Spinner.displayName = 'Spinner'
