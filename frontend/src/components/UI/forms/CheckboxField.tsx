import {forwardRef} from 'react'
import clsx from 'clsx'
import {checkboxClasses} from './controlClasses.ts'
import {FieldWrapper} from './FieldWrapper.tsx'
import {useFieldId} from './useFieldId.ts'
import type {CheckboxFieldProps, CheckboxGroupProps} from './types.ts'

/**
 * CheckboxField component for single checkbox input
 * Replaces MUI Checkbox
 */
export const CheckboxField = forwardRef<HTMLInputElement, CheckboxFieldProps>(
    (
        {
            label,
            error,
            required,
            helpText,
            disabled,
            className,
            checked,
            onChange,
            ...inputProps
        },
        ref
    ) => {
        const inputId = useFieldId(inputProps.id)
        const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
            onChange?.(e.target.checked)
        }

        return (
            <FieldWrapper
                label={label}
                error={error}
                required={required}
                helpText={helpText}
                className={className}
                id={inputId}
            >
                <label className="flex items-center cursor-pointer group">
                    <input
                        ref={ref}
                        type="checkbox"
                        checked={checked}
                        onChange={handleChange}
                        disabled={disabled}
                        className={clsx(checkboxClasses, 'rounded-sm')}
                        {...inputProps}
                        id={inputId}
                    />
                </label>
            </FieldWrapper>
        )
    }
)

CheckboxField.displayName = 'CheckboxField'

/**
 * CheckboxGroup component for multiple checkbox selection
 * Replaces MUI CheckboxGroup (FormGroup + multiple Checkboxes)
 */
export const CheckboxGroup = ({
                                  label,
                                  error,
                                  required,
                                  helpText,
                                  disabled,
                                  className,
                                  name,
                                  groupAriaLabel,
                                  options,
                                  value = [],
                                  onChange,
                                  direction = 'vertical',
                              }: CheckboxGroupProps) => {
    const containerClasses = clsx(
        'flex gap-4',
        direction === 'horizontal' ? 'flex-row' : 'flex-col'
    )

    const handleChange = (optionValue: string | number, checked: boolean) => {
        const newValue = checked
            ? [...(value || []), optionValue]
            : (value || []).filter((v) => v !== optionValue)
        onChange?.(newValue)
    }

    return (
        <FieldWrapper
            label={label}
            error={error}
            required={required}
            helpText={helpText}
            className={className}
        >
            <div className={containerClasses} role="group" aria-labelledby={label ? `${name}-label` : undefined} aria-label={label ? undefined : groupAriaLabel}>
                {options.map((option) => (
                    <label
                        key={`${option.value}`}
                        className="flex items-center cursor-pointer group"
                    >
                        <input
                            type="checkbox"
                            name={name}
                            value={option.value}
                            checked={(value || []).includes(option.value)}
                            onChange={(e) => handleChange(option.value, e.target.checked)}
                            disabled={disabled || option.disabled}
                            className={clsx(checkboxClasses, 'rounded-sm')}
                            aria-label={option.label}
                        />
                        <span
                            className="ml-2.5 text-base text-text">
              {option.label}
            </span>
                    </label>
                ))}
            </div>
        </FieldWrapper>
    )
}

CheckboxGroup.displayName = 'CheckboxGroup'
