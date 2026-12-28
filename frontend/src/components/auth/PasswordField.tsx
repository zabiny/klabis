import { useState, type ChangeEvent } from 'react';
import {Eye, EyeOff} from 'lucide-react';
import clsx from 'clsx';
import { TextField } from '../UI/forms/TextField';

interface PasswordFieldProps {
    name: string;
    label: string;
    value: string;
    onChange: (value: string) => void;
    error?: string;
    required?: boolean;
    placeholder?: string;
    autoComplete?: string;
    className?: string;
}

/**
 * PasswordField - Text input with show/hide password toggle
 */
export const PasswordField = ({
    name,
    label,
    value,
    onChange,
    error,
    required = false,
    placeholder,
    autoComplete,
    className,
}: PasswordFieldProps) => {
    const [showPassword, setShowPassword] = useState(false);

    return (
        <div className="relative">
            <TextField
                name={name}
                type={showPassword ? 'text' : 'password'}
                label={label}
                value={value}
                onChange={(e: ChangeEvent<HTMLInputElement>) => onChange(e.target.value)}
                error={error}
                required={required}
                placeholder={placeholder}
                autoComplete={autoComplete}
                className={clsx('pr-10', className)}
            />
            <button
                type="button"
                onClick={() => setShowPassword(!showPassword)}
                className="absolute right-3 top-[2.1rem] text-text-muted hover:text-text focus:outline-none focus:text-text transition-colors"
                aria-label={showPassword ? 'Skrýt heslo' : 'Ukázat heslo'}
                tabIndex={-1}
            >
                {showPassword ? <EyeOff className="h-5 w-5" aria-hidden="true"/> : <Eye className="h-5 w-5" aria-hidden="true"/>}
            </button>
        </div>
    );
};

PasswordField.displayName = 'PasswordField';
