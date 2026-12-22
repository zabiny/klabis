import {type ReactElement, useCallback} from 'react';
import {getIn, useField, useFormikContext} from 'formik';
import {Plus, X} from 'lucide-react';
import {Button} from '../UI';
import {TextField} from '../UI/forms';
import type {HalFormsInputProps} from '../HalNavigator2/halforms';
import {labels} from '../../localization';
import {CategoryPresetPickerButton} from './CategoryPresetPickerButton.tsx';
import {MoneyInput} from '../money/MoneyInput.tsx';
import {moneyInputError} from '../money/moneyInputError.ts';
import {errorsWithoutItem} from '../HalNavigator2/halforms/errorsWithoutItem.ts';
import {formErrorText} from '../HalNavigator2/halforms/formErrorText.ts';

interface CategoryRowValue {
    id?: string;
    name?: string;
    fee?: string | null;
}

/**
 * Key of a row that follows it when earlier rows are removed: new rows have no id, and the money field
 * holds the typed text and currency of its own row. An edited row is a new object, so `update` hands the key over.
 */
const rowKeys = new WeakMap<CategoryRowValue, number>();
let lastRowKey = 0;

const rowKey = (category: CategoryRowValue): number => {
    let key = rowKeys.get(category);
    if (key === undefined) {
        key = ++lastRowKey;
        rowKeys.set(category, key);
    }
    return key;
};

/**
 * The category's `id` is carried in Formik state but never surfaced as an input —
 * it must round-trip unchanged so the backend keeps updating the same category
 * (matching by id) instead of deleting and recreating it, which would unlink registrations.
 */
export const EventCategoriesField = ({prop, errorText}: HalFormsInputProps): ReactElement => {
    const validate = useCallback((value: CategoryRowValue[] | string) => {
        if (!Array.isArray(value)) return undefined;
        const errors = value.map(category => {
            const fee = moneyInputError(category.fee, {});
            return fee ? {fee} : undefined;
        });
        // Formik's validator is typed for a message only, but stores whatever it gets at the path.
        return errors.some(Boolean) ? errors as unknown as string : undefined;
    }, []);
    const [field, , helpers] = useField<CategoryRowValue[] | string>({name: prop.name, validate});
    const {errors, setFieldError} = useFormikContext();
    const categories = Array.isArray(field.value) ? field.value : [];

    const update = (index: number, change: Partial<CategoryRowValue>) =>
        helpers.setValue(categories.map((category, i) => {
            if (i !== index) return category;
            const changed = {...category, ...change};
            rowKeys.set(changed, rowKey(category));
            return changed;
        }));

    const remove = (index: number) => {
        helpers.setValue(categories.filter((_, i) => i !== index));
        setFieldError(prop.name, errorsWithoutItem(errors, prop.name, index));
    };

    const rowError = (path: string): string | undefined => formErrorText(getIn(errors, `${prop.name}.${path}`));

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
                        <tr key={rowKey(category)} data-testid="collection-item" className="align-top">
                            <td className="pb-2 pr-2">
                                <TextField
                                    name={`${prop.name}.${index}.name`}
                                    aria-label={labels.fields.categories}
                                    required
                                    disabled={prop.readOnly}
                                    error={rowError(`${index}.name`) ?? (typeof getIn(errors, `${prop.name}.${index}`) === 'string' ? rowError(`${index}`) : undefined)}
                                    value={category.name ?? ''}
                                    onChange={(e) => update(index, {name: e.target.value})}
                                    onBlur={field.onBlur}
                                />
                            </td>
                            <td className="pb-2 pr-2">
                                <MoneyInput
                                    name={`${prop.name}.${index}.fee`}
                                    ariaLabel={labels.fields.categoryFee}
                                    placeholder={labels.eventForm.categoryFeePlaceholder}
                                    disabled={prop.readOnly}
                                    error={rowError(`${index}.fee`)}
                                    value={category.fee}
                                    onChange={(fee) => update(index, {fee})}
                                    onBlur={field.onBlur}
                                />
                            </td>
                            <td className="pb-2">
                                {!prop.readOnly && (
                                    <Button
                                        type="button"
                                        variant="danger-ghost"
                                        size="sm"
                                        aria-label={labels.eventForm.removeCategory}
                                        onClick={() => remove(index)}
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
                        onClick={() => helpers.setValue([...categories, {name: ''}])}
                    >
                        {labels.eventForm.addCategory}
                    </Button>
                    <CategoryPresetPickerButton/>
                </div>
            )}
        </div>
    );
};
