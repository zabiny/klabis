import type * as Yup from "yup";
import {Form, Formik, getIn, useFormikContext} from "formik";
import React, {type ReactElement, type ReactNode, useContext, useMemo} from "react";
import {type HalFormsProperty, type HalFormsTemplate} from "../../../api";
import {type HalFormFieldFactory, type HalFormsInputProps, type RenderMode, SIMPLE_FIELD_TYPES, type SubElementConfiguration} from "./types.ts";
import {halFormsFieldsFactory} from "./HalFormsFieldFactory.tsx";
import {isMultipleProperty, sanitizeFormValues} from "./utils.ts";
import {createValidationSchema} from "./validationSchema.ts";
import {ReadOnlyField} from "./ReadOnlyDisplay.tsx";
import {ServerFieldErrorsScope, useServerFieldErrors} from "./serverFieldErrors.tsx";
import {Alert, Button, Spinner} from "../../UI";
import {Box} from "../../UI/layout";
import type {ApiError} from "../../../api/apiError.ts";
import {UI_MESSAGES} from "../../../constants/messages.ts";
import {labels} from '../../../localization';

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

/** Custom fields may write other keys into the form state; the request carries only what the template offers. */
function pickTemplateValues(template: HalFormsTemplate, values: FormData): FormData {
    const offered = new Set(template.properties.map((prop) => prop.name));
    return Object.fromEntries(Object.entries(values).filter(([key]) => offered.has(key)));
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


const FULL_WIDTH_TYPES = new Set(['textarea', 'radioGroup', 'checkboxGroup']);

/** Lists and long texts take both columns of the form grid; a custom renderer asks for it with `data-full-width`. */
const columnSpanClass = (prop: HalFormsProperty): string =>
    isMultipleProperty(prop) || FULL_WIDTH_TYPES.has(prop.type)
        ? '[@container(min-width:36rem)]:col-span-2'
        : 'has-[[data-full-width]]:[@container(min-width:36rem)]:col-span-2';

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
        return <ReadOnlyField prop={prop} renderMode={renderMode} />;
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

    return (<Box className={errorText ? 'border-2 border-danger rounded-md p-4' : ''}>
            <Alert severity="warning">{labels.ui.unknownPropertyType(prop.prompt || prop.name, prop.type)}</Alert>
            {errorText && <Alert severity="error" className="mt-2">{errorText}</Alert>}
        </Box>
    );
}

export interface FormRenderHelpers {
    renderField: (fieldName: string) => ReactElement;
    renderInput: (fieldName: string) => ReactElement;
    renderLabel: (fieldName: string) => string | undefined;
    hasField: (fieldName: string) => boolean;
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
    hasField: () => false,
});

// --- Inner form content rendered inside Formik context ---
interface HalFormsFormContentProps {
    template: HalFormsTemplate,
    onCancel?: () => void,
    submitButtonLabel: string,
    submitIcon?: ReactNode,
    fieldsFactory: HalFormFieldFactory,
    externalIsSubmitting: boolean,
    renderForm?: RenderFormCallback,
    onSubmitCapture: () => void,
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
    onSubmitCapture,
    children,
}) => {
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

    const findProperty = (fieldName: string) => template.properties.find(p => p.name === fieldName);

    // Called as functions, never used as components: a new component type per render would remount the field and lose focus.
    const renderByName = (fieldName: string, renderMode: RenderMode): ReactElement => {
        const pseudo = renderPseudoField(fieldName);
        if (pseudo) return pseudo;
        const prop = findProperty(fieldName);
        if (!prop) {
            return <Alert severity="error">{labels.errors.unexpectedError}</Alert>;
        }
        return renderFieldInternal(prop, errors, touched, submitted, fieldsFactory, renderMode) as ReactElement;
    };

    const helpers: FormRenderHelpers = {
        renderField: (fieldName) => renderByName(fieldName, 'field'),
        renderInput: (fieldName) => renderByName(fieldName, 'input'),
        renderLabel: (fieldName) => {
            const prop = findProperty(fieldName);
            return prop?.prompt || prop?.name;
        },
        hasField: (fieldName) => findProperty(fieldName) !== undefined,
    };

    let formContent: ReactElement;
    if (children) {
        formContent = <HalFormsFormContext value={helpers}>
            {children}
        </HalFormsFormContext>;
    } else if (renderForm) {
        formContent = renderForm(helpers);
    } else {
        formContent = <>
            {(template.title ? <h2 className="mb-6">{template.title}</h2> : <></>)}

            {/* Two columns by the width of the form itself: a narrow dialog on a wide screen keeps one. */}
            <div className="[container-type:inline-size]">
                <div className="grid grid-cols-1 gap-x-5 gap-y-4 [@container(min-width:36rem)]:grid-cols-2">
                    {template.properties.map((prop) => (
                        <div key={prop.name}
                             className={`min-w-0 empty:hidden transition-all duration-200 ${columnSpanClass(prop)} ${isFormProcessing ? 'opacity-60 pointer-events-none' : ''}`}>
                            {renderFieldInternal(prop, errors, touched, submitted, fieldsFactory)}
                        </div>
                    ))}
                </div>
            </div>

            <div className="flex gap-3 mt-6">
                {helpers.renderField('submit')}
                {onCancel && helpers.renderField('cancel')}
            </div>
        </>;
    }

    return (
        <Form className="space-y-4" noValidate onSubmitCapture={onSubmitCapture}>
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

    const serverErrors = useServerFieldErrors();

    return (
        <Formik
            initialValues={initialValues}
            validationSchema={validationSchema}
            // Formik replaces all errors on every validation; server errors stay until their value changes
            validate={serverErrors.validate}
            validateOnChange={false}
            validateOnBlur={true}
            onSubmit={async (values, {setSubmitting}) => {
                try {
                    if (onSubmit) {
                        await onSubmit(sanitizeFormValues(pickTemplateValues(template, values)));
                    }
                } finally {
                    setSubmitting(false)
                }
            }}>
            <ServerFieldErrorsScope errors={serverErrors} template={template} serverError={serverError}>
                <HalFormsFormContent
                    template={template}
                    onCancel={onCancel}
                    submitButtonLabel={submitButtonLabel}
                    submitIcon={submitIcon}
                    fieldsFactory={fieldsFactory}
                    externalIsSubmitting={externalIsSubmitting}
                    renderForm={renderForm}
                    onSubmitCapture={serverErrors.forget}
                >
                    {children}
                </HalFormsFormContent>
            </ServerFieldErrorsScope>
        </Formik>
    );
};

export const HalFormsFormField: React.FC<{ fieldName: string }> = ({fieldName}) => {
    const {renderField} = useContext(HalFormsFormContext);
    return renderField(fieldName);
}

type HalFormsFormContextType = FormRenderHelpers;

export type {HalFormsFormProps};
export {HalFormsForm, HalFormsFormContext};