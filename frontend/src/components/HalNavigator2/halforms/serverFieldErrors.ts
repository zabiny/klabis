import {type FormikErrors, getIn, setIn, useFormikContext} from "formik";
import {createContext, createElement, type ReactElement, type ReactNode, useCallback, useContext, useEffect, useRef, useState} from "react";
import type {HalFormsTemplate} from "../../../api";
import type {ApiError} from "../../../api/apiError.ts";
import {fieldMessages, fieldOfPath} from "../../../localization";

interface RejectedValue {
    path: string;
    value: unknown;
    message: string;
}

const toFormErrors = (rejected: RejectedValue[]): FormikErrors<Record<string, unknown>> =>
    rejected.reduce<FormikErrors<Record<string, unknown>>>((acc, {path, message}) => setIn(acc, path, message), {});

const isStillRejected = (values: Record<string, unknown>) => ({path, value}: RejectedValue): boolean =>
    Object.is(getIn(values, path), value);

export interface ServerFieldErrors {
    /** Formik `validate`: server messages whose rejected value is still in the form. */
    validate(values: Record<string, unknown>): FormikErrors<Record<string, unknown>>;

    /** Called on submit capture: only the server can tell whether a rejected value is still wrong. */
    forget(): void;

    template: HalFormsTemplate;
    serverError?: ApiError | null;
    /** For rendering; `current` returns the same list without waiting for a render. */
    rejected: RejectedValue[];
    current(): RejectedValue[];
    replace(rejected: RejectedValue[]): void;
}

export function useServerFieldErrors(template: HalFormsTemplate, serverError?: ApiError | null): ServerFieldErrors {
    // Formik validates synchronously on submit, before a state update would be rendered
    const latest = useRef<RejectedValue[]>([]);
    const [rejected, setRejected] = useState<RejectedValue[]>([]);

    const current = useCallback(() => latest.current, []);
    const replace = useCallback((next: RejectedValue[]) => {
        if (next.length === 0 && latest.current.length === 0) return;
        latest.current = next;
        setRejected(next);
    }, []);
    const validate = useCallback(
        (values: Record<string, unknown>) => toFormErrors(latest.current.filter(isStillRejected(values))),
        [],
    );
    const forget = useCallback(() => replace([]), [replace]);

    return {validate, forget, template, serverError, rejected, current, replace};
}

const ServerFieldErrorsContext = createContext<ServerFieldErrors | null>(null);

/** Item errors are stored by index, so they have to move together with the items after a removed one. */
const messagesWithoutItem = (errors: unknown, name: string, index: number): string | undefined => {
    const items: unknown = getIn(errors, name);
    if (!Array.isArray(items)) return undefined;
    const rest = items.slice();
    rest.splice(index, 1);
    // Formik's setFieldError is typed for a message only, but stores whatever it gets at the path.
    return rest as unknown as string;
};

const rejectedWithoutItem = (rejected: RejectedValue[], name: string, index: number): RejectedValue[] =>
    rejected.flatMap(entry => {
        if (!entry.path.startsWith(`${name}.`)) return [entry];
        const [position, ...rest] = entry.path.slice(name.length + 1).split('.');
        if (Number(position) === index) return [];
        if (Number(position) < index) return [entry];
        return [{...entry, path: [name, Number(position) - 1, ...rest].join('.')}];
    });

/** Rendered inside <Formik>: applies a newly arrived server error and drops it once the rejected value changes. */
export function ServerFieldErrorsScope({errors, children}: {errors: ServerFieldErrors; children: ReactNode}): ReactElement {
    const {template, serverError, current, replace} = errors;
    const {values, setErrors, setFieldTouched, validateForm} = useFormikContext<Record<string, unknown>>();

    useEffect(() => {
        const messages = serverError ? Object.entries(fieldMessages(serverError)) : [];
        const applied = messages
            .filter(([path]) => template.properties.some(p => p.name === fieldOfPath(path)))
            .map(([path, message]) => ({path, value: getIn(values, path), message}));
        replace(applied);
        if (applied.length === 0) return;
        setErrors(toFormErrors(applied));
        applied.forEach(({path}) => setFieldTouched(path, true, false));
        // Re-apply only when a new server error arrives; template and Formik helpers changing must not wipe client edits
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [serverError]);

    useEffect(() => {
        const kept = current().filter(isStillRejected(values));
        if (kept.length === current().length) return;
        replace(kept);
        void validateForm();
    }, [values, current, replace, validateForm]);

    return createElement(ServerFieldErrorsContext, {value: errors}, children);
}

/** Live server message of a path, for fields that word client errors themselves. */
export function useServerFieldError(path: string): string | undefined {
    const rejected = useContext(ServerFieldErrorsContext)?.rejected ?? [];
    const {values} = useFormikContext<Record<string, unknown>>();
    return rejected.filter(isStillRejected(values)).find(entry => entry.path === path)?.message;
}

/** Removes the errors of item `index` of list `name` and keeps those of later items attached to them. */
export function useRemoveItemErrors(): (name: string, index: number) => void {
    const serverErrors = useContext(ServerFieldErrorsContext);
    const {errors, setFieldError} = useFormikContext();
    return (name, index) => {
        setFieldError(name, messagesWithoutItem(errors, name, index));
        serverErrors?.replace(rejectedWithoutItem(serverErrors.current(), name, index));
    };
}
