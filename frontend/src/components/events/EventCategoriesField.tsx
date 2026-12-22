import type {ReactElement} from 'react';
import {getIn, useField, useFormikContext} from 'formik';
import {Plus, X} from 'lucide-react';
import {Button} from '../UI';
import {TextField} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {labels} from '../../localization';
import {CategoryPresetPickerButton} from './CategoryPresetPickerButton.tsx';

const DEFAULT_CURRENCY = 'CZK';

interface CategoryRowValue {
    id?: string;
    name?: string;
    fee?: {amount: number | string; currency: string} | null;
}

/**
 * The category's `id` is carried in Formik state but never surfaced as an input —
 * it must round-trip unchanged so the backend keeps updating the same category
 * (matching by id) instead of deleting and recreating it, which would unlink registrations.
 */
export const EventCategoriesField = ({prop, errorText}: HalFormsInputProps): ReactElement => {
    const [field, , helpers] = useField<CategoryRowValue[] | string>(prop.name);
    const {errors} = useFormikContext();
    const categories = Array.isArray(field.value) ? field.value : [];

    const update = (index: number, change: Partial<CategoryRowValue>) =>
        helpers.setValue(categories.map((category, i) => i === index ? {...category, ...change} : category));

    const updateFee = (index: number, amount: string) => update(index, {
        fee: amount === '' ? null : {amount, currency: categories[index].fee?.currency || DEFAULT_CURRENCY},
    });

    const rowError = (path: string): string | undefined => {
        const error: unknown = getIn(errors, `${prop.name}.${path}`);
        return typeof error === 'string' ? error : undefined;
    };

    return (
        <div className="flex flex-col gap-3">
            {categories.length > 0 && (
                <table className="w-full">
                    <thead>
                    <tr className="text-left text-xs uppercase font-semibold text-text-secondary">
                        <th className="pb-2 pr-2">{labels.eventForm.categoryColumn}</th>
                        <th className="pb-2 pr-2">{labels.eventForm.categoryFeeColumn}</th>
                        <th/>
                    </tr>
                    </thead>
                    <tbody>
                    {categories.map((category, index) => (
                        <tr key={index} data-testid="collection-item" className="align-top">
                            <td className="pb-2 pr-2">
                                <TextField
                                    name={`${prop.name}.${index}.name`}
                                    aria-label={labels.fields.categories}
                                    required
                                    disabled={prop.readOnly}
                                    error={rowError(`${index}.name`)}
                                    value={category.name ?? ''}
                                    onChange={(e) => update(index, {name: e.target.value})}
                                    onBlur={field.onBlur}
                                />
                            </td>
                            <td className="pb-2 pr-2">
                                <div className="flex items-start gap-2">
                                    <TextField
                                        type="number"
                                        name={`${prop.name}.${index}.fee.amount`}
                                        aria-label={labels.fields.categoryFee}
                                        disabled={prop.readOnly}
                                        error={rowError(`${index}.fee.amount`)}
                                        value={category.fee?.amount ?? ''}
                                        onChange={(e) => updateFee(index, e.target.value)}
                                        onBlur={field.onBlur}
                                    />
                                    <span className="py-1.5 text-sm text-text-secondary">
                                        {(category.fee?.currency ?? DEFAULT_CURRENCY) === DEFAULT_CURRENCY ? 'Kč' : category.fee?.currency}
                                    </span>
                                </div>
                            </td>
                            <td className="pb-2">
                                {!prop.readOnly && (
                                    <Button
                                        type="button"
                                        variant="danger-ghost"
                                        size="sm"
                                        aria-label={labels.eventForm.removeCategory}
                                        onClick={() => helpers.setValue(categories.filter((_, i) => i !== index))}
                                    >
                                        <X className="w-4 h-4"/>
                                    </Button>
                                )}
                            </td>
                        </tr>
                    ))}
                    </tbody>
                </table>
            )}
            {errorText && <p className="text-sm text-error font-medium">{errorText}</p>}
            {!prop.readOnly && (
                <div className="flex flex-wrap gap-2">
                    <Button
                        type="button"
                        variant="secondary"
                        size="sm"
                        startIcon={<Plus className="w-4 h-4"/>}
                        onClick={() => helpers.setValue([...categories, {}])}
                    >
                        {labels.eventForm.addCategory}
                    </Button>
                    <CategoryPresetPickerButton/>
                </div>
            )}
        </div>
    );
};
