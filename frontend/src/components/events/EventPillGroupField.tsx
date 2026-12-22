import type {ReactElement} from 'react';
import {useField} from 'formik';
import {PillGroup} from '../UI/PillGroup.tsx';
import {FieldWrapper} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {fieldLabel} from '../HalNavigator2/halforms/fields/fieldLabel.ts';
import {useHalFormOptions} from '../../hooks/useHalFormOptions.ts';
import {useMediaQuery} from '../../hooks/useMediaQuery.ts';
import {labels} from '../../localization';

export const EventPillGroupField = ({prop, errorText, renderMode = 'field'}: HalFormsInputProps): ReactElement => {
    const [field, , helpers] = useField<string>(prop.name);
    const {options} = useHalFormOptions(prop.options, prop);
    const isNarrow = useMediaQuery('(max-width: 639px)');
    const label = fieldLabel(prop);

    const pills = options.map((option) => ({
        value: String(option.value),
        label: isNarrow && option.value === 'COMBINED' ? labels.eventForm.combinedTransportShort : option.label,
    }));

    return (
        <FieldWrapper label={renderMode === 'field' ? label : undefined} required={prop.required} error={errorText}>
            <PillGroup
                ariaLabel={label}
                options={pills}
                selectedValue={field.value}
                onChange={(value) => helpers.setValue(value, true)}
                disabledValues={prop.readOnly ? pills.map(p => p.value) : undefined}
                className="flex-wrap"
            />
        </FieldWrapper>
    );
};
