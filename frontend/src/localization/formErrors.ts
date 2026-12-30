import {ApiError, VALIDATION_FAILED} from '../api/apiError';
import {describeError} from './describeError';

/** Messages of a rejected request by field path, including the one of an error that names a single field. */
export function fieldMessages(error: ApiError): Record<string, string> {
    return error.field && !error.fieldErrors[error.field]
        ? {...error.fieldErrors, [error.field]: describeError(error)}
        : error.fieldErrors;
}

/** Template property a path such as `rules.0.fixedAmount` or `address.city` belongs to; `ApiError` paths are dotted. */
export function fieldOfPath(path: string): string {
    return path.split('.')[0];
}

export interface FormErrorSummary {
    /** Generic or typed message; absent when validation-failed details say it all. */
    message?: string;
    /** Form-level texts, then field texts introduced by their prompt. */
    details: string[];
    hasFieldErrors: boolean;
}

/** fieldPrompts: prompt by template property name; paths whose property has no prompt stay unlabelled. */
export function describeFormError(error: unknown, fieldPrompts: Record<string, string> = {}): FormErrorSummary {
    if (!(error instanceof ApiError)) {
        return {message: describeError(error), details: [], hasFieldErrors: false};
    }
    const withPrompt = (path: string, text: string) => {
        const name = fieldOfPath(path);
        return Object.hasOwn(fieldPrompts, name) ? `${fieldPrompts[name]}: ${text}` : text;
    };
    const hasFieldErrors = Object.keys(error.fieldErrors).length > 0;
    const hidesGenericMessage = error.type === VALIDATION_FAILED && (hasFieldErrors || error.errors.length > 0);
    const description = describeError(error);
    return {
        message: hidesGenericMessage ? undefined
            : error.field === undefined ? description : withPrompt(error.field, description),
        details: [
            ...error.errors,
            ...Object.entries(error.fieldErrors).map(([path, text]) => withPrompt(path, text)),
        ],
        hasFieldErrors,
    };
}

/** One-line form of the summary, for places without room for a list. */
export function describeFormErrorInline(error: unknown, fieldPrompts?: Record<string, string>): string {
    const {message, details} = describeFormError(error, fieldPrompts);
    return [message, ...details].filter(Boolean).join(', ');
}
