import type {ReactElement} from 'react';
import {useField} from 'formik';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {fieldLabel} from '../HalNavigator2/halforms/fields/fieldLabel.ts';

/** A checkbox with its label beside it. */
export const EventCheckboxField = ({prop, errorText}: HalFormsInputProps): ReactElement => {
    const [field] = useField({name: prop.name, type: 'checkbox'});

    return (
        <div>
            <label className="flex items-center gap-2 text-sm text-text-primary cursor-pointer">
                <input
                    type="checkbox"
                    {...field}
                    disabled={prop.readOnly}
                    className="w-4 h-4 rounded border-2 border-border accent-primary cursor-pointer focus:outline-none focus:ring-2 focus:ring-primary disabled:opacity-50 disabled:cursor-not-allowed"
                />
                {fieldLabel(prop)}
            </label>
            {errorText && <p data-field-error className="mt-1 text-sm text-error font-medium">{errorText}</p>}
        </div>
    );
};
