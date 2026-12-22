import type {ReactElement} from 'react';
import type {HalFormFieldFactory, RenderFormCallback, FormRenderHelpers} from './halforms';
import type {HalFormsTemplate, HalResponse} from '../../api';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {HalFormDisplay} from './HalFormDisplay';
import {Alert, Spinner} from '../UI';
import {describeError, labels} from '../../localization';

export interface HalFormPanelRenderHelpers extends FormRenderHelpers {
    hasField: (fieldName: string) => boolean;
    hasType: (typeName: string) => boolean;
}

export type HalFormPanelChildren = (helpers: HalFormPanelRenderHelpers) => ReactElement;

export interface HalFormPanelProps {
    collectionUrl?: string;
    templateName: string;
    initialData?: Record<string, unknown>;
    fieldsFactory?: HalFormFieldFactory;
    onSuccess?: (responseData?: unknown) => void;
    onCancel?: () => void;
    navigateOnSuccess?: boolean;
    templateMissingMessage?: string;
    successMessage?: string;
    submitButtonLabel?: string;
    /**
     * Optional template override. When provided, the panel skips its own collection
     * query and uses this template directly. Used by HalFormsPageLayout, which
     * already resolved the template from the page resource.
     */
    template?: HalFormsTemplate;
    children: HalFormPanelChildren;
}

export function HalFormPanel({
    collectionUrl, templateName, initialData = {},
    fieldsFactory, onSuccess, onCancel, navigateOnSuccess,
    templateMissingMessage, successMessage, submitButtonLabel, template: templateOverride, children,
}: HalFormPanelProps): ReactElement {
    const {data: collectionData, isLoading, error} = useAuthorizedQuery<HalResponse>(collectionUrl, {
        enabled: templateOverride === undefined,
    });

    if (!templateOverride && isLoading) {
        return (
            <div className="flex items-center gap-2">
                <Spinner/>
                <span>{labels.ui.loading}</span>
            </div>
        );
    }
    if (!templateOverride && error) return <Alert severity="error">{describeError(error)}</Alert>;

    const template = templateOverride ?? collectionData?._templates?.[templateName] ?? null;
    if (!template) {
        return <Alert severity="error">{templateMissingMessage ?? `Template "${templateName}" není dostupný.`}</Alert>;
    }

    const fieldNameSet = new Set(template.properties.map(p => p.name));
    const fieldTypeSet = new Set(template.properties.map(p => p.type));

    const customLayout: RenderFormCallback = (helpers) => children({
        ...helpers,
        hasField: (name: string) => fieldNameSet.has(name),
        hasType: (typeName: string) => fieldTypeSet.has(typeName),
    });

    return (
        <HalFormDisplay
            template={template}
            templateName={templateName}
            resourceData={initialData}
            resourceUrl={collectionUrl}
            onClose={onCancel ?? (() => {})}
            onSubmitSuccess={onSuccess}
            fieldsFactory={fieldsFactory}
            navigateOnSuccess={navigateOnSuccess}
            successMessage={successMessage}
            submitButtonLabel={submitButtonLabel}
            customLayout={customLayout}
        />
    );
}
