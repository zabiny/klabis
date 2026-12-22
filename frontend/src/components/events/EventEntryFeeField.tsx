import type {ReactElement} from 'react';
import {useField} from 'formik';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {fieldLabel} from '../HalNavigator2/halforms/fields/fieldLabel.ts';
import {formErrorText} from '../HalNavigator2/halforms/formErrorText.ts';
import {EventMoneyInput, type MoneyAmount} from './EventMoneyInput.tsx';

export const EventEntryFeeField = ({prop, errorText, renderMode = 'field'}: HalFormsInputProps): ReactElement => {
    const [field, meta, helpers] = useField<MoneyAmount | null | ''>(prop.name);

    return (
        <EventMoneyInput
            name={`${prop.name}.amount`}
            label={renderMode === 'field' ? fieldLabel(prop) : undefined}
            ariaLabel={renderMode === 'input' ? fieldLabel(prop) : undefined}
            value={field.value}
            originalValue={meta.initialValue}
            onChange={(value) => helpers.setValue(value)}
            onBlur={field.onBlur}
            required={prop.required}
            disabled={prop.readOnly}
            error={errorText ?? (meta.touched ? formErrorText(meta.error) : undefined)}
        />
    );
};
