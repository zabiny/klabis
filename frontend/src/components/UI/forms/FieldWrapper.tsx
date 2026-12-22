import {type ReactNode, useContext} from 'react'
import clsx from 'clsx'
import {FieldLabelAdornmentContext} from './fieldLabelAdornment.ts'

interface FieldWrapperInternalProps {
    label?: string
    error?: string
    required?: boolean
    helpText?: string
    children: ReactNode
    className?: string
    id?: string
}

/**
 * FieldWrapper provides consistent layout and styling for all form fields.
 * It handles label, error messages, and help text in a consistent way.
 *
 * This is the core pattern that ensures all form fields have a consistent appearance
 * and behavior across the application.
 */
export const FieldWrapper = ({
                                 label,
                                 error,
                                 required,
                                 helpText,
                                 children,
                                 className,
                                 id,
                             }: FieldWrapperInternalProps) => {
    const adornment = useContext(FieldLabelAdornmentContext)

    return (
        <div className={clsx('w-full', className)}>
            {label && (
                <div className="flex items-center gap-2 mb-2">
                    <label htmlFor={id}
                           className="block text-xs font-semibold text-text-secondary uppercase tracking-wider">
                        {label}
                        {required && <span className="text-error ml-1">*</span>}
                    </label>
                    {/* The negative margin keeps the row as high as a label without an adornment. */}
                    {adornment && <span className="-my-1 inline-flex">{adornment}</span>}
                </div>
            )}

            {/* Field content */}
            <div className={clsx('relative', error && 'mb-1')}>
                {children}
            </div>

            {/* Error message */}
            {error && (
                <p data-field-error className="mt-1 text-sm text-error font-medium animate-fade-in">
                    {error}
                </p>
            )}

            {/* Help text (only shown if no error) */}
            {helpText && !error && (
                <p className="mt-1 text-sm text-text-tertiary">
                    {helpText}
                </p>
            )}
        </div>
    )
}
