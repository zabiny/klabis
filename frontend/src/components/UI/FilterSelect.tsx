import type {ReactElement, ReactNode} from 'react';
import {controlClasses, controlSizeClasses} from './forms/controlClasses.ts';

interface FilterSelectProps {
    id: string;
    label: string;
    value: string | number;
    onChange: (value: string) => void;
    children: ReactNode;
}

export function FilterSelect({id, label, value, onChange, children}: FilterSelectProps): ReactElement {
    return (
        <div className="flex min-w-0 max-w-full items-center gap-2">
            <label htmlFor={id} className="text-sm font-medium text-text whitespace-nowrap">
                {label}
            </label>
            <select
                id={id}
                aria-label={label}
                value={value}
                onChange={(e) => onChange(e.target.value)}
                className={`form-select ${controlClasses} ${controlSizeClasses.compact} !w-auto min-w-0 !pr-8`}
            >
                {children}
            </select>
        </div>
    );
}
