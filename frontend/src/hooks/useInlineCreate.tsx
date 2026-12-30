import {type ReactElement, useRef, useState} from 'react';
import {halResource, type HalTemplateAction} from '../api/halResource.ts';
import type {HalFormFieldFactory} from '../components/HalNavigator2/halforms';
import {PageHeader} from '../components/UI';
import {InlineForm, type InlineFormLayout} from './inlineForm.tsx';

export interface InlineCreateOptions {
    layout: InlineFormLayout;
    fieldsFactory?: HalFormFieldFactory;
    submitButtonLabel?: string;
}

export interface InlineCreateRequest {
    /** Replaces the default layout for this opening. */
    layout?: InlineFormLayout;
    /** Runs after the form is closed by the user's cancel, not after success. */
    onCancel?: () => void;
}

export interface InlineCreate {
    /** The create action of the resource; undefined = the server offers no create, so render no trigger. */
    action: HalTemplateAction | undefined;
    isOpen: boolean;
    open: (request?: InlineCreateRequest) => void;
    close: () => void;
    /** The page heading and the form while open, null otherwise. */
    form: () => ReactElement | null;
}

const EMPTY_VALUES = {};

export function useInlineCreate(resource: object, templateName: string, options: InlineCreateOptions): InlineCreate {
    const {layout, fieldsFactory, submitButtonLabel} = options;
    const [request, setRequest] = useState<InlineCreateRequest | null>(null);
    // HalFormDisplay calls onClose also after a success it does not navigate from.
    const succeeded = useRef(false);

    const action = halResource(resource).template(templateName);
    const isOpen = request !== null && action !== undefined;

    const open = (nextRequest: InlineCreateRequest = {}) => {
        if (!action) return;
        succeeded.current = false;
        setRequest(nextRequest);
    };

    const close = () => setRequest(null);

    const handleSuccess = () => {
        succeeded.current = true;
        close();
    };

    const handleClose = () => {
        if (succeeded.current) return;
        close();
        request?.onCancel?.();
    };

    const form = (): ReactElement | null => isOpen ? (
        <>
            {action.dialogTitle && <PageHeader title={action.dialogTitle}/>}
            <InlineForm
                action={action}
                layout={request.layout ?? layout}
                resourceData={EMPTY_VALUES}
                onClose={handleClose}
                onSubmitSuccess={handleSuccess}
                fieldsFactory={fieldsFactory}
                submitButtonLabel={submitButtonLabel}
            />
        </>
    ) : null;

    return {action, isOpen, open, close, form};
}
