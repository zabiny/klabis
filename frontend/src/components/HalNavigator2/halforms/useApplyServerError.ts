import {type FormikErrors, getIn, setIn, useFormikContext} from "formik";
import {type RefObject, useEffect} from "react";
import type {HalFormsTemplate} from "../../../api";
import type {ApiError} from "../../../api/apiError.ts";
import {rootFieldName} from "./rootFieldName.ts";
import {serverFieldErrors} from "./serverFieldErrors.ts";

export interface RejectedValue {
    path: string;
    value: unknown;
    message: string;
}

export const toFormErrors = (rejected: RejectedValue[]): FormikErrors<Record<string, unknown>> =>
    rejected.reduce<FormikErrors<Record<string, unknown>>>((acc, {path, message}) => setIn(acc, path, message), {});

export function useApplyServerError(
    template: HalFormsTemplate,
    rejectedValues: RefObject<RejectedValue[]>,
    serverError?: ApiError | null,
) {
    const {values, setErrors, setFieldTouched} = useFormikContext<Record<string, unknown>>();

    useEffect(() => {
        rejectedValues.current = [];
        if (!serverError) return;
        const fieldErrors = Object.entries(serverFieldErrors(serverError))
            .filter(([path]) => template.properties.some(p => p.name === rootFieldName(path)));
        if (fieldErrors.length === 0) return;
        rejectedValues.current = fieldErrors.map(([path, message]) => ({path, value: getIn(values, path), message}));
        setErrors(toFormErrors(rejectedValues.current));
        fieldErrors.forEach(([path]) => setFieldTouched(path, true, false));
        // Re-apply only when a new server error arrives; template and Formik helpers changing must not wipe client edits
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [serverError]);
}
