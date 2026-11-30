import type {ReactElement} from 'react';

interface FilterCheckboxProps {
    label: string;
    checked: boolean;
    onChange: (checked: boolean) => void;
}

export function FilterCheckbox({label, checked, onChange}: FilterCheckboxProps): ReactElement {
    return (
        <label className="inline-flex items-center gap-2 text-sm text-text-primary cursor-pointer select-none">
            <input
                type="checkbox"
                checked={checked}
                onChange={(e) => onChange(e.target.checked)}
                className="w-4 h-4 accent-primary"
            />
            {label}
        </label>
    );
}
