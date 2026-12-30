import {type ReactElement, useState} from 'react';
import {type LucideIcon, FileText, Pencil, UserPlus} from 'lucide-react';
import {getDialogTitleLabel, labels} from '../../localization';
import {Alert, Button, Modal, Skeleton} from '../UI';
import {type RegistrationDialogMode, useRegistrationDialogData} from '../../hooks/useRegistrationDialogData';
import type {Link} from '../../api/types';
import {halResource} from '../../api/halResource';
import {ExcuseForm, type ExcuseTemplateName} from './ExcuseForm';
import {ReadOnlyRegistration} from './ReadOnlyRegistration';
import {RegistrationContext} from './RegistrationContext';
import {RegistrationForm} from './RegistrationForm';
import {toRegistrationFormValues} from './registrationFormValues';
import {UnregisterConfirmation} from './UnregisterConfirmation';

export interface EventRegistrationDialogProps {
    registration: Link;
    onClose: () => void;
    onChanged?: () => void;
    startWithUnregisterConfirmation?: boolean;
}

const EXCUSE_TEMPLATE_NAMES: readonly ExcuseTemplateName[] = ['excuseRegistration', 'withdrawExcuse'];

const MODE_PRESENTATION: Record<RegistrationDialogMode, {title: string; Icon: LucideIcon}> = {
    new: {title: labels.dialogTitles.registerForEvent, Icon: UserPlus},
    view: {title: labels.dialogTitles.registrationDetail, Icon: FileText},
    edit: {title: labels.dialogTitles.editRegistration, Icon: Pencil},
};

/** Mount it only while open, keyed by the registration href: its state starts anew on each mount. */
export const EventRegistrationDialog = ({
    registration,
    onClose,
    onChanged,
    startWithUnregisterConfirmation = false,
}: EventRegistrationDialogProps): ReactElement => {
    const {mode, template, memberName, prefillData, eventContext, isLoading, error} = useRegistrationDialogData(registration);
    const [confirmingUnregister, setConfirmingUnregister] = useState(startWithUnregisterConfirmation);
    const [excuseAction, setExcuseAction] = useState<ExcuseTemplateName | null>(null);

    const registrationActions = halResource(prefillData);
    const unregisterTemplate = mode === 'edit' ? registrationActions.template('unregisterFromEvent')?.template : undefined;
    const showUnregisterConfirmation = confirmingUnregister && unregisterTemplate !== undefined;

    const excuseTemplates = {
        excuseRegistration: registrationActions.template('excuseRegistration')?.template,
        withdrawExcuse: registrationActions.template('withdrawExcuse')?.template,
    };
    const activeExcuseTemplate = excuseAction ? excuseTemplates[excuseAction] : undefined;

    const excuseButtons = (
        <>
            {EXCUSE_TEMPLATE_NAMES.map(name => excuseTemplates[name] && (
                <Button key={name} type="button" variant="secondary" onClick={() => setExcuseAction(name)}>
                    {labels.templates[name]}
                </Button>
            ))}
        </>
    );

    const handleSaved = () => onChanged?.();

    const renderContent = (): ReactElement => {
        if (isLoading) {
            return <DialogSkeleton/>;
        }
        if (activeExcuseTemplate && excuseAction) {
            return (
                <ExcuseForm
                    template={activeExcuseTemplate}
                    templateName={excuseAction}
                    registrationHref={registration.href}
                    onClose={onClose}
                    onSaved={handleSaved}
                />
            );
        }
        if (error && !showUnregisterConfirmation) {
            return <Alert severity="error">{labels.events.registrationModal.prefillLoadError}</Alert>;
        }
        if (showUnregisterConfirmation) {
            return (
                <UnregisterConfirmation
                    template={unregisterTemplate}
                    registrationHref={registration.href}
                    onClose={onClose}
                    onSaved={handleSaved}
                />
            );
        }
        if (mode === 'view' && prefillData) {
            return (
                <ReadOnlyRegistration
                    registration={toRegistrationFormValues(prefillData)}
                    memberName={memberName}
                    eventContext={eventContext}
                    onClose={onClose}
                    syncLink={prefillData._links?.sync}
                    actions={excuseButtons}
                />
            );
        }
        if (mode === undefined || mode === 'view' || !template) {
            return <Alert severity="error">{labels.events.registrationModal.noRegistrationAffordance}</Alert>;
        }
        return (
            <RegistrationForm
                mode={mode}
                template={template}
                prefillData={prefillData}
                eventContext={eventContext}
                excuseButtons={excuseButtons}
                onUnregister={unregisterTemplate && (() => setConfirmingUnregister(true))}
                onClose={onClose}
                onSaved={handleSaved}
            />
        );
    };

    const {title: baseTitle, Icon: HeaderIcon} = MODE_PRESENTATION[mode ?? 'edit'];
    let modalTitle = memberName ? `${baseTitle} - ${memberName}` : baseTitle;
    if (activeExcuseTemplate && excuseAction) {
        modalTitle = getDialogTitleLabel(excuseAction) ?? modalTitle;
    } else if (showUnregisterConfirmation) {
        modalTitle = getDialogTitleLabel('unregisterFromEvent') ?? modalTitle;
    }

    return (
        <Modal
            isOpen={true}
            onClose={onClose}
            size="lg"
            title={modalTitle}
            headerIcon={<HeaderIcon className="h-5 w-5 text-primary"/>}
            context={!isLoading && eventContext
                ? <RegistrationContext event={eventContext}/>
                : undefined}
        >
            {renderContent()}
        </Modal>
    );
};

function DialogSkeleton() {
    return (
        <div data-testid="event-registration-dialog-skeleton" className="flex flex-col gap-4">
            <Skeleton height="1.25rem" width="60%"/>
            <Skeleton height="1rem" width="45%"/>
            <Skeleton height="2.75rem"/>
            <Skeleton height="2.75rem"/>
        </div>
    );
}
