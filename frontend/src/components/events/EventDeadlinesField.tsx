import type {ReactElement} from 'react';
import {useField} from 'formik';
import {TextField} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {labels} from '../../localization';
import {formErrorText} from './formErrorText.ts';

const DEADLINE_COUNT = 3;

export const EventDeadlinesField = ({prop, errorText}: HalFormsInputProps): ReactElement => {
    const [field, meta, helpers] = useField<string[] | string>(prop.name);
    const deadlines = Array.isArray(field.value) ? field.value : [];
    const error = errorText ?? (meta.touched ? formErrorText(meta.error) : undefined);

    // Deadlines are sequential: clearing one drops the later ones, so the array never has holes.
    const setDeadline = (index: number, value: string) => {
        const earlier = deadlines.slice(0, index);
        helpers.setValue(value === '' ? earlier : [...earlier, value, ...deadlines.slice(index + 1)]);
    };

    return (
        <div>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                {Array.from({length: DEADLINE_COUNT}, (_, index) => (
                    <TextField
                        key={index}
                        type="date"
                        name={`${prop.name}.${index}`}
                        label={labels.eventForm.deadline(index + 1)}
                        value={deadlines[index] ?? ''}
                        disabled={prop.readOnly || (index > 0 && !deadlines[index - 1])}
                        onChange={(e) => setDeadline(index, e.target.value)}
                        onBlur={field.onBlur}
                    />
                ))}
            </div>
            {error && <p className="mt-1 text-sm text-error font-medium">{error}</p>}
        </div>
    );
};
