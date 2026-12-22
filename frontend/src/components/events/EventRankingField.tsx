import type {ReactElement} from 'react';
import {useField} from 'formik';
import {SelectField} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {fieldLabel} from '../HalNavigator2/halforms/fields/fieldLabel.ts';
import {useHalFormOptions} from '../../hooks/useHalFormOptions.ts';
import {labels} from '../../localization';

export const EventRankingField = ({prop, errorText, renderMode = 'field'}: HalFormsInputProps): ReactElement => {
    const [field, meta] = useField<string | null | undefined>(prop.name);
    const {options, isLoading} = useHalFormOptions(prop.options, prop);

    // ORIS may list nothing (switched off, not reachable) and the stored level still has to stay selected.
    const missing = [...new Set([meta.initialValue, field.value])]
        .filter((value): value is string => !!value && !options.some(option => option.value === value))
        .map(value => ({value, label: value}));

    return (
        <SelectField
            {...field}
            value={field.value ?? ''}
            label={renderMode === 'field' ? fieldLabel(prop) : undefined}
            aria-label={renderMode === 'input' ? fieldLabel(prop) : undefined}
            placeholder={isLoading ? labels.ui.loading : labels.eventForm.selectPlaceholder}
            disabled={prop.readOnly}
            required={prop.required}
            error={errorText}
            options={[...missing, ...options]}
            className="w-full"
        />
    );
};
