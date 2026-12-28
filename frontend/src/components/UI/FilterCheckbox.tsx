import type {ReactElement} from 'react';
import {checkboxClasses} from './forms/controlClasses.ts';

interface FilterCheckboxProps {
    label: string;
    checked: boolean;
    onChange: (checked: boolean) => void;
}

export function FilterCheckbox({label, checked, onChange}: FilterCheckboxProps): ReactElement {
    return (
        <label className="inline-flex items-center gap-2 text-sm text-text cursor-pointer select-none">
            <input
                type="checkbox"
                checked={checked}
                onChange={(e) => onChange(e.target.checked)}
                className={`${checkboxClasses} rounded-sm`}
            />
            {label}
        </label>
    );
}
