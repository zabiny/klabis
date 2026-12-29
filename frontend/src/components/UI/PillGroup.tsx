import { type ReactElement } from 'react';

export interface PillGroupOption<T> {
    value: T;
    label: string;
}

export interface PillGroupProps<T> {
    options: PillGroupOption<T>[];
    selectedValue: T;
    onChange: (value: T) => void;
    ariaLabel: string;
    className?: string;
    disabledValues?: T[];
    disabledTooltip?: string;
}

export function PillGroup<T>({
    options,
    selectedValue,
    onChange,
    ariaLabel,
    className,
    disabledValues,
    disabledTooltip,
}: PillGroupProps<T>): ReactElement {
    return (
        <div
            className={`inline-flex max-w-full flex-wrap gap-0.5 rounded-md border border-border bg-surface-sunken p-[3px]${className ? ` ${className}` : ''}`}
            role="group"
            aria-label={ariaLabel}
        >
            {options.map(({ value, label }) => {
                const isDisabled = disabledValues?.includes(value) ?? false;
                return (
                    <button
                        key={String(value)}
                        type="button"
                        aria-pressed={selectedValue === value}
                        aria-disabled={isDisabled || undefined}
                        title={isDisabled ? disabledTooltip : undefined}
                        onClick={isDisabled ? undefined : () => onChange(value)}
                        className={`h-[26px] whitespace-nowrap rounded-[5px] px-3 text-sm font-medium transition-colors focus-visible:outline focus-visible:outline-2 focus-visible:outline-focus-ring ${
                            isDisabled
                                ? 'text-text-muted cursor-not-allowed opacity-50'
                                : selectedValue === value
                                  ? 'bg-surface text-text shadow-sm'
                                  : 'text-text-muted hover:text-text'
                        }`}
                    >
                        {label}
                    </button>
                );
            })}
        </div>
    );
}
