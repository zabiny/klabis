import type {ReactElement} from 'react';
import type {HalFormsTemplate} from '../../api';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay';

interface UnregisterConfirmationProps {
    template: HalFormsTemplate;
    registrationHref: string;
    onClose: () => void;
    onSaved: () => void;
}

/** Asks for a reason only when the server's template carries one. */
export const UnregisterConfirmation = ({template, registrationHref, onClose, onSaved}: UnregisterConfirmationProps): ReactElement => (
    <HalFormDisplay
        template={template}
        templateName="unregisterFromEvent"
        resourceData={{}}
        resourceUrl={template.target ?? registrationHref}
        onClose={onClose}
        onSubmitSuccess={onSaved}
        navigateOnSuccess={false}
        reportSuccessAfterClose
    />
);
