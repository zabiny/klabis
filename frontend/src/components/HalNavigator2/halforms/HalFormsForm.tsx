import * as Yup from "yup";
import {Form, Formik, type FormikErrors, getIn, setIn, useFormikContext} from "formik";
import React, {type ReactElement, type ReactNode, type RefObject, useContext, useEffect, useMemo, useRef} from "react";
import {type HalFormsProperty, type HalFormsTemplate} from "../../../api";
import {type HalFormFieldFactory, type HalFormsInputProps, type RenderMode, SIMPLE_FIELD_TYPES, type SubElementConfiguration} from "./types.ts";
import {fieldLabel} from "./fields/fieldLabel.ts";
import {halFormsFieldsFactory} from "./HalFormsFieldFactory.tsx";
import {isMultipleProperty, sanitizeFormValues} from "./utils.ts";
import {Alert, Button, Spinner} from "../../UI";
import {Box} from "../../UI/layout";
import {FieldWrapper} from "../../UI/forms";
import {describeError, labels} from "../../../localization";
import type {ApiError} from "../../../api/apiError.ts";
import {UI_MESSAGES, VALIDATION_MESSAGES} from "../../../constants/messages.ts";

type FormData = Record<string, unknown>;

// --- Helpers ---

function getInitialValues(
    template: HalFormsTemplate,
    data: FormData
): Record<string, unknown> {
    const initialValues: Record<string, unknown> = {};
    template.properties.forEach((prop) => {
        if (isMultipleProperty(prop)) {
            initialValues[prop.name] = Array.isArray(data[prop.name]) ? data[prop.name] : [];
        } else {
            initialValues[prop.name] = data[prop.name] !== undefined ? data[prop.name] : prop.value || "";
        }

    });
    return initialValues;
}

// Type helper for Yup schemas
type YupSchemaMap = Record<string, Yup.AnySchema>;

// TODO: do we want "frontend validation"? There may be validations which can't be done on frontend...
function createValidationSchema(template: HalFormsTemplate): Yup.ObjectSchema<Record<string, unknown>> {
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

function subElementInputProps(attrName: string, parentProps: HalFormsInputProps, conf?: SubElementConfiguration): HalFormsInputProps {
    function subElementProp(parentProp: HalFormsProperty, attr: string, label: string = attr): HalFormsProperty {
        return {
            ...parentProp,
            name: parentProp.name + "." + attr,
            prompt: label,
            regex: undefined,
            type: conf?.type || 'text',
            options: undefined,
            multiple: false,
            value: parentProp.value
        };
    }

    return {
        prop: subElementProp(parentProps.prop, attrName, conf?.prompt),
        errorText: undefined,
        renderMode: parentProps.renderMode,
        subElementProps: parentProps.subElementProps,
    };
}


// --- Read-only field display ---

function formatReadOnlyValue(rawValue: unknown): string {
    if (rawValue == null || rawValue === '') {
        return '\u2014';
    } else if (Array.isArray(rawValue)) {
        return rawValue.join(', ');
    } else if (typeof rawValue === 'object') {
        return JSON.stringify(rawValue);
    } else {
        return String(rawValue);
    }
}

// Shared wrapper/dash/renderMode shell for read-only field display \u2014 value
// resolution differs per field type (e.g. HalFormsMemberId resolves an id to a
// name instead of stringifying the raw form value), so only the shell is shared.
export const ReadOnlyDisplay: React.FC<{ label?: string, value: ReactNode, renderMode?: RenderMode }> = ({
    label,
    value,
    renderMode = 'field',
}) => {
    if (renderMode === 'field') {
        return (
            <FieldWrapper label={label}>
                <span className="py-2.5 text-text-primary">{value}</span>
            </FieldWrapper>
        );
    }
    return <span className="text-text-primary">{value}</span>;
};

const ReadOnlyField: React.FC<{ prop: HalFormsProperty }> = ({prop}) => {
    const {values} = useFormikContext<Record<string, unknown>>();
    const rawValue = getIn(values, prop.name);
    return <ReadOnlyDisplay label={fieldLabel(prop)} value={formatReadOnlyValue(rawValue)} renderMode="field" />;
};

const ReadOnlyValue: React.FC<{ prop: HalFormsProperty }> = ({prop}) => {
    const {values} = useFormikContext<Record<string, unknown>>();
    const rawValue = getIn(values, prop.name);
    return <ReadOnlyDisplay value={formatReadOnlyValue(rawValue)} renderMode="input" />;
};

// --- Render funkce pro pole ---
function renderFieldInternal(
    prop: HalFormsProperty,
    errors: Record<string, unknown>,
    touched: Record<string, unknown>,
    submitted: boolean,
    fieldFactory?: HalFormFieldFactory,
    renderMode: RenderMode = 'field'
): ReactNode {
    // Formik leaves empty values untouched on submit, so a submit attempt must reveal their errors explicitly.
    const error = (submitted || touched[prop.name]) && errors[prop.name];
    const errorText: string = typeof error === 'string' ? error : '';

    if (prop.readOnly === true && SIMPLE_FIELD_TYPES.has(prop.type)) {
        if (renderMode === 'input') {
            return <ReadOnlyValue prop={prop} />;
        }
        return <ReadOnlyField prop={prop} />;
    }

    const fieldProps: HalFormsInputProps = {
        prop: prop,
        errorText: errorText || undefined,
        renderMode,
        subElementProps: (attrName, conf) => {
            const subProps = subElementInputProps(attrName, fieldProps, conf);
            const subError = (submitted || getIn(touched, subProps.prop.name)) && getIn(errors, subProps.prop.name);
            return {...subProps, errorText: typeof subError === 'string' && subError ? subError : undefined};
        },
    };

    const result = fieldFactory && fieldFactory(prop.type, fieldProps);

    if (result) {
        return result;
    }

    return (<Box className={errorText ? 'border-2 border-red-500 rounded p-4' : ''}>
            <Alert severity="warning">{prop.prompt || prop.name}: neznamy typ HAL+FORMS property: '{prop.type}'</Alert>
            {errorText && <Alert severity="error" className="mt-2">{errorText}</Alert>}
        </Box>
    );
}

export interface FormRenderHelpers {
    renderField: (fieldName: string) => ReactElement;
    renderInput: (fieldName: string) => ReactElement;
    renderLabel: (fieldName: string) => string | undefined;
}

export type RenderFormCallback = (helpers: FormRenderHelpers) => ReactElement;

interface HalFormsFormProps {
    data: Record<string, unknown>,
    template: HalFormsTemplate,
    onSubmit?: (values: Record<string, unknown>) => Promise<void>,
    onCancel?: () => void,
    submitButtonLabel?: string,
    submitIcon?: ReactNode,
    fieldsFactory?: HalFormFieldFactory,
    isSubmitting?: boolean,
    renderForm?: RenderFormCallback,
    serverError?: ApiError | null,
    refineValidationSchema?: (schema: Yup.ObjectSchema<Record<string, unknown>>) => Yup.ObjectSchema<Record<string, unknown>>
}

// TODO: upravit HAL+FORMS: zobrazit "item" vzdy jako read only. Pokud je defalt template pro aktivni metodu, tak zobrazit tlacitko EDIT ktere prepne do editacniho rezimu. Pokud je default template pro GET metodu, tak jen pouzit policka s readonly pro lepsi zobrazeni. Na backendu pridat "default" affordanci pokud pro selflink zadna neexistuje (pouze pro ITEM).

const HalFormsFormContext = React.createContext<HalFormsFormContextType>({
    renderField: (name: string) => <>{name}</> as ReactElement,
    renderInput: (name: string) => <>{name}</> as ReactElement,
    renderLabel: () => undefined,
});

interface RejectedValue {
    path: string;
    value: unknown;
    message: string;
}

const toFormErrors = (rejected: RejectedValue[]): FormikErrors<FormData> =>
    rejected.reduce<FormikErrors<FormData>>((acc, {path, message}) => setIn(acc, path, message), {});

function useApplyServerError(
    template: HalFormsTemplate,
    rejectedValues: RefObject<RejectedValue[]>,
    formRef: RefObject<HTMLFormElement | null>,
    serverError?: ApiError | null,
) {
    const {values, errors, setErrors, setFieldTouched} = useFormikContext<Record<string, unknown>>();
    const revealPending = useRef(false);

    // Declared before the effect that applies the errors, so it runs only once they are rendered
    useEffect(() => {
        if (!revealPending.current) return;
        revealPending.current = false;
        formRef.current?.querySelector('[data-field-error]')?.scrollIntoView({block: 'center'});
    }, [errors, formRef]);

    useEffect(() => {
        rejectedValues.current = [];
        if (!serverError) return;
        const isTemplateField = (key: string) => template.properties.some(p => p.name === key.split('.')[0]);
        const fieldErrors: Record<string, string> = {};
        Object.entries(serverError.fieldErrors).forEach(([key, text]) => {
            if (isTemplateField(key)) fieldErrors[key] = text;
        });
        if (serverError.field && isTemplateField(serverError.field) && !fieldErrors[serverError.field]) {
            fieldErrors[serverError.field] = describeError(serverError);
        }
        const keys = Object.keys(fieldErrors);
        if (keys.length === 0) return;
        rejectedValues.current = keys.map(path => ({path, value: getIn(values, path), message: fieldErrors[path]}));
        revealPending.current = true;
        setErrors(toFormErrors(rejectedValues.current));
        keys.forEach(key => setFieldTouched(key, true, false));
        // Re-apply only when a new server error arrives; template and Formik helpers changing must not wipe client edits
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [serverError]);
}

// --- Inner form content rendered inside Formik context ---
interface HalFormsFormContentProps {
    template: HalFormsTemplate,
    onCancel?: () => void,
    submitButtonLabel: string,
    submitIcon?: ReactNode,
    fieldsFactory: HalFormFieldFactory,
    externalIsSubmitting: boolean,
    renderForm?: RenderFormCallback,
    serverError?: ApiError | null,
    rejectedValues: RefObject<RejectedValue[]>,
    children?: ReactNode,
}

const HalFormsFormContent: React.FC<HalFormsFormContentProps> = ({
    template,
    onCancel,
    submitButtonLabel,
    submitIcon,
    fieldsFactory,
    externalIsSubmitting,
    renderForm,
    serverError,
    rejectedValues,
    children,
}) => {
    const formRef = useRef<HTMLFormElement>(null);
    useApplyServerError(template, rejectedValues, formRef, serverError);
    const {isSubmitting: formikIsSubmitting, errors, touched, submitCount} = useFormikContext<Record<string, unknown>>();
    const isFormProcessing = formikIsSubmitting || externalIsSubmitting;
    const submitted = submitCount > 0;

    const renderPseudoField = (fieldName: string): ReactElement | null => {
        if (fieldName === "submit") {
            return <Button
                type="submit"
                disabled={isFormProcessing}
                variant="primary"
                size="md"
                loading={isFormProcessing}
                startIcon={isFormProcessing ? <Spinner size="sm"/> : submitIcon}
            >
                {isFormProcessing ? UI_MESSAGES.SUBMITTING : submitButtonLabel}
            </Button>;
        }
        if (fieldName === "cancel") {
            return <Button
                type="button"
                disabled={isFormProcessing || !onCancel}
                variant="secondary"
                size="md"
                onClick={() => onCancel && onCancel()}
            >
                {UI_MESSAGES.CANCEL}
            </Button>;
        }
        return null;
    };

    const createFormHelpers = (): FormRenderHelpers => {
        const renderFieldCallback = (fieldName: string): ReactElement => {
            const pseudo = renderPseudoField(fieldName);
            if (pseudo) return pseudo;
            const prop = template.properties.find(p => p.name === fieldName);
            if (!prop) {
                return <Alert severity="error">Field '{fieldName}' not found in template</Alert>;
            }
            return renderFieldInternal(prop, errors, touched, submitted, fieldsFactory) as ReactElement;
        };

        const renderInputCallback = (fieldName: string): ReactElement => {
            const pseudo = renderPseudoField(fieldName);
            if (pseudo) return pseudo;
            const prop = template.properties.find(p => p.name === fieldName);
            if (!prop) {
                return <Alert severity="error">Field '{fieldName}' not found in template</Alert>;
            }
            return renderFieldInternal(prop, errors, touched, submitted, fieldsFactory, 'input') as ReactElement;
        };

        const renderLabelCallback = (fieldName: string): string | undefined => {
            const prop = template.properties.find(p => p.name === fieldName);
            return prop?.prompt || prop?.name;
        };

        return {
            renderField: renderFieldCallback,
            renderInput: renderInputCallback,
            renderLabel: renderLabelCallback,
        };
    };

    const contextValue: HalFormsFormContextType = useMemo(
        () => createFormHelpers(),
        // eslint-disable-next-line react-hooks/exhaustive-deps
        [template, errors, touched, submitted, fieldsFactory, formikIsSubmitting, externalIsSubmitting]
    );

    let formContent: ReactElement;
    if (children) {
        formContent = <HalFormsFormContext value={contextValue}>
            {children}
        </HalFormsFormContext>;
    } else if (renderForm) {
        formContent = renderForm(createFormHelpers());
    } else {
        const helpers = createFormHelpers();
        formContent = <>
            {(template.title ? <h2 className="mb-6">{template.title}</h2> : <></>)}

            {template.properties.map((prop) => (
                <div key={prop.name}
                     className={`transition-all duration-200 ${isFormProcessing ? 'opacity-60 pointer-events-none' : ''}`}>
                    {renderFieldInternal(prop, errors, touched, submitted, fieldsFactory)}
                </div>
            ))}

            <div className="flex gap-3 mt-6">
                {helpers.renderField('submit')}
                {onCancel && helpers.renderField('cancel')}
            </div>
        </>;
    }

    return (
        <Form
            ref={formRef}
            className="space-y-4"
            noValidate
            // Only the server can tell whether a rejected value is still wrong, so its errors must not block a new submit
            onSubmitCapture={() => {
                rejectedValues.current = [];
            }}
        >
            {formContent}
        </Form>
    );
};

// --- Hlavní komponenta ---
const HalFormsForm: React.FC<React.PropsWithChildren<HalFormsFormProps>> = ({
                                                                                data,
                                                                                template,
                                                                                onSubmit,
                                                                                onCancel,
                                                                                fieldsFactory = halFormsFieldsFactory,
                                                                                submitButtonLabel = UI_MESSAGES.SUBMIT,
                                                                                submitIcon,
                                                                                isSubmitting: externalIsSubmitting = false,
                                                                                renderForm,
                                                                                children,
                                                                                serverError,
                                                                                refineValidationSchema
                                                                            }) => {

    const initialValues = useMemo(
        () => getInitialValues(template, data),
        [template, data]
    );
    const validationSchema = useMemo(
        () => {
            const schema = createValidationSchema(template);
            return refineValidationSchema ? refineValidationSchema(schema) : schema;
        },
        [template, refineValidationSchema]
    );

    const rejectedValues = useRef<RejectedValue[]>([]);

    return (
        <Formik
            initialValues={initialValues}
            validationSchema={validationSchema}
            // Formik replaces all errors on every validation; server errors stay until their value changes
            validate={(values) => toFormErrors(
                rejectedValues.current.filter(({path, value}) => Object.is(getIn(values, path), value))
            )}
            validateOnChange={false}
            validateOnBlur={true}
            onSubmit={async (values, {setSubmitting}) => {
                try {
                    if (onSubmit) {
                        await onSubmit(sanitizeFormValues(values));
                    }
                } finally {
                    setSubmitting(false)
                }
            }}>
            <HalFormsFormContent
                template={template}
                onCancel={onCancel}
                submitButtonLabel={submitButtonLabel}
                submitIcon={submitIcon}
                fieldsFactory={fieldsFactory}
                externalIsSubmitting={externalIsSubmitting}
                renderForm={renderForm}
                serverError={serverError}
                rejectedValues={rejectedValues}
            >
                {children}
            </HalFormsFormContent>
        </Formik>
    );
};

export const HalFormsFormField: React.FC<{ fieldName: string }> = ({fieldName}) => {
    const {renderField} = useContext(HalFormsFormContext);
    return renderField(fieldName);
}

export const HalFormsFormInput: React.FC<{ fieldName: string }> = ({fieldName}) => {
    const {renderInput} = useContext(HalFormsFormContext);
    return renderInput(fieldName);
}

type HalFormsFormContextType = FormRenderHelpers;

export type {HalFormsFormProps};
export {HalFormsForm, HalFormsFormContext};