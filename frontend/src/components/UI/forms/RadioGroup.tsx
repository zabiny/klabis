import clsx from 'clsx'
import {checkboxClasses} from './controlClasses.ts'
import {FieldWrapper} from './FieldWrapper.tsx'
import type {RadioGroupProps} from './types.ts'

/**
 * RadioGroup component for exclusive selection among multiple options
 * Replaces MUI RadioGroup + FormControlLabel + Radio
 */
export const RadioGroup = ({
                               label,
                               error,
                               required,
                               helpText,
                               disabled,
                               className,
                               name,
                               groupAriaLabel,
                               options,
                               value,
                               onChange,
                               direction = 'vertical',
                           }: RadioGroupProps) => {
    const containerClasses = clsx(
        'flex gap-4',
        direction === 'horizontal' ? 'flex-row' : 'flex-col'
    )

    const handleChange = (optionValue: string | number) => {
        onChange?.(optionValue)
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
                            type="radio"
                            name={name}
                            value={option.value}
                            checked={value === option.value}
                            onChange={() => handleChange(option.value)}
                            disabled={disabled || option.disabled}
                            className={clsx(checkboxClasses, 'rounded-full')}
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

RadioGroup.displayName = 'RadioGroup'
