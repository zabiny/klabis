import {forwardRef} from 'react'
import clsx from 'clsx'
import {twMerge} from 'tailwind-merge'
import {controlClasses, controlSizeClasses, invalidControlClasses} from './controlClasses.ts'
import {FieldWrapper} from './FieldWrapper.tsx'
import {useFieldId} from './useFieldId.ts'
import type {TextAreaFieldProps, TextFieldProps} from './types.ts'

const readOnlyClasses = 'cursor-default border-border bg-surface-sunken hover:border-border'

/**
 * TextField component for text input fields
 * Supports various input types: text, email, password, number, date, url, tel
 */
export const TextField = forwardRef<
    HTMLInputElement,
    TextFieldProps & { multiline?: false }
>(
    (
        {
            label,
            error,
            required,
            helpText,
            disabled,
            className,
            type = 'text',
            compact,
            startAdornment,
            endAdornment,
            ...inputProps
        },
        ref
    ) => {
        const inputId = useFieldId(inputProps.id)
        const inputClasses = twMerge(clsx(
            controlClasses,
            controlSizeClasses[compact ? 'compact' : 'default'],
            inputProps.readOnly && readOnlyClasses,
            error && invalidControlClasses,
            startAdornment && 'pl-8',
            endAdornment && 'pr-10',
            className
        ))

        return (
            <FieldWrapper
                label={label}
                error={error}
                required={required}
                helpText={helpText}
                id={inputId}
            >
                <input
                    ref={ref}
                    type={type}
                    disabled={disabled}
                    required={required}
                    className={inputClasses}
                    {...inputProps}
                    id={inputId}
                />
                {startAdornment && (
                    <span className="pointer-events-none absolute left-3 top-1/2 flex -translate-y-1/2" aria-hidden="true">
                        {startAdornment}
                    </span>
                )}
                {endAdornment && (
                    <span className="pointer-events-none absolute right-3 top-1/2 flex -translate-y-1/2 text-text-muted">
                        {endAdornment}
                    </span>
                )}
            </FieldWrapper>
        )
    }
)

TextField.displayName = 'TextField'

/**
 * TextAreaField component for multiline text input
 */
export const TextAreaField = forwardRef<
    HTMLTextAreaElement,
    TextAreaFieldProps
>(
    (
        {
            label,
            error,
            required,
            helpText,
            disabled,
            className,
            rows = 4,
            ...textareaProps
        },
        ref
    ) => {
        const textareaId = useFieldId(textareaProps.id)
        const textareaClasses = twMerge(clsx(
            controlClasses,
            'min-h-24 px-3 py-2 text-base',
            error && invalidControlClasses,
            className
        ))

        return (
            <FieldWrapper
                label={label}
                error={error}
                required={required}
                helpText={helpText}
                id={textareaId}
            >
        <textarea
            ref={ref}
            disabled={disabled}
            required={required}
            rows={rows}
            className={textareaClasses}
            {...textareaProps}
            id={textareaId}
        />
            </FieldWrapper>
        )
    }
)

TextAreaField.displayName = 'TextAreaField'
