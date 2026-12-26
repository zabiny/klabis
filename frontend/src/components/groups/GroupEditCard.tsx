import type {ReactElement, ReactNode} from 'react';
import {Card} from '../UI';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay.tsx';
import type {HalFormsTemplate} from '../../api';
import {labels} from '../../localization';

interface GroupEditCardProps {
    template: HalFormsTemplate;
    templateName: string;
    resourceData: object;
    onClose: () => void;
    children?: ReactNode;
}

export const GroupEditCard = ({template, templateName, resourceData, onClose, children}: GroupEditCardProps): ReactElement => (
    <Card className="p-6">
        {children}
        <HalFormDisplay
            template={template}
            templateName={templateName}
            resourceData={resourceData}
            onClose={onClose}
            successMessage={labels.ui.savedSuccessfully}
            submitButtonLabel={labels.buttons.saveChanges}
        />
    </Card>
);
