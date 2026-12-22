import {getIn} from 'formik';

/** Item errors are stored by index, so they have to move together with the items after a removed one. */
export const errorsWithoutItem = (errors: unknown, name: string, index: number): string | undefined => {
    const items: unknown = getIn(errors, name);
    if (!Array.isArray(items)) return undefined;
    const rest = items.slice();
    rest.splice(index, 1);
    // Formik's setFieldError is typed for a message only, but stores whatever it gets at the path.
    return rest as unknown as string;
};
