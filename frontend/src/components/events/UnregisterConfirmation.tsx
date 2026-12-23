import type {ReactElement} from 'react';
import type {HalFormsTemplate} from '../../api';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay';

interface UnregisterConfirmationProps {
    template: HalFormsTemplate;
    registrationHref: string;
    onClose: () => void;
    onSaved: () => void;
}

const keepReasonOnly = ({reason}: Record<string, unknown>): Record<string, unknown> =>
    typeof reason === 'string' && reason.trim() !== '' ? {reason} : {};

/** Asks for a reason only when the server requires one. */
export const UnregisterConfirmation = ({template, registrationHref, onClose, onSaved}: UnregisterConfirmationProps): ReactElement => {
    const confirmationTemplate = {
        ...template,
        properties: template.properties.filter(prop => prop.name !== 'reason' || prop.required),
    };

    return (
        <HalFormDisplay
            template={confirmationTemplate}
            templateName="unregisterFromEvent"
            resourceData={{}}
            resourceUrl={confirmationTemplate.target ?? registrationHref}
            onClose={onClose}
            onSubmitSuccess={onSaved}
            postprocessPayload={keepReasonOnly}
            navigateOnSuccess={false}
            reportSuccessAfterClose
        />
    );
};
