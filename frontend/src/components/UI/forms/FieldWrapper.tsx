import {type ReactNode, useContext} from 'react'
import clsx from 'clsx'
import {FieldError} from './FieldError.tsx'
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
                <div className="flex items-center gap-2 mb-1.5">
                    <label htmlFor={id}
                           className="block text-sm font-medium text-text">
                        {label}
                        {required && <span className="text-danger ml-0.5">*</span>}
                    </label>
                    {/* The negative margin keeps the row as high as a label without an adornment. */}
                    {adornment && <span className="-my-1 inline-flex">{adornment}</span>}
                </div>
            )}

            {/* Field content */}
            <div className="relative">
                {children}
            </div>

            {error && <FieldError>{error}</FieldError>}

            {/* Help text (only shown if no error) */}
            {helpText && !error && (
                <p className="m-0 mt-1.5 text-[13px] leading-[18px] text-text-muted">
                    {helpText}
                </p>
            )}
        </div>
    )
}
