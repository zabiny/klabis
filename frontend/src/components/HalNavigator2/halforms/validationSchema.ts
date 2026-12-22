import * as Yup from "yup";
import type {HalFormsTemplate} from "../../../api";
import {isMultipleProperty} from "./utils.ts";
import {labels} from "../../../localization";
import {VALIDATION_MESSAGES} from "../../../constants/messages.ts";

// Type helper for Yup schemas
type YupSchemaMap = Record<string, Yup.AnySchema>;

// TODO: do we want "frontend validation"? There may be validations which can't be done on frontend...
export function createValidationSchema(template: HalFormsTemplate): Yup.ObjectSchema<Record<string, unknown>> {
    const shape: YupSchemaMap = {};
    template.properties.forEach((prop) => {
        if (prop.readOnly === true) {
            return;
        }
        let validator: Yup.AnySchema;

        if (prop.type === "number") {
            let numberValidator = Yup.number()
                .transform((value, original) => (original === '' ? null : value))
                .typeError(VALIDATION_MESSAGES.MUST_BE_NUMBER);
            if (prop.min !== undefined) {
                numberValidator = numberValidator.min(prop.min, labels.validation.minValue(prop.min));
            }
            if (prop.max !== undefined) {
                numberValidator = numberValidator.max(prop.max, labels.validation.maxValue(prop.max));
            }
            validator = numberValidator;
        } else if (prop.type === "email") {
            validator = Yup.string().email(VALIDATION_MESSAGES.INVALID_EMAIL);
        } else if (prop.type === "text") {
            validator = Yup.string();
        } else {
            validator = Yup.mixed();
        }

        if (isMultipleProperty(prop)) {
            validator = Yup.array();
        }

        if (prop.required) {
            validator = validator.required(VALIDATION_MESSAGES.REQUIRED_FIELD);
        } else {
            validator = validator.nullable();
        }

        if (prop.regex) {
            // Properly narrow type before calling .matches()
            if (validator.type === "string") {
                validator = (validator as Yup.StringSchema).matches(
                    new RegExp(prop.regex),
                    VALIDATION_MESSAGES.INVALID_FORMAT
                );
            } else if (validator.type === "mixed") {
                // For non-string types, convert to string first
                validator = Yup.string().matches(
                    new RegExp(prop.regex),
                    VALIDATION_MESSAGES.INVALID_FORMAT
                );
            }
        }

        shape[prop.name] = validator;
    });
    return Yup.object().shape(shape) as Yup.ObjectSchema<Record<string, unknown>>;
}
