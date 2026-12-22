import {type ReactElement, useState} from 'react';
import {useField} from 'formik';
import {TextField} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {labels} from '../../localization';
import {formErrorText} from '../HalNavigator2/halforms/formErrorText.ts';

const DEADLINE_COUNT = 3;

export const EventDeadlinesField = ({prop, errorText}: HalFormsInputProps): ReactElement => {
    const [field, meta, helpers] = useField<string[] | string>(prop.name);
    const deadlines = Array.isArray(field.value) ? field.value : [];
    const error = errorText ?? (meta.touched ? formErrorText(meta.error) : undefined);

    // Deadlines are sequential, so the value never has holes: it ends before the first empty one. A native date input
    // also reports '' while a date is being typed, so the later dates stay in this draft until the field is left.
    const [draft, setDraft] = useState<string[] | null>(null);
    const shown = draft ?? deadlines;

    const setDeadline = (index: number, value: string) => {
        const next = Array.from({length: DEADLINE_COUNT}, (_, i) => (i === index ? value : shown[i]) ?? '');
        const firstEmpty = next.indexOf('');
        const filled = firstEmpty < 0 ? next : next.slice(0, firstEmpty);
        helpers.setValue(filled);
        setDraft(next.slice(filled.length).some(Boolean) ? next : null);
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
                        value={shown[index] ?? ''}
                        disabled={prop.readOnly || (index > 0 && !shown[index - 1])}
                        onChange={(e) => setDeadline(index, e.target.value)}
                        onBlur={(e) => {
                            setDraft(null);
                            field.onBlur(e);
                        }}
                    />
                ))}
            </div>
            {error && <p data-field-error className="mt-1 text-sm text-error font-medium">{error}</p>}
        </div>
    );
};
