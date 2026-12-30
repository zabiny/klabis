import {type ReactElement, type ReactNode, useMemo, useState} from 'react';
import {halResource, type HalTemplateAction} from '../api/halResource.ts';
import type {HalFormFieldFactory} from '../components/HalNavigator2/halforms';
import {labels} from '../localization';
import {enrichTemplateWithReadOnlyFields} from '../utils/halFormsUtils.ts';
import {InlineForm, type InlineFormLayout} from './inlineForm.tsx';

export interface InlineEditOptions {
    /** What the form prefills from. Default: the resource itself. Keeps `_links` for the prefill probe. */
    formData?: object;
    /** Runs after the payload is cut down to the editable fields. */
    postprocessPayload?: (payload: Record<string, unknown>) => Record<string, unknown>;
    fieldsFactory?: HalFormFieldFactory;
    submitIcon?: ReactNode;
    /** Opens in edit mode (detail opened from a list row "Upravit"). */
    initialEditing?: boolean;
    /** Replaces "back to read view" after cancel and after save. */
    onClose?: () => void;
}

export interface InlineEdit {
    /** The edit action of the resource; undefined = the server offers no edit, so render no trigger. */
    action: HalTemplateAction | undefined;
    isEditing: boolean;
    start: () => void;
    cancel: () => void;
    /** While editing: the field is an input (not readOnly in the server's template). False otherwise. */
    isEditable: (fieldName: string) => boolean;
    /** While editing: the field is in the template or, for custom layouts, a read-only resource field. */
    hasField: (fieldName: string) => boolean;
    /** The form while editing, null otherwise. With `layout` the template is enriched with read-only resource fields. */
    form: (layout?: InlineFormLayout) => ReactElement | null;
}

export function useInlineEditing(resource: object, templateName: string, options: InlineEditOptions = {}): InlineEdit {
    const {formData = resource, postprocessPayload, fieldsFactory, submitIcon, initialEditing = false, onClose} = options;
    const [editingRequested, setEditingRequested] = useState(initialEditing);

    const action = halResource(resource).template(templateName);
    const template = action?.template;
    const isEditing = editingRequested && action !== undefined;

    const enrichedTemplate = useMemo(
        () => isEditing && template
            ? enrichTemplateWithReadOnlyFields(template, resource as Record<string, unknown>)
            : undefined,
        [isEditing, template, resource]);

    const isEditable = (fieldName: string) => isEditing
        && !!template?.properties.some(property => property.name === fieldName && property.readOnly !== true);

    const hasField = (fieldName: string) => !!enrichedTemplate?.properties.some(property => property.name === fieldName);

    const cancel = onClose ?? (() => setEditingRequested(false));

    const submittedPayload = (payload: Record<string, unknown>) => {
        const editable = Object.fromEntries(Object.entries(payload).filter(([fieldName]) => isEditable(fieldName)));
        return postprocessPayload ? postprocessPayload(editable) : editable;
    };

    const form = (layout?: InlineFormLayout): ReactElement | null => isEditing && action ? (
        <InlineForm
            action={action}
            template={layout ? enrichedTemplate : action.template}
            layout={layout}
            resourceData={formData}
            onClose={cancel}
            postprocessPayload={submittedPayload}
            successMessage={labels.ui.savedSuccessfully}
            submitButtonLabel={labels.buttons.saveChanges}
            submitIcon={submitIcon}
            fieldsFactory={fieldsFactory}
            navigateOnSuccess={false}
        />
    ) : null;

    return {
        action,
        isEditing,
        start: () => setEditingRequested(true),
        cancel,
        isEditable,
        hasField,
        form,
    };
}
