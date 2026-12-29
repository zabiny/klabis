import { type ChangeEvent, type ReactElement, useCallback, useEffect, useRef, useState } from 'react';
import { Search } from 'lucide-react';
import { controlClasses, controlSizeClasses } from './forms/controlClasses.ts';

export interface FulltextSearchInputProps {
    value: string;
    onChange: (value: string) => void;
    placeholder: string;
    ariaLabel: string;
    className?: string;
    minChars?: number;
    debounceMs?: number;
}

export function FulltextSearchInput({
    value,
    onChange,
    placeholder,
    ariaLabel,
    className,
    minChars = 2,
    debounceMs = 250,
}: FulltextSearchInputProps): ReactElement {
    const [inputValue, setInputValue] = useState(value);
    const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);
    const lastEmittedRef = useRef<string | null>(null);
    // The debounced callback must call the latest onChange: an older one closes over a stale filter value
    // and would overwrite filters changed while the debounce was pending.
    const onChangeRef = useRef(onChange);

    useEffect(() => {
        onChangeRef.current = onChange;
    }, [onChange]);

    useEffect(
        () => () => {
            if (debounceRef.current) clearTimeout(debounceRef.current);
        },
        [],
    );

    // The parent echoing the emitted value back must not replace what the user has typed (trailing
    // space, text shorter than minChars); only a value coming from elsewhere does.
    useEffect(() => {
        if (value === lastEmittedRef.current) return;
        lastEmittedRef.current = null;
        if (debounceRef.current) clearTimeout(debounceRef.current);
        setInputValue(value);
    }, [value]);

    const handleChange = useCallback(
        (e: ChangeEvent<HTMLInputElement>) => {
            const raw = e.target.value;
            setInputValue(raw);

            if (debounceRef.current) clearTimeout(debounceRef.current);
            debounceRef.current = setTimeout(() => {
                const trimmed = raw.trim();
                const effectiveValue = trimmed.length >= minChars ? trimmed : '';
                if (effectiveValue === lastEmittedRef.current) return;
                lastEmittedRef.current = effectiveValue;
                onChangeRef.current(effectiveValue);
            }, debounceMs);
        },
        [minChars, debounceMs],
    );

    const input = (
        <input
            type="text"
            value={inputValue}
            onChange={handleChange}
            placeholder={placeholder}
            aria-label={ariaLabel}
            className={className ?? `${controlClasses} ${controlSizeClasses.compact} !pl-9`}
        />
    );

    // A caller with its own classes lays the input out itself.
    if (className !== undefined) return input;

    return (
        <div className="relative min-w-40 flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-text-muted" aria-hidden="true"/>
            {input}
        </div>
    );
}
