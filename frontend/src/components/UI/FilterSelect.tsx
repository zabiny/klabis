import type {ReactElement, ReactNode} from 'react';

interface FilterSelectProps {
    id: string;
    label: string;
    value: string | number;
    onChange: (value: string) => void;
    children: ReactNode;
}

export function FilterSelect({id, label, value, onChange, children}: FilterSelectProps): ReactElement {
    return (
        <div className="flex items-center gap-1.5">
            <label htmlFor={id} className="text-sm text-text-primary whitespace-nowrap">
                {label}
            </label>
            <select
                id={id}
                aria-label={label}
                value={value}
                onChange={(e) => onChange(e.target.value)}
                className="form-select text-sm border border-border rounded pl-2 py-1 bg-surface text-text-primary focus:outline-none focus:ring-1 focus:ring-primary"
            >
                {children}
            </select>
        </div>
    );
}
