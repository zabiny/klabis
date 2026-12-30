import {type ReactElement, type ReactNode, useCallback, useMemo} from 'react';
import {Check} from 'lucide-react';
import * as Yup from 'yup';
import {labels} from '../../localization';
import type {HalFormsTemplate} from '../../api';
import type {RegistrationDialogData} from '../../hooks/useRegistrationDialogData';
import {useTodayIso} from '../../hooks/useNow';
import {getRelevantDeadlineIndex} from '../../utils/dateUtils';
import {OFFERS_CAR, transportHintText, type TransportMode} from '../../utils/transportMode';
import {Alert, Button} from '../UI';
import {SyncStatusIndicator} from '../sync/SyncStatusIndicator.tsx';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay';
import type {FormRenderHelpers, RenderFormCallback} from '../HalNavigator2/halforms';
import {MissingInOrisNotice} from './MissingInOrisNotice';
import {createRegistrationFieldsFactory, type SiRequirement} from './registrationFieldsFactory.tsx';
import {toRegistrationFormValues} from './registrationFormValues';

interface RegistrationFormProps {
    mode: 'new' | 'edit';
    template: HalFormsTemplate;
    prefillData: RegistrationDialogData['prefillData'];
    eventContext: RegistrationDialogData['eventContext'];
    excuseButtons: ReactNode;
    onUnregister?: () => void;
    onClose: () => void;
    onSaved: () => void;
}

export const RegistrationForm = ({
    mode,
    template,
    prefillData,
    eventContext,
    excuseButtons,
    onUnregister,
    onClose,
    onSaved,
}: RegistrationFormProps): ReactElement => {
    const todayIso = useTodayIso();

    const transportHint = prefillData?.transportHint;
    const accommodationHint = prefillData?.accommodationHint;

    // The template says whether the number is required at all times; "unless renting" depends on the tick box in the same form.
    const siRequirement: SiRequirement = template.properties.some(prop => prop.name === 'siCardNumber' && prop.required)
        ? 'required'
        : eventContext?.siUsage === 'REQUIRED' && template.properties.some(prop => prop.name === 'wantsToRentSi')
            ? 'unlessRenting'
            : 'none';

    const fieldsFactory = useMemo(
        () => createRegistrationFieldsFactory({mode, siRequirement, transportMode: eventContext?.transportMode}),
        [mode, siRequirement, eventContext?.transportMode],
    );

    const refineValidationSchema = useCallback(
        (schema: Yup.ObjectSchema<Record<string, unknown>>) => {
            const withCarSeats = schema.test('car-offer-requires-seats', function (values) {
                if (values?.transportChoice !== OFFERS_CAR || Number(values?.offeredCarSeats) >= 1) return true;
                return this.createError({
                    path: 'offeredCarSeats',
                    message: labels.events.registrationModal.offeredCarSeatsRequired,
                });
            });
            return siRequirement !== 'unlessRenting'
                ? withCarSeats
                : withCarSeats.test('si-required-unless-renting', function (values) {
                    const siNumber = typeof values?.siCardNumber === 'string' ? values.siCardNumber.trim() : '';
                    if (siNumber || values?.wantsToRentSi) return true;
                    return this.createError({
                        path: 'siCardNumber',
                        message: labels.events.registrationModal.siChipRequiredUnlessRenting,
                    });
                });
        },
        [siRequirement],
    );

    const deadlines = eventContext?.deadlines ?? [];
    const deadlinePassed = deadlines.length > 0
        && deadlines[getRelevantDeadlineIndex(deadlines, todayIso)] < todayIso;

    const resolvedResource = toRegistrationFormValues(prefillData);

    const renderForm: RenderFormCallback = (helpers: FormRenderHelpers) => (
        <div
            data-testid="event-registration-form"
            className="flex flex-col gap-4"
        >
            {deadlinePassed && <Alert severity="warning">{labels.events.registrationModal.deadlinePassedWarning}</Alert>}
            {resolvedResource.missingInOris === true && <MissingInOrisNotice/>}
            {mode === 'edit' && <SyncStatusIndicator syncLink={prefillData?._links?.sync} mode="icon+date"/>}
            {renderOffered(helpers, 'siCardNumber')}
            {renderOffered(helpers, 'wantsToRentSi')}
            {renderOffered(helpers, 'categoryId')}
            {(helpers.hasField('transportChoice') || helpers.hasField('accommodationChoice')) && (
                <div className="flex flex-col gap-3">
                    {helpers.hasField('transportChoice') && (
                        <div>
                            {helpers.renderField('transportChoice')}
                            {transportHint && <TransportHint hint={transportHint} mode={eventContext?.transportMode}/>}
                        </div>
                    )}
                    {helpers.hasField('accommodationChoice') && (
                        <div>
                            {helpers.renderField('accommodationChoice')}
                            {accommodationHint && <AccommodationHint hint={accommodationHint}/>}
                        </div>
                    )}
                </div>
            )}
            {renderOffered(helpers, 'internalNote')}
            {renderOffered(helpers, 'orisNote')}
            <div className="mt-2 flex items-center gap-3 border-t border-border pt-4">
                {excuseButtons}
                {onUnregister && (
                    <Button type="button" variant="danger" onClick={onUnregister}>
                        {labels.buttons.unregister}
                    </Button>
                )}
                <div className="ml-auto flex items-center gap-3">
                    {helpers.renderField('cancel')}
                    {helpers.renderField('submit')}
                </div>
            </div>
        </div>
    );

    return (
        <HalFormDisplay
            template={template}
            templateName={mode === 'new' ? 'registerForEvent' : 'editRegistration'}
            resourceData={resolvedResource}
            resourceUrl={template.target}
            onClose={onClose}
            onSubmitSuccess={onSaved}
            refineValidationSchema={refineValidationSchema}
            navigateOnSuccess={false}
            reportSuccessAfterClose
            successMessage={template.title
                ? labels.events.registrationModal.savedWithTemplate(template.title)
                : labels.ui.savedSuccessfully}
            submitButtonLabel={mode === 'new'
                ? labels.events.registrationModal.confirmNew
                : labels.events.registrationModal.confirmEdit}
            submitIcon={<Check className="h-4 w-4"/>}
            fieldsFactory={fieldsFactory}
            customLayout={renderForm}
        />
    );
};

const renderOffered = (helpers: FormRenderHelpers, fieldName: string): ReactElement | false =>
    helpers.hasField(fieldName) && helpers.renderField(fieldName);

function TransportHint({hint, mode}: {hint: NonNullable<RegistrationDialogData['prefillData']>['transportHint']; mode?: TransportMode}) {
    if (!hint) return null;
    const {bus, cars} = transportHintText(hint, mode);
    return (
        <div data-testid="transport-hint" className="mt-1 flex flex-col text-sm text-text-muted">
            {bus && <p>{bus}</p>}
            {cars && <p>{cars}</p>}
        </div>
    );
}

function AccommodationHint({hint}: {hint: NonNullable<RegistrationDialogData['prefillData']>['accommodationHint']}) {
    if (!hint?.status) return null;
    const hints = labels.events.registrationModal.accommodationHint;
    const text = hint.status === 'PLACE'
        ? (hint.freePlaces === undefined ? undefined : hints.PLACE(hint.freePlaces))
        : hints[hint.status];
    return text ? <p data-testid="accommodation-hint" className="mt-1 text-sm text-text-muted">{text}</p> : null;
}
