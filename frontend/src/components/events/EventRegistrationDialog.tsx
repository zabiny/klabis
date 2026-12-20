import {type ReactElement, useCallback, useEffect, useMemo, useState} from 'react';
import {type LucideIcon, Calendar, Check, FileText, Hourglass, MapPin, Pencil, UserPlus} from 'lucide-react';
import {describeError, getDialogTitleLabel, getFieldLabel, labels} from '../../localization';
import {renderYesNo} from '../../utils/formatters';
import {TransportChoiceValue} from './TransportChoiceValue';
import {accommodationChoiceLabel, accommodationStatusLabel, wantsAccommodation} from '../../utils/accommodationChoice';
import {Alert, Badge, Button, DetailRow, Modal, Skeleton} from '../UI';
import {type RegistrationDialogData, type RegistrationDialogMode, useRegistrationDialogData} from '../../hooks/useRegistrationDialogData';
import {ApiError} from '../../api/apiError';
import type {Link} from '../../api/types';
import {asLinkArray} from '../../api/hateoas';
import type {HalResourceLinks} from '../../api';
import {useTodayIso} from '../../hooks/useNow';
import {formatDate, formatDateTime, getRelevantDeadlineIndex} from '../../utils/dateUtils';
import {HalFormDisplay} from '../HalNavigator2/HalFormDisplay';
import type {FormRenderHelpers, RenderFormCallback} from '../HalNavigator2/halforms';
import * as Yup from 'yup';
import {SyncStatusIndicator} from '../sync/SyncStatusIndicator.tsx';
import {useHalFormOptions} from '../../hooks/useHalFormOptions';
import {OFFERS_CAR, transportModeOffersTransport} from '../../utils/transportMode';
import {createRegistrationFieldsFactory, type SiRequirement} from './registrationFieldsFactory.tsx';

export interface EventRegistrationDialogProps {
    registration: Link | null;
    onClose: () => void;
    onChanged?: () => void;
}

const EXCUSE_TEMPLATE_NAMES = ['excuseRegistration', 'withdrawExcuse'] as const;
type ExcuseTemplateName = typeof EXCUSE_TEMPLATE_NAMES[number];

const MODE_PRESENTATION: Record<RegistrationDialogMode, {title: string; Icon: LucideIcon}> = {
    new: {title: labels.dialogTitles.registerForEvent, Icon: UserPlus},
    view: {title: labels.dialogTitles.registrationDetail, Icon: FileText},
    edit: {title: labels.dialogTitles.editRegistration, Icon: Pencil},
};

export const EventRegistrationDialog = ({
    registration,
    onClose,
    onChanged,
}: EventRegistrationDialogProps): ReactElement | null => {
    const {mode, template, memberName, prefillData, eventContext, isLoading, error} = useRegistrationDialogData(registration);

    const todayIso = useTodayIso();
    const [serverFieldErrors, setServerFieldErrors] = useState<Record<string, string>>({});
    const [confirmingUnregister, setConfirmingUnregister] = useState(false);
    const [excuseAction, setExcuseAction] = useState<ExcuseTemplateName | null>(null);
    useEffect(() => {
        setServerFieldErrors({});
        setConfirmingUnregister(false);
        setExcuseAction(null);
    }, [registration?.href]);

    const transportProp = template?.properties.find(prop => prop.name === 'transportChoice');
    const accommodationProp = template?.properties.find(prop => prop.name === 'accommodationChoice');
    const hasInternalNote = template?.properties.some(prop => prop.name === 'internalNote');
    const hasOrisNote = template?.properties.some(prop => prop.name === 'orisNote');
    const categoryProp = template?.properties.find(prop => prop.name === 'categoryId');
    const {options: categoryOptions, isLoading: categoryOptionsLoading} = useHalFormOptions(categoryProp?.options);
    const showCategoryField = categoryProp !== undefined && (categoryOptionsLoading || categoryOptions.length > 0);
    const transportHint = prefillData?.transportHint;
    const accommodationHint = prefillData?.accommodationHint;
    const {options: transportOptions} = useHalFormOptions(transportProp?.options, transportProp);
    const showTransportCheckbox = transportProp !== undefined && transportModeOffersTransport(eventContext?.transportMode);
    const showAccommodationCheckbox = accommodationProp !== undefined && eventContext?.sharedAccommodationEnabled === true;

    const siUsage = eventContext?.siUsage ?? 'OPTIONAL';
    const showSiField = siUsage !== 'NOT_USED';
    const hasRentProp = template?.properties.some(prop => prop.name === 'wantsToRentSi') ?? false;
    const showRentCheckbox = hasRentProp && showSiField && eventContext?.siRentalAllowed === true;
    const siRequirement: SiRequirement = siUsage !== 'REQUIRED'
        ? 'none'
        : showRentCheckbox ? 'unlessRenting' : 'required';

    const fieldsFactory = useMemo(
        () => createRegistrationFieldsFactory({
            mode: mode === 'edit' ? 'edit' : 'new', siRequirement, transportMode: eventContext?.transportMode, serverFieldErrors,
        }),
        [mode, siRequirement, eventContext?.transportMode, serverFieldErrors],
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

    if (!registration) {
        return null;
    }

    const filteredTemplate = template
        ? {
            ...template,
            properties: template.properties
                .filter(prop => !(prop.name === 'siCardNumber' && !showSiField)
                    && !(prop.name === 'categoryId' && !showCategoryField)
                    && !(prop.name === 'wantsToRentSi' && !showRentCheckbox))
                .map(prop => prop.name === 'siCardNumber'
                    ? {...prop, required: siRequirement === 'required'}
                    : prop),
        }
        : undefined;

    const deadlines = eventContext?.deadlines ?? [];
    const deadlinePassed = deadlines.length > 0
        && deadlines[getRelevantDeadlineIndex(deadlines, todayIso)] < todayIso;

    const missingAffordance = !isLoading && !error && mode === undefined;
    const {title: baseTitle, Icon: HeaderIcon} = MODE_PRESENTATION[mode ?? 'edit'];
    const dialogTitle = memberName ? `${baseTitle} - ${memberName}` : baseTitle;
    const confirmLabel = mode === 'new'
        ? labels.events.registrationModal.confirmNew
        : labels.events.registrationModal.confirmEdit;

    const unregisterTemplate = mode === 'edit' ? prefillData?._templates?.unregisterFromEvent : undefined;
    const unregisterConfirmationTemplate = unregisterTemplate && {
        ...unregisterTemplate,
        properties: unregisterTemplate.properties.filter(prop => prop.name !== 'reason' || prop.required),
    };
    const showUnregisterConfirmation = confirmingUnregister && unregisterConfirmationTemplate !== undefined;

    const excuseTemplates = {
        excuseRegistration: prefillData?._templates?.excuseRegistration,
        withdrawExcuse: prefillData?._templates?.withdrawExcuse,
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

    const handleClose = () => {
        setServerFieldErrors({});
        setConfirmingUnregister(false);
        setExcuseAction(null);
        onClose();
    };

    const resolvedResource: Record<string, unknown> = (() => {
        if (!prefillData) return {};
        const base = prefillData as unknown as Record<string, unknown>;
        const categoryId = (prefillData as {category?: {id?: string}}).category?.id;
        const withDefaults = {...base, wantsToRentSi: base.wantsToRentSi === true};
        return categoryId !== undefined ? {...withDefaults, categoryId} : withDefaults;
    })();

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

    const keepReasonOnly = ({reason}: Record<string, unknown>): Record<string, unknown> =>
        typeof reason === 'string' && reason.trim() !== '' ? {reason} : {};

    const handleSubmitError = (submitError: unknown): boolean => {
        if (submitError instanceof ApiError) {
            setServerFieldErrors(
                submitError.field && !submitError.fieldErrors[submitError.field]
                    ? {...submitError.fieldErrors, [submitError.field]: describeError(submitError)}
                    : submitError.fieldErrors
            );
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
                {unregisterTemplate && (
                    <Button type="button" variant="danger" onClick={() => setConfirmingUnregister(true)}>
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

    let modalTitle: string | undefined = dialogTitle;
    if (activeExcuseTemplate && excuseAction) {
        modalTitle = getDialogTitleLabel(excuseAction);
    } else if (showUnregisterConfirmation) {
        modalTitle = getDialogTitleLabel('unregisterFromEvent');
    }

    return (
        <Modal
            isOpen={true}
            onClose={handleClose}
            closeOnBackdropClick={true}
            size="lg"
            title={modalTitle}
            headerIcon={<HeaderIcon className="h-5 w-5 text-primary"/>}
            context={!isLoading && eventContext
                ? <RegistrationContext event={eventContext}/>
                : undefined}
        >
            {isLoading ? (
                <DialogSkeleton/>
            ) : activeExcuseTemplate && excuseAction ? (
                <HalFormDisplay
                    // distinct key: otherwise Formik keeps the edit form values and they leak into the excuse payload
                    key={excuseAction}
                    template={activeExcuseTemplate}
                    templateName={excuseAction}
                    resourceData={{}}
                    resourceUrl={activeExcuseTemplate.target ?? registration.href}
                    onClose={handleClose}
                    onSubmitSuccess={() => onChanged?.()}
                    navigateOnSuccess={false}
                />
            ) : error && !showUnregisterConfirmation ? (
                <Alert severity="error">{labels.events.registrationModal.prefillLoadError}</Alert>
            ) : showUnregisterConfirmation ? (
                <HalFormDisplay
                    template={unregisterConfirmationTemplate}
                    templateName="unregisterFromEvent"
                    resourceData={{}}
                    resourceUrl={unregisterConfirmationTemplate.target ?? registration.href}
                    onClose={handleClose}
                    onSubmitSuccess={() => onChanged?.()}
                    postprocessPayload={keepReasonOnly}
                    navigateOnSuccess={false}
                />
            ) : mode === 'view' && prefillData ? (
                <ReadOnlyRegistration
                    registration={resolvedResource}
                    memberName={memberName}
                    eventContext={eventContext}
                    onClose={handleClose}
                    syncLink={prefillData._links?.sync}
                    actions={excuseButtons}
                />
            ) : missingAffordance || !filteredTemplate ? (
                <Alert severity="error">{labels.events.registrationModal.noRegistrationAffordance}</Alert>
            ) : (
                <HalFormDisplay
                    template={filteredTemplate}
                    templateName={mode === 'new' ? 'registerForEvent' : 'editRegistration'}
                    resourceData={resolvedResource}
                    resourceUrl={filteredTemplate.target}
                    onClose={handleClose}
                    onSubmitSuccess={() => onChanged?.()}
                    onSubmitError={handleSubmitError}
                    postprocessPayload={stripHiddenSharedServices}
                    refineValidationSchema={refineValidationSchema}
                    navigateOnSuccess={false}
                    successMessage={filteredTemplate.title
                        ? labels.events.registrationModal.savedWithTemplate(filteredTemplate.title)
                        : labels.ui.savedSuccessfully}
                    submitButtonLabel={confirmLabel}
                    submitIcon={<Check className="h-4 w-4"/>}
                    fieldsFactory={fieldsFactory}
                    customLayout={renderForm}
                />
            )}
        </Modal>
    );
};

const hasText = (value: unknown): boolean => typeof value === 'string' && value.trim() !== '';

function ReadOnlyRegistration({registration, memberName, eventContext, onClose, syncLink, actions}: {
    actions?: ReactElement;
    syncLink?: HalResourceLinks;
    registration: Record<string, unknown>;
    memberName: string;
    eventContext: RegistrationDialogData['eventContext'];
    onClose: () => void;
}) {
    const category = (registration.category as {name?: string} | null | undefined)?.name;
    const registeredAt = registration.registeredAt as string | undefined;

    return (
        <div data-testid="event-registration-detail" className="flex flex-col gap-4">
            {registration.missingInOris === true && <MissingInOrisNotice/>}
            {registration.excused === true && (
                <div data-testid="excused-notice">
                    <Badge variant="default">{labels.events.excused}</Badge>
                </div>
            )}
            <SyncStatusIndicator syncLink={syncLink} mode="icon+date"/>
            <dl className="flex flex-col">
                {memberName && <DetailRow label={labels.fields.memberId}>{memberName}</DetailRow>}
                {category && <DetailRow label={labels.events.registrationModal.category}>{category}</DetailRow>}
                {registration.siCardNumber != null && (
                    <DetailRow label={labels.events.registrationModal.siChip}>{String(registration.siCardNumber)}</DetailRow>
                )}
                {registration.wantsToRentSi === true && (
                    <DetailRow label={labels.events.registrationModal.rentSi}>{renderYesNo(true)}</DetailRow>
                )}
                {registration.excused === true && hasText(registration.excuseReason) && (
                    <DetailRow label={labels.events.excuseReason}>{String(registration.excuseReason)}</DetailRow>
                )}
                {registeredAt && (
                    <DetailRow label={labels.tables.registeredAt}>{formatDateTime(registeredAt)}</DetailRow>
                )}
                {registration.transportChoice != null && (
                    <DetailRow label={getFieldLabel('transportChoice')}><TransportChoiceValue
                        choice={registration.transportChoice as string}
                        status={registration.transportStatus as string | undefined}
                        mode={eventContext?.transportMode}
                        driverLink={asLinkArray((registration._links as Record<string, HalResourceLinks> | undefined)?.transportDriver)[0]}
                    /></DetailRow>
                )}
                {registration.accommodationChoice != null && (
                    <DetailRow label={getFieldLabel('accommodationChoice')}>
                        {accommodationChoiceLabel(registration.accommodationChoice as string)}
                        {wantsAccommodation(registration.accommodationChoice as string) && accommodationStatusLabel(registration.accommodationStatus as string | undefined) && (
                            <> (<span data-testid="accommodation-status">{accommodationStatusLabel(registration.accommodationStatus as string | undefined)}</span>)</>
                        )}
                    </DetailRow>
                )}
                {hasText(registration.internalNote) && (
                    <DetailRow label={getFieldLabel('internalNote')}>{String(registration.internalNote)}</DetailRow>
                )}
                {hasText(registration.orisNote) && (
                    <DetailRow label={getFieldLabel('orisNote')}>{String(registration.orisNote)}</DetailRow>
                )}
            </dl>
            <div className="mt-2 flex items-center justify-end gap-3 border-t border-border pt-4">
                {actions}
                <Button variant="secondary" onClick={onClose}>{labels.buttons.close}</Button>
            </div>
        </div>
    );
}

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

function MissingInOrisNotice() {
    return (
        <div data-testid="missing-in-oris-notice">
            <Badge variant="warning">{labels.events.missingInOris}</Badge>
        </div>
    );
}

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

function RegistrationContext({
    event,
}: {
    event: RegistrationDialogData['eventContext'];
}) {
    const todayIso = useTodayIso();
    const relevantDeadline = event?.deadlines && event.deadlines.length > 0
        ? event.deadlines[getRelevantDeadlineIndex(event.deadlines, todayIso)]
        : undefined;

    return (
        <div className="flex flex-col gap-2.5">
            {event?.name && (
                <p className="text-base font-bold text-text-primary">{event.name}</p>
            )}
            {(event?.eventDate || event?.location) && (
                <div className="flex flex-wrap items-center gap-[18px]">
                    {event?.eventDate && (
                        <span className="flex items-center gap-1.5">
                            <Calendar className="h-3.5 w-3.5 text-primary"/>
                            <span className="text-[13px] text-text-secondary">{formatDate(event.eventDate)}</span>
                        </span>
                    )}
                    {event?.location && (
                        <span className="flex items-center gap-1.5">
                            <MapPin className="h-3.5 w-3.5 text-primary"/>
                            <span className="text-[13px] text-text-secondary">{event.location}</span>
                        </span>
                    )}
                </div>
            )}
            {relevantDeadline && (
                <span
                    data-testid="registration-deadline-chip"
                    className="inline-flex items-center gap-2 self-start rounded-md border border-orange-200 bg-orange-50 px-3 py-1.5"
                >
                    <Hourglass className="h-3.5 w-3.5 text-amber-600"/>
                    <span className="text-xs font-semibold text-amber-800">
                        {labels.events.registrationModal.deadlinePrefix(formatDate(relevantDeadline))}
                    </span>
                </span>
            )}
        </div>
    );
}
