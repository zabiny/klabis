import type {ReactElement} from 'react';
import {useFormikContext} from 'formik';
import {Alert} from '../UI';
import {labels} from '../../localization';

interface EventCategoryRemovalWarningProps {
    /** Categories the event had when the form was opened. */
    originalCategories: ReadonlyArray<{id?: string}>;
    registrations: ReadonlyArray<{category?: {id?: string} | null}>;
}

/**
 * Compares by category id, so a preset (which replaces the list with categories without ids) counts too.
 */
export const EventCategoryRemovalWarning = ({originalCategories, registrations}: EventCategoryRemovalWarningProps): ReactElement | null => {
    const {values} = useFormikContext<{categories?: Array<{id?: string}> | string}>();
    const keptIds = new Set(Array.isArray(values.categories) ? values.categories.map(category => category.id) : []);
    const removedIds = new Set(originalCategories.map(category => category.id).filter(id => id && !keptIds.has(id)));
    const count = registrations.filter(registration => removedIds.has(registration.category?.id)).length;

    return count > 0 ? <Alert severity="warning">{labels.eventForm.removedCategoriesWarning(count)}</Alert> : null;
};
