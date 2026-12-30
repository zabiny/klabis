/* eslint-disable react-refresh/only-export-components -- the hooks and the scope share the private context */
import {type FormikErrors, getIn, setIn, useFormikContext} from "formik";
import {createContext, type ReactElement, type ReactNode, useCallback, useContext, useEffect, useMemo, useRef, useState} from "react";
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

interface RejectedValues {
    /** For rendering; `current` returns the same list without waiting for a render. */
    rejected: RejectedValue[];
    current(): RejectedValue[];
    replace(rejected: RejectedValue[]): void;
}

// Not exported, so that only this module reaches the rejected values
const rejectedValues: unique symbol = Symbol('rejectedValues');

export interface ServerFieldErrors {
    /** Formik `validate`: server messages whose rejected value is still in the form. */
    validate(values: Record<string, unknown>): FormikErrors<Record<string, unknown>>;

    /** Called on submit capture: only the server can tell whether a rejected value is still wrong. */
    forget(): void;

    readonly [rejectedValues]: RejectedValues;
}

export function useServerFieldErrors(): ServerFieldErrors {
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
    const internal = useMemo(() => ({rejected, current, replace}), [rejected, current, replace]);

    return useMemo(() => ({validate, forget, [rejectedValues]: internal}), [validate, forget, internal]);
}

const RejectedValuesContext = createContext<RejectedValues | null>(null);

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

interface ServerFieldErrorsScopeProps {
    errors: ServerFieldErrors;
    template: HalFormsTemplate;
    serverError?: ApiError | null;
    children: ReactNode;
}

/** Rendered inside <Formik>: applies a newly arrived server error and drops it once the rejected value changes. */
export function ServerFieldErrorsScope({errors, template, serverError, children}: ServerFieldErrorsScopeProps): ReactElement {
    const internal = errors[rejectedValues];
    const {current, replace} = internal;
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

    return <RejectedValuesContext value={internal}>{children}</RejectedValuesContext>;
}

/** Live server message of a path, for fields that word client errors themselves. */
export function useServerFieldError(path: string): string | undefined {
    const rejected = useContext(RejectedValuesContext)?.rejected ?? [];
    const {values} = useFormikContext<Record<string, unknown>>();
    return rejected.find(entry => entry.path === path && isStillRejected(values)(entry))?.message;
}

/** Removes the errors of item `index` of list `name` and keeps those of later items attached to them. */
export function useRemoveItemErrors(): (name: string, index: number) => void {
    const serverValues = useContext(RejectedValuesContext);
    const {errors, setFieldError} = useFormikContext();
    return (name, index) => {
        setFieldError(name, messagesWithoutItem(errors, name, index));
        serverValues?.replace(rejectedWithoutItem(serverValues.current(), name, index));
    };
}
