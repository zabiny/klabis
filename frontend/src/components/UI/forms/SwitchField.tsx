import clsx from 'clsx'
import {FieldWrapper} from './FieldWrapper.tsx'
import type {SwitchFieldProps} from './types.ts'

/**
 * SwitchField component for boolean toggle input
 * Replaces MUI Switch
 */
export const SwitchField = ({
                                label,
                                error,
                                required,
                                helpText,
                                disabled,
                                className,
                                name,
                                checked,
                                onChange,
                            }: SwitchFieldProps) => {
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
        >
            <label className="flex items-center cursor-pointer group">
                <div
                    className={clsx(
                        'relative inline-flex items-center h-6 rounded-full w-10',
                        'transition-colors duration-300',
                        'focus-within:outline focus-within:outline-2 focus-within:outline-focus-ring focus-within:outline-offset-2',
                        disabled && 'opacity-50 cursor-not-allowed',
                        checked
                            ? 'bg-primary'
                            : 'bg-border-strong'
                    )}
                    role="switch"
                    aria-checked={checked}
                    aria-label={label || name}
                    aria-disabled={disabled}
                >
                    <input
                        type="checkbox"
                        name={name}
                        checked={checked}
                        onChange={handleChange}
                        disabled={disabled}
                        className="sr-only"
                    />
                    {/* Toggle knob */}
                    <div
                        className={clsx(
                            'inline-block h-[18px] w-[18px] transform rounded-full bg-on-primary',
                            'transition-transform duration-300',
                            checked ? 'translate-x-[19px]' : 'translate-x-[3px]',
                            'shadow-sm'
                        )}
                    />
                </div>
            </label>
        </FieldWrapper>
    )
}

SwitchField.displayName = 'SwitchField'
