import {type ReactElement, type ReactNode, useCallback, useMemo, useState} from 'react';
import {Check} from 'lucide-react';
import * as Yup from 'yup';
import {labels} from '../../localization';
import {ApiError} from '../../api/apiError';
import type {HalFormsTemplate} from '../../api';
import type {RegistrationDialogData} from '../../hooks/useRegistrationDialogData';
import {useTodayIso} from '../../hooks/useNow';
import {useHalFormOptions} from '../../hooks/useHalFormOptions';
import {getRelevantDeadlineIndex} from '../../utils/dateUtils';
import {OFFERS_CAR, transportModeOffersTransport} from '../../utils/transportMode';
import {Alert, Button} from '../UI';
import {SyncStatusIndicator} from '../sync/SyncStatusIndicator.tsx';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay';
import {type FormRenderHelpers, type RenderFormCallback, serverFieldErrors} from '../HalNavigator2/halforms';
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
    const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

    const transportProp = template.properties.find(prop => prop.name === 'transportChoice');
    const accommodationProp = template.properties.find(prop => prop.name === 'accommodationChoice');
    const hasInternalNote = template.properties.some(prop => prop.name === 'internalNote');
    const hasOrisNote = template.properties.some(prop => prop.name === 'orisNote');
    const categoryProp = template.properties.find(prop => prop.name === 'categoryId');
    const {options: categoryOptions, isLoading: categoryOptionsLoading} = useHalFormOptions(categoryProp?.options);
    const showCategoryField = categoryProp !== undefined && (categoryOptionsLoading || categoryOptions.length > 0);
    const transportHint = prefillData?.transportHint;
    const accommodationHint = prefillData?.accommodationHint;
    const {options: transportOptions} = useHalFormOptions(transportProp?.options, transportProp);
    const showTransportCheckbox = transportProp !== undefined && transportModeOffersTransport(eventContext?.transportMode);
    const showAccommodationCheckbox = accommodationProp !== undefined && eventContext?.sharedAccommodationEnabled === true;

    const siUsage = eventContext?.siUsage ?? 'OPTIONAL';
    const showSiField = siUsage !== 'NOT_USED';
    const hasRentProp = template.properties.some(prop => prop.name === 'wantsToRentSi');
    const showRentCheckbox = hasRentProp && showSiField && eventContext?.siRentalAllowed === true;
    const siRequirement: SiRequirement = siUsage !== 'REQUIRED'
        ? 'none'
        : showRentCheckbox ? 'unlessRenting' : 'required';

    const fieldsFactory = useMemo(
        () => createRegistrationFieldsFactory({
            mode, siRequirement, transportMode: eventContext?.transportMode, serverFieldErrors: fieldErrors,
        }),
        [mode, siRequirement, eventContext?.transportMode, fieldErrors],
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

    const filteredTemplate = {
        ...template,
        properties: template.properties
            .filter(prop => !(prop.name === 'siCardNumber' && !showSiField)
                && !(prop.name === 'categoryId' && !showCategoryField)
                && !(prop.name === 'wantsToRentSi' && !showRentCheckbox))
            .map(prop => prop.name === 'siCardNumber'
                ? {...prop, required: siRequirement === 'required'}
                : prop),
    };

    const deadlines = eventContext?.deadlines ?? [];
    const deadlinePassed = deadlines.length > 0
        && deadlines[getRelevantDeadlineIndex(deadlines, todayIso)] < todayIso;

    const resolvedResource = toRegistrationFormValues(prefillData);

    const stripHiddenSharedServices = (payload: Record<string, unknown>): Record<string, unknown> => {
        const next = {...payload};
        const driverChoiceKept = resolvedResource.transportChoice === OFFERS_CAR
            && !transportOptions.some(option => option.value === OFFERS_CAR);
        if (!showTransportCheckbox || driverChoiceKept) delete next.transportChoice;
        if (!showTransportCheckbox || driverChoiceKept || next.transportChoice !== OFFERS_CAR) delete next.offeredCarSeats;
        if (!showAccommodationCheckbox) delete next.accommodationChoice;
        if (!showSiField) delete next.siCardNumber;
        if (!showRentCheckbox) delete next.wantsToRentSi;
        if (!showCategoryField) delete next.categoryId;
        return next;
    };

    const handleSubmitError = (submitError: unknown): boolean => {
        if (submitError instanceof ApiError) {
            setFieldErrors(serverFieldErrors(submitError));
        }
        return false;
    };

    const renderForm: RenderFormCallback = (helpers: FormRenderHelpers) => (
        <div
            data-testid="event-registration-form"
            className="flex flex-col gap-4"
        >
            {deadlinePassed && <Alert severity="warning">{labels.events.registrationModal.deadlinePassedWarning}</Alert>}
            {resolvedResource.missingInOris === true && <MissingInOrisNotice/>}
            {mode === 'edit' && <SyncStatusIndicator syncLink={prefillData?._links?.sync} mode="icon+date"/>}
            {showSiField && helpers.renderField('siCardNumber')}
            {showRentCheckbox && helpers.renderField('wantsToRentSi')}
            {showCategoryField && helpers.renderField('categoryId')}
            {(showTransportCheckbox || showAccommodationCheckbox) && (
                <div className="flex flex-col gap-3">
                    {showTransportCheckbox && (
                        <div>
                            {helpers.renderField('transportChoice')}
                            {transportHint && <TransportHint hint={transportHint} mode={eventContext?.transportMode}/>}
                        </div>
                    )}
                    {showAccommodationCheckbox && (
                        <div>
                            {helpers.renderField('accommodationChoice')}
                            {accommodationHint && <AccommodationHint hint={accommodationHint}/>}
                        </div>
                    )}
                </div>
            )}
            {hasInternalNote && helpers.renderField('internalNote')}
            {hasOrisNote && helpers.renderField('orisNote')}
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
            template={filteredTemplate}
            templateName={mode === 'new' ? 'registerForEvent' : 'editRegistration'}
            resourceData={resolvedResource}
            resourceUrl={filteredTemplate.target}
            onClose={onClose}
            onSubmitSuccess={onSaved}
            onSubmitError={handleSubmitError}
            postprocessPayload={stripHiddenSharedServices}
            refineValidationSchema={refineValidationSchema}
            navigateOnSuccess={false}
            reportSuccessAfterClose
            successMessage={filteredTemplate.title
                ? labels.events.registrationModal.savedWithTemplate(filteredTemplate.title)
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

function TransportHint({hint, mode}: {hint: NonNullable<RegistrationDialogData['prefillData']>['transportHint']; mode?: string}) {
    if (!hint) return null;
    const hints = labels.events.registrationModal.transportHint;
    const busText = (() => {
        if (hint.status === undefined) return undefined;
        if (hint.status === 'PLACE') return hint.freePlaces === undefined ? undefined : hints.PLACE(hint.freePlaces);
        if (hint.status === 'SUBSTITUTE' && mode === 'COMBINED') return hints.SUBSTITUTE_COMBINED;
        return hints[hint.status];
    })();
    const carText = hint.carFreeSeats === undefined ? undefined : hints.carFreeSeats(hint.carFreeSeats);
    return (
        <div data-testid="transport-hint" className="mt-1 flex flex-col text-sm text-text-secondary">
            {busText && <p>{busText}</p>}
            {carText && <p>{carText}</p>}
        </div>
    );
}

function AccommodationHint({hint}: {hint: NonNullable<RegistrationDialogData['prefillData']>['accommodationHint']}) {
    if (!hint?.status) return null;
    const hints = labels.events.registrationModal.accommodationHint;
    const text = hint.status === 'PLACE'
        ? (hint.freePlaces === undefined ? undefined : hints.PLACE(hint.freePlaces))
        : hints[hint.status];
    return text ? <p data-testid="accommodation-hint" className="mt-1 text-sm text-text-secondary">{text}</p> : null;
}
