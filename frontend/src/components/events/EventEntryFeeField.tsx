import type {ReactElement} from 'react';
import {useField} from 'formik';
import {TextField} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {fieldLabel} from '../HalNavigator2/halforms/fields/fieldLabel.ts';
import {formErrorText} from './formErrorText.ts';

const DEFAULT_CURRENCY = 'CZK';

interface MoneyAmount {
    amount: number | string;
    currency: string;
}

export const EventEntryFeeField = ({prop, errorText, renderMode = 'field'}: HalFormsInputProps): ReactElement => {
    const [field, meta, helpers] = useField<MoneyAmount | null | ''>(prop.name);
    // The initial value keeps the currency of an existing fee even after the amount was cleared.
    const currency = field.value ? field.value.currency : (meta.initialValue ? meta.initialValue.currency : DEFAULT_CURRENCY);

    return (
        <div className="flex items-end gap-2">
            <TextField
                type="number"
                min={0}
                name={`${prop.name}.amount`}
                label={renderMode === 'field' ? fieldLabel(prop) : undefined}
                aria-label={renderMode === 'input' ? fieldLabel(prop) : undefined}
                required={prop.required}
                disabled={prop.readOnly}
                error={errorText ?? (meta.touched ? formErrorText(meta.error) : undefined)}
                value={field.value ? field.value.amount : ''}
                onChange={(e) => helpers.setValue(e.target.value === '' ? null : {amount: e.target.value, currency})}
                onBlur={field.onBlur}
            />
            <span className="py-1.5 text-sm text-text-secondary">{currency === DEFAULT_CURRENCY ? 'Kč' : currency}</span>
        </div>
    );
};
