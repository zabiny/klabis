import type {ReactElement} from 'react';
import {HalFormDisplay, type HalFormDisplayProps} from '../components/HalNavigator2/HalFormDisplay.tsx';
import type {FormRenderHelpers, RenderFormCallback} from '../components/HalNavigator2/halforms';
import type {HalTemplateAction} from '../api/halResource.ts';
import {selfHref} from '../api/hateoas.ts';
import type {HalFormsTemplate} from '../api';

export interface InlineFormHelpers extends FormRenderHelpers {
    hasField: (fieldName: string) => boolean;
    hasType: (typeName: string) => boolean;
}

export type InlineFormLayout = (helpers: InlineFormHelpers) => ReactElement;

type InlineFormProps =
    Omit<HalFormDisplayProps, 'template' | 'templateName' | 'href' | 'resourceUrl' | 'customLayout'>
    & {
        action: HalTemplateAction;
        /** The action's template as the form should show it, when it differs from the one the server sent. */
        template?: HalFormsTemplate;
        layout?: InlineFormLayout;
    };

/** A form of a resolved action rendered in the page itself. Private core of the inline edit and create hooks. */
export const InlineForm = ({action, template = action.template, layout, ...props}: InlineFormProps): ReactElement => {
    const customLayout: RenderFormCallback | undefined = layout && ((helpers) => layout({
        ...helpers,
        hasField: (fieldName) => template.properties.some(property => property.name === fieldName),
        hasType: (typeName) => template.properties.some(property => property.type === typeName),
    }));

    return (
        <HalFormDisplay
            {...props}
            template={template}
            templateName={action.name}
            href={action.href}
            resourceUrl={selfHref(action.resource)}
            customLayout={customLayout}
        />
    );
};
