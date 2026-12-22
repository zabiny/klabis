import type {ApiError} from "../../../api/apiError.ts";
import {describeError} from "../../../localization";

/** Messages of a rejected request by field path, including the one of an error that names a single field. */
export const serverFieldErrors = (error: ApiError): Record<string, string> =>
    error.field && !error.fieldErrors[error.field]
        ? {...error.fieldErrors, [error.field]: describeError(error)}
        : error.fieldErrors;
