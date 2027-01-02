import {type ComponentProps, type ReactElement, type ReactNode, useContext, useEffect, useMemo, useRef, useState} from 'react';
import type * as Yup from 'yup';
import type {HalFormsTemplate} from '../../api';
import {ErrorDisplay, Spinner} from '../UI';
import {type HalFormFieldFactory, HalFormsForm, type RenderFormCallback} from './halforms';
import {selfHref} from '../../api/hateoas.ts';
import {ifMatchFor} from '../../api/etag.ts';
import {UI_MESSAGES} from '../../constants/messages.ts';
import {klabisFieldsFactory} from '../KlabisFieldsFactory.tsx';
import {useHalFormData} from '../../hooks/useHalFormData.ts';
import {useCurrentRouteData} from '../../hooks/useCurrentRouteData.ts';
import {useReloadOnFormClose} from '../../hooks/useReloadOnFormClose.ts';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch.ts';
import {containerStyles} from '../../theme/designTokens';
import {useToast} from '../../contexts/toastContext';
import {useNavigate} from 'react-router-dom';
import {toRoutePath} from '../../api/apiPath';
import {fieldPromptsOf, getConfirmLabel, savedMessage, withTemplateFieldPrompts} from '../../localization';
import {HalRouteContext} from '../../contexts/halRouteContext';

export interface SubmittedRequest {
    url: string;
    data: Record<string, unknown>;
}

/**
 * Props for HalFormDisplay component
 */
export interface HalFormDisplayProps {
    /** HAL Forms template to display */
    template: HalFormsTemplate;
    /** Name of the template */
    templateName: string;
    /** Current resource data */
    resourceData: object;
    /** Callback when form should be closed */
    onClose: () => void;
    /** Called when the user cancels, instead of onClose. Defaults to onClose. */
    onCancel?: () => void;
    /** Optional callback when submission succeeds — receives response data */
    onSubmitSuccess?: (responseData?: unknown) => void;
    /** Optional callback when submission fails — receives the error and the submitted request, return true to suppress default error display */
    onSubmitError?: (error: unknown, request: SubmittedRequest) => boolean | void;
    /** Optional custom form layout - children or render callback */
    customLayout?: ReactNode | RenderFormCallback;
    /** Optional transform applied to payload before API submission */
    postprocessPayload?: (payload: Record<string, unknown>, template: HalFormsTemplate) => Record<string, unknown>;
    /** Optional custom toast message shown on successful submission */
    successMessage?: string;
    /** Optional custom field factory (defaults to klabisFieldsFactory) */
    fieldsFactory?: HalFormFieldFactory;
    /** Optional label for the submit button (defaults to the confirm verb of the template, otherwise "Odeslat") */
    submitButtonLabel?: string;
    /** Optional icon for the submit button */
    submitIcon?: ReactNode;
    /**
     * Resolved submission URL of the action (see `halResource(...).template(...)`). When supplied it is
     * authoritative — the template target / resource self link / route chain is not rebuilt.
     */
    href?: string;
    /**
     * URL of the resource being acted on; wins over the self link of resourceData and the current route.
     * Used as submission URL fallback when template.target is absent (e.g. embedded item affordances).
     * Absolute URLs are stripped to path so requests go through the Vite dev proxy.
     */
    resourceUrl?: string;
    /**
     * When false, suppresses auto-navigation after POST+Location response.
     * Useful for pages that have no detail route (e.g. CategoryPresetsPage).
     * Defaults to true for backward compatibility.
     */
    navigateOnSuccess?: boolean;
    /**
     * Shows the success toast and calls onSubmitSuccess even when the form is closed before the response arrives.
     * onClose and navigation are not triggered then.
     */
    reportSuccessAfterClose?: boolean;
    /** The form is part of the page and never closes, so a refused save reloads the data at once. */
    isAlwaysShown?: boolean;
    /** Adds rules the HAL-FORMS template cannot express (e.g. cross-field requirements). Must be referentially stable. */
    refineValidationSchema?: (schema: Yup.ObjectSchema<Record<string, unknown>>) => Yup.ObjectSchema<Record<string, unknown>>;
}


type FormRememberingItsDataProps = Omit<ComponentProps<typeof HalFormsForm>, 'onSubmit'> & {
    onSubmit: (values: Record<string, unknown>, openedData: Record<string, unknown>) => Promise<void>;
};

// The values are initialised once, on mount, while `data` may be refreshed later; a save must be
// checked against the data the values come from.
const FormRememberingItsData = ({data, onSubmit, ...props}: FormRememberingItsDataProps): ReactElement => {
    const [openedData] = useState(data);
    return <HalFormsForm {...props} data={data} onSubmit={(values) => onSubmit(values, openedData)}/>;
};

/**
 * Displays a HAL Forms form with error handling and submission controls.
 * Pure form component — no modal wrapper. Wrap in Modal for modal presentation.
 */
export const HalFormDisplay = ({
                                   template: rawTemplate,
                                   templateName,
                                   resourceData,
                                   onClose,
                                   onCancel = onClose,
                                   onSubmitSuccess,
                                   onSubmitError,
                                   customLayout,
                                   postprocessPayload,
                                   successMessage,
                                   fieldsFactory,
                                   submitButtonLabel,
                                   submitIcon,
                                   href,
                                   resourceUrl,
                                   navigateOnSuccess = true,
                                   refineValidationSchema,
                                   reportSuccessAfterClose = false,
                                   isAlwaysShown = false,
                               }: HalFormDisplayProps): ReactElement => {
    const template = useMemo(() => withTemplateFieldPrompts(rawTemplate, templateName), [rawTemplate, templateName]);

    const effectiveFieldsFactory = fieldsFactory ?? klabisFieldsFactory;
    const {addToast} = useToast();
    const navigate = useNavigate();

    const reportSuccess = (responseData: unknown) => {
        addToast(successMessage ?? savedMessage(template), 'success');
        onSubmitSuccess?.(responseData);
    };

    const reloadOnClose = useReloadOnFormClose();
    const {mutate: submitForm, isPending: isSubmitting, error: rawError} = useAuthorizedMutation({
        method: template.method || 'POST',
        onResponse: reportSuccessAfterClose ? ({data}) => reportSuccess(data) : undefined,
        onOutdatedData: isAlwaysShown ? undefined : reloadOnClose,
    });

    // The buttons can be at the very bottom of the screen, with the error under them out of sight
    const submitErrorRef = useRef<HTMLDivElement>(null);
    useEffect(() => {
        if (rawError) submitErrorRef.current?.scrollIntoView({block: 'nearest'});
    }, [rawError]);

    const fieldPrompts = useMemo(
        () => fieldPromptsOf(template, templateName),
        [template, templateName]
    );

    // The form reads fields by the template's property names, so it needs the resource keyed by string.
    const values = resourceData as Record<string, unknown>;

    const route = useContext(HalRouteContext);
    const routePathname = route?.pathname;
    // The source is where the form's data lives; it is never the submit target. Keeping them apart
    // lets the OPTIONS/GET prefill probe detect a template target that differs from the resource.
    const sourceUrl = resourceUrl || selfHref(resourceData) || routePathname || '';
    const submitUrl = href ?? template.target ?? sourceUrl;

    const {formData, isLoadingTargetData, targetFetchError, refetchTargetData} = useHalFormData(
        template,
        values,
        sourceUrl
    );

    // Only an edit sending the ETag of the page's data would be refused for a change made before it started
    const isAwaitingFreshData = useCurrentRouteData(route !== null && formData !== null
        && ifMatchFor(formData, route.pathname) !== undefined && ifMatchFor(formData, submitUrl) !== undefined
        ? route
        : null);
    const isLoadingData = isLoadingTargetData || isAwaitingFreshData;
    const isFormShown = !isLoadingData && !targetFetchError && formData !== null;

    const handleSubmit = async (data: Record<string, unknown>, openedData: Record<string, unknown>) => {
        const processed = postprocessPayload ? postprocessPayload(data, template) : data;
        submitForm({url: submitUrl, data: processed, ifMatch: ifMatchFor(openedData, submitUrl)}, {
            onSuccess: async ({data: responseData, location}) => {
                if (!reportSuccessAfterClose) reportSuccess(responseData);
                const willNavigate = navigateOnSuccess && template.method?.toUpperCase() === 'POST' && location != null;
                if (willNavigate) {
                    navigate(toRoutePath(location));
                } else {
                    onClose();
                }
            },
            onError: (error: unknown) => {
                const suppressed = onSubmitError?.(error, {url: submitUrl, data: processed});
                if (suppressed) onClose();
            },
        });
    };

    return (
        <div data-testid="hal-forms-display">
            {isLoadingData && (
                <div className={containerStyles.loadingContainer}>
                    <Spinner size="sm"/>
                    <span>{UI_MESSAGES.LOADING_FORM_DATA}</span>
                </div>
            )}

            {targetFetchError && (
                <ErrorDisplay
                    error={targetFetchError}
                    title={UI_MESSAGES.FORM_DATA_LOAD_ERROR}
                    onRetry={refetchTargetData}
                    onCancel={onCancel}
                    retryText={UI_MESSAGES.RETRY}
                    cancelText={UI_MESSAGES.CANCEL}
                />
            )}

            {isFormShown && (
                <FormRememberingItsData
                    data={formData}
                    template={template}
                    onSubmit={handleSubmit}
                    onCancel={onCancel}
                    isSubmitting={isSubmitting}
                    fieldsFactory={effectiveFieldsFactory}
                    serverError={rawError}
                    submitButtonLabel={submitButtonLabel ?? getConfirmLabel(templateName)}
                    submitIcon={submitIcon}
                    refineValidationSchema={refineValidationSchema}
                    {...(customLayout
                        ? (typeof customLayout === 'function'
                            ? {renderForm: customLayout as RenderFormCallback}
                            : {children: customLayout as ReactNode})
                        : {})}
                />
            )}

            {rawError && (
                <div ref={submitErrorRef} className="mt-4 scroll-mb-24">
                    <ErrorDisplay
                        error={rawError}
                        fieldPrompts={fieldPrompts}
                    />
                </div>
            )}
        </div>
    );
};
