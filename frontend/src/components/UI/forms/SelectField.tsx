import {forwardRef} from 'react'
import clsx from 'clsx'
import {twMerge} from 'tailwind-merge'
import {controlClasses, controlSizeClasses, invalidControlClasses} from './controlClasses.ts'
import {FieldWrapper} from './FieldWrapper.tsx'
import type {SelectFieldProps} from './types.ts'
import {useFieldId} from './useFieldId.ts'

/**
 * SelectField component for dropdown selections
 * Supports single select and multiple select
 */
export const SelectField = forwardRef<HTMLSelectElement, SelectFieldProps>(
    (
        {
            label,
            error,
            required,
            helpText,
            disabled,
            className,
            options,
            placeholder,
            multiple = false,
            id: explicitId,
            compact,
            ...selectProps
        },
        ref
    ) => {
        const id = useFieldId(explicitId)
        const selectClasses = twMerge(clsx(
            controlClasses,
            controlSizeClasses[compact ? 'compact' : 'default'],
            // The chevron is drawn below; drop the one @tailwindcss/forms puts in the background.
            'appearance-none bg-none',
            error && invalidControlClasses,
            className,
            // Add right padding so the value never overlaps the arrow
            'pr-10'
        ))

        return (
            <FieldWrapper
                label={label}
                error={error}
                required={required}
                helpText={helpText}
                id={id}
            >
                <div className="relative">
                    <select
                        ref={ref}
                        id={id}
                        disabled={disabled}
                        multiple={multiple}
                        className={selectClasses}
                        {...selectProps}
                    >
                        {placeholder && (
                            <option value="">
                                {placeholder}
                            </option>
                        )}
                        {options.map((option) => (
                            <option
                                key={`${option.value}`}
                                value={option.value}
                                disabled={option.disabled}
                            >
                                {option.label}
                            </option>
                        ))}
                    </select>

                    {/* Custom chevron, placed inside the field right after the value */}
                    {!disabled && (
                        <div
                            className="absolute right-3 top-1/2 transform -translate-y-1/2 pointer-events-none text-text-muted">
                            <svg
                                className="w-4 h-4"
                                fill="none"
                                stroke="currentColor"
                                viewBox="0 0 24 24"
                            >
                                <path
                                    strokeLinecap="round"
                                    strokeLinejoin="round"
                                    strokeWidth={2}
                                    d="M6 9l6 6 6-6"
                                />
                            </svg>
                        </div>
                    )}
                </div>
            </FieldWrapper>
        )
    }
)

SelectField.displayName = 'SelectField'
