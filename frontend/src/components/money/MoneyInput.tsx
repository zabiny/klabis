import {type FocusEvent, type ReactElement, useState} from 'react';
import clsx from 'clsx';
import {Lock} from 'lucide-react';
import {TextField} from '../UI/forms';
import {labels} from '../../localization';
import {DEFAULT_CURRENCY, formatMoney, parseMoney, parseMoneyInput, toApiText} from '../../utils/money.ts';
import {moneyInputError, type MoneyRules} from './moneyInputError.ts';

export interface MoneyInputProps extends MoneyRules {
    /** API text such as "250 CZK"; null or empty for no amount. */
    value: string | null | undefined;
    /**
     * Called on every keystroke: the API text, null for an empty field, or the typed text as it is
     * when it is not an amount. `moneyInputError` says whether the value may be sent.
     */
    onChange: (value: string | null) => void;
    onBlur?: (event: FocusEvent<HTMLInputElement>) => void;
    /** Error from outside (form validation, server); takes precedence over the field's own. */
    error?: string;
    label?: string;
    ariaLabel?: string;
    placeholder?: string;
    name?: string;
    required?: boolean;
    disabled?: boolean;
    /** Shows the value without allowing to change it, marked by a lock. */
    readOnly?: boolean;
    compact?: boolean;
    tone?: 'success' | 'danger';
    /** Sign shown in front of the amount, e.g. of a deposit or a payment; never part of the value. */
    sign?: '+' | '−';
}

const toneClasses = {
    success: 'border-success bg-success-subtle font-semibold text-success hover:border-success',
    danger: 'border-danger bg-danger-subtle font-semibold text-danger hover:border-danger',
};

const toneTextClasses = {success: 'text-success', danger: 'text-danger'};

interface FieldState {
    value: string;
    text: string;
    currency: string;
    left: boolean;
}

const fromValue = (value: string): FieldState => {
    const money = parseMoney(value);
    return {
        value,
        text: money ? formatMoney(value) : value,
        currency: money?.currency ?? DEFAULT_CURRENCY,
        left: false,
    };
};

export const MoneyInput = ({
    value, onChange, onBlur, error, label, ariaLabel, placeholder = labels.moneyInput.placeholder, name, required, disabled, positive, czkOnly, czkOnlyMessage,
    readOnly, compact, tone, sign,
}: MoneyInputProps): ReactElement => {
    const current = value ?? '';
    const [state, setState] = useState(() => fromValue(current));
    // A value this field did not send came from outside (reset, loaded data), so it replaces the text.
    if (state.value !== current) setState(fromValue(current));

    const change = (text: string) => {
        const result = parseMoneyInput(text, state.currency);
        const next = result.kind === 'valid' ? toApiText(result.money) : result.kind === 'empty' ? null : text.trim();
        const currency = result.kind === 'valid' ? result.money.currency
            : result.kind === 'empty' ? DEFAULT_CURRENCY : state.currency;
        setState({value: next ?? '', text, currency, left: false});
        onChange(next);
    };

    const blur = (event: FocusEvent<HTMLInputElement>) => {
        const money = parseMoney(state.value);
        setState({...state, text: money ? formatMoney(state.value) : state.text, left: true});
        onBlur?.(event);
    };

    const shownError = error ?? (state.left ? moneyInputError(state.value, {positive, czkOnly, czkOnlyMessage}) : undefined);

    return (
        <TextField
            label={label}
            aria-label={ariaLabel}
            aria-invalid={shownError ? true : undefined}
            name={name}
            required={required}
            disabled={disabled}
            readOnly={readOnly}
            compact={compact}
            className={clsx('num', tone && toneClasses[tone])}
            startAdornment={sign && <span className={clsx('font-semibold', tone && toneTextClasses[tone])}>{sign}</span>}
            endAdornment={readOnly && <Lock className="h-4 w-4" data-testid="money-input-lock" aria-hidden="true"/>}
            error={shownError}
            placeholder={placeholder}
            autoComplete="off"
            value={state.text}
            onChange={(e) => change(e.target.value)}
            onBlur={blur}
        />
    );
};
