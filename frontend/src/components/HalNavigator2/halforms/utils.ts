import {type HalFormsProperty} from "../../../api";

// Backend sends "multi" instead of "multiple" — normalizes both to a single boolean
export const isMultipleProperty = (prop: HalFormsProperty): boolean => !!(prop.multiple || prop.multi);

export function sanitizeFormValues(values: Record<string, unknown>): Record<string, unknown> {
    return Object.fromEntries(
        Object.entries(values).map(([key, value]) => [key, value === '' ? null : value])
    );
}
