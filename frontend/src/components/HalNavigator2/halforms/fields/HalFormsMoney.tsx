import {type ReactElement, useCallback} from 'react';
import {useField} from 'formik';
import {MoneyInput} from '../../../money/MoneyInput.tsx';
import {moneyInputError, type MoneyRules} from '../../../money/moneyInputError.ts';
import {formatMoney} from '../../../../utils/money.ts';
import {ReadOnlyDisplay} from '../ReadOnlyDisplay.tsx';
import {formErrorText} from '../formErrorText.ts';
import type {HalFormsInputProps} from '../types.ts';
import {fieldLabel} from './fieldLabel.ts';

/**
 * HAL+FORMS input type "Money". The template does not say what a field admits, so a fields factory
 * sets `czkOnly` / `positive`; without them the server is left to refuse the value.
 */
export const HalFormsMoney = ({
    prop, errorText, renderMode = 'field', positive, czkOnly, czkOnlyMessage,
}: HalFormsInputProps & MoneyRules): ReactElement => {
    const validate = useCallback(
        (value: unknown) => moneyInputError(value, {positive, czkOnly, czkOnlyMessage}),
        [positive, czkOnly, czkOnlyMessage],
    );
    const [field, meta, helpers] = useField<string | null>({name: prop.name, validate});
    const label = renderMode === 'field' ? fieldLabel(prop) : undefined;

    if (prop.readOnly) {
        return <ReadOnlyDisplay
            label={label}
            value={field.value ? formatMoney(field.value) : '—'}
            renderMode={renderMode}
        />;
    }

    return (
        <MoneyInput
            name={prop.name}
            label={label}
            ariaLabel={renderMode === 'input' ? fieldLabel(prop) : undefined}
            value={field.value}
            onChange={(value) => helpers.setValue(value)}
            onBlur={field.onBlur}
            required={prop.required}
            error={errorText ?? (meta.touched ? formErrorText(meta.error) : undefined)}
            positive={positive}
            czkOnly={czkOnly}
            czkOnlyMessage={czkOnlyMessage}
        />
    );
};
