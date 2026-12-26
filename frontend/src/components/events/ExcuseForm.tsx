import type {ReactElement} from 'react';
import type {HalFormsTemplate} from '../../api';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay';

export type ExcuseTemplateName = 'excuseRegistration' | 'withdrawExcuse';

interface ExcuseFormProps {
    template: HalFormsTemplate;
    templateName: ExcuseTemplateName;
    registrationHref: string;
    onClose: () => void;
    onSaved: () => void;
}

export const ExcuseForm = ({template, templateName, registrationHref, onClose, onSaved}: ExcuseFormProps): ReactElement => (
    <HalFormDisplay
        template={template}
        templateName={templateName}
        resourceData={{}}
        resourceUrl={template.target ?? registrationHref}
        onClose={onClose}
        onSubmitSuccess={onSaved}
        navigateOnSuccess={false}
        reportSuccessAfterClose
    />
);
