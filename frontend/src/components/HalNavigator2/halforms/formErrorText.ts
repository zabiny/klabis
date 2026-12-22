/** First message of a Formik error, which is a nested array or object for errors of list items and sub-fields. */
export const formErrorText = (error: unknown): string | undefined => {
    if (typeof error === 'string') return error || undefined;
    if (error && typeof error === 'object') {
        return Object.values(error).map(formErrorText).find(Boolean);
    }
    return undefined;
};
