/**
 * Layout wrapper for pages that want to display inline HAL Forms.
 * Inline form requests (HalFormButton modal={false}) replace the page content with HalFormPanel.
 * Modal forms are rendered by the button itself through useTemplateDialog.
 */

import {type ReactElement, type ReactNode} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {useHalForm} from '../../contexts/halFormContext.ts';
import {HalFormDisplay} from './HalFormDisplay.tsx';
import {HalFormPanel} from './HalFormPanel.tsx';
import type {HalFormsTemplate} from '../../api';
import {selfHref} from '../../api/hateoas.ts';

interface HalFormsPageLayoutProps {
    children: ReactNode;
}

export function HalFormsPageLayout({children}: HalFormsPageLayoutProps): ReactElement {
    const {resourceData: pageResource} = useHalPageData();
    const {currentFormRequest, closeForm} = useHalForm();

    const pageTemplates = pageResource?._templates as Record<string, HalFormsTemplate> | undefined;
    const template = currentFormRequest ? pageTemplates?.[currentFormRequest.templateName] : undefined;

    const handleCancel = () => {
        closeForm();
        currentFormRequest?.onCancel?.();
    };

    if (!currentFormRequest || !template) {
        return <div className="space-y-6">{children}</div>;
    }

    const formPanel = currentFormRequest.children ? (
        <HalFormPanel
            collectionUrl={selfHref(pageResource)}
            templateName={currentFormRequest.templateName}
            template={template}
            fieldsFactory={currentFormRequest.fieldsFactory}
            onSuccess={closeForm}
            onCancel={handleCancel}
            navigateOnSuccess={currentFormRequest.navigateOnSuccess}
            submitButtonLabel={currentFormRequest.submitButtonLabel}
        >
            {currentFormRequest.children}
        </HalFormPanel>
    ) : (
        <HalFormDisplay
            template={template}
            templateName={currentFormRequest.templateName}
            resourceData={(pageResource ?? {}) as Record<string, unknown>}
            onClose={closeForm}
            onSubmitSuccess={closeForm}
            fieldsFactory={currentFormRequest.fieldsFactory}
            navigateOnSuccess={currentFormRequest.navigateOnSuccess}
            submitButtonLabel={currentFormRequest.submitButtonLabel}
        />
    );

    const inlineTitle = currentFormRequest.dialogTitle ?? template.title;
    return (
        <div className="space-y-6">
            {inlineTitle && (
                <h1 className="text-3xl font-bold text-text-primary">{inlineTitle}</h1>
            )}
            {formPanel}
        </div>
    );
}
