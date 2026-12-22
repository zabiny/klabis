import type {FocusEvent, ReactElement} from 'react';
import clsx from 'clsx';
import {FieldWrapper, TextField} from '../UI/forms';
import {useFieldId} from '../UI/forms/useFieldId.ts';

const DEFAULT_CURRENCY = 'CZK';

export interface MoneyAmount {
    amount: number | string;
    currency: string;
}

interface EventMoneyInputProps {
    name: string;
    label?: string;
    ariaLabel?: string;
    value: MoneyAmount | null | '' | undefined;
    /** The value the form was opened with; its currency is kept even after the amount was cleared. */
    originalValue: MoneyAmount | null | '' | undefined;
    onChange: (value: MoneyAmount | null) => void;
    onBlur?: (event: FocusEvent<HTMLInputElement>) => void;
    required?: boolean;
    disabled?: boolean;
    error?: string;
}

/** One amount input with its currency beside it. A new amount is in CZK. */
export const EventMoneyInput = ({
    name, label, ariaLabel, value, originalValue, onChange, onBlur, required, disabled, error,
}: EventMoneyInputProps): ReactElement => {
    const id = useFieldId();
    const currency = (value || originalValue || undefined)?.currency || DEFAULT_CURRENCY;

    return (
        // The error is rendered below the whole row, so the currency stays beside the input.
        <FieldWrapper label={label} required={required} error={error} id={id}>
            <div className="flex items-center gap-2">
                <TextField
                    id={id}
                    type="number"
                    min={0}
                    name={name}
                    aria-label={ariaLabel}
                    required={required}
                    disabled={disabled}
                    className={clsx(error && 'border-error')}
                    value={value ? value.amount : ''}
                    onChange={(e) => onChange(e.target.value === '' ? null : {amount: e.target.value, currency})}
                    onBlur={onBlur}
                />
                <span className="text-sm text-text-secondary">{currency === DEFAULT_CURRENCY ? 'Kč' : currency}</span>
            </div>
        </FieldWrapper>
    );
};
