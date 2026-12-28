/* eslint-disable react-refresh/only-export-components -- module exports a field-factory function alongside its private field components, mirroring eventFormFieldsFactory.tsx */
import {type ReactElement} from 'react';
import {WANTS_ACCOMMODATION, wantsAccommodation, type AccommodationChoice} from '../../utils/accommodationChoice';
import {OFFERS_CAR, transportModeAllowsCars, WANTS_TRANSPORT, wantsTransport, type TransportChoice} from '../../utils/transportMode';
import {useField, useFormikContext} from 'formik';
import clsx from 'clsx';
import {Bus, CreditCard} from 'lucide-react';
import {FieldError} from '../UI/forms/FieldError.tsx';
import {FieldWrapper} from '../UI/forms/FieldWrapper.tsx';
import {checkboxClasses, controlClasses, controlSizeClasses, invalidControlClasses} from '../UI/forms/controlClasses.ts';
import type {HalFormFieldFactory, HalFormsInputProps} from '../HalNavigator2/halforms';
import {klabisFieldsFactory} from '../KlabisFieldsFactory.tsx';
import {useHalFormOptions} from '../../hooks/useHalFormOptions';
import {labels} from '../../localization';

export type SiRequirement = 'none' | 'required' | 'unlessRenting';

interface RegistrationFactoryOptions {
    mode: 'new' | 'edit';
    siRequirement: SiRequirement;
    transportMode?: string;
    serverFieldErrors: Record<string, string>;
}

/**
 * Domain-specific client-side message for the SI chip field. The engine's Yup schema
 * (built from `required` + `regex`) still gates submission with generic messages;
 * this only chooses which localized string the dialog shows on the field.
 */
const siCardDisplayError = (
    prop: HalFormsInputProps['prop'],
    raw: unknown,
    requirement: SiRequirement,
    renting: boolean,
): string | undefined => {
    const value = typeof raw === 'string' ? raw.trim() : '';
    if (!value && requirement === 'required') return labels.events.registrationModal.siChipRequired;
    if (!value && requirement === 'unlessRenting' && !renting) return labels.events.registrationModal.siChipRequiredUnlessRenting;
    if (value && prop.regex) {
        let regex: RegExp | null = null;
        try {
            regex = new RegExp(prop.regex);
        } catch {
            regex = null;
        }
        if (regex && !regex.test(value)) return labels.events.registrationModal.siChipInvalidFormat;
    }
    return undefined;
};

const SiCardNumberField = ({prop, mode, requirement, serverError}: {
    prop: HalFormsInputProps['prop'];
    mode: 'new' | 'edit';
    requirement: SiRequirement;
    serverError?: string;
}): ReactElement => {
    const [field, meta] = useField<string>(prop.name);
    const {values} = useFormikContext<{ wantsToRentSi?: boolean }>();
    const renting = Boolean(values.wantsToRentSi);
    const error = serverError ?? (meta.touched ? siCardDisplayError(prop, field.value, requirement, renting) : undefined);
    const showRequiredMarker = requirement === 'required' || (requirement === 'unlessRenting' && !renting);
    const helperText = mode === 'new'
        ? labels.events.registrationModal.siChipHelperPrefilled
        : labels.events.registrationModal.siChipHelper;

    return (
        <FieldWrapper
            id="event-registration-si-chip"
            label={labels.events.registrationModal.siChip}
            required={showRequiredMarker}
            error={error}
            helpText={helperText}
        >
            <CreditCard aria-hidden="true" className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-text-muted"/>
            <input
                id="event-registration-si-chip"
                type="text"
                inputMode="numeric"
                {...field}
                value={field.value ?? ''}
                className={clsx(controlClasses, controlSizeClasses.default, 'num !pl-9', error && invalidControlClasses)}
            />
        </FieldWrapper>
    );
};

const CategoryField = ({prop, serverError}: {
    prop: HalFormsInputProps['prop'];
    serverError?: string;
}): ReactElement => {
    const [field, meta] = useField<string>(prop.name);
    const {options, isLoading} = useHalFormOptions(prop.options);
    const clientError = prop.required && !field.value ? labels.events.registrationModal.categoryRequired : undefined;
    const error = serverError ?? (meta.touched ? clientError : undefined);

    return (
        <FieldWrapper
            id="event-registration-category"
            label={labels.events.registrationModal.category}
            required={prop.required}
            error={error}
        >
            <select
                id="event-registration-category"
                {...field}
                value={field.value ?? ''}
                disabled={isLoading}
                className={clsx(controlClasses, controlSizeClasses.default, error && invalidControlClasses)}
            >
                <option value="">{labels.events.registrationModal.selectCategoryPlaceholder}</option>
                {options.map(option => (
                    <option key={option.value} value={option.value}>{option.label}</option>
                ))}
            </select>
        </FieldWrapper>
    );
};

const RentSiCheckbox = ({prop}: {prop: HalFormsInputProps['prop']}): ReactElement => {
    const [field, , helpers] = useField({name: prop.name});
    const checked = Boolean(field.value);

    return (
        <label htmlFor={`event-registration-${prop.name}`} className="flex cursor-pointer items-center gap-2.5">
            <input
                id={`event-registration-${prop.name}`}
                type="checkbox"
                className={clsx(checkboxClasses, 'rounded-sm')}
                name={field.name}
                checked={checked}
                onChange={event => helpers.setValue(event.target.checked)}
                onBlur={field.onBlur}
                aria-label={labels.events.registrationModal.rentSi}
            />
            <span className="text-sm text-text">{labels.events.registrationModal.rentSi}</span>
        </label>
    );
};

const SHARED_SERVICE_LABELS: Record<string, string> = {
    transportChoice: labels.fields.transportChoice,
    accommodationChoice: labels.fields.accommodationChoice,
};

const SharedServiceCheckbox = ({prop}: {prop: HalFormsInputProps['prop']}): ReactElement => {
    const [field, , helpers] = useField({name: prop.name});
    const label = SHARED_SERVICE_LABELS[prop.name];
    const isTransportChoice = prop.name === 'transportChoice';
    const checked = isTransportChoice ? wantsTransport(field.value) : wantsAccommodation(field.value);
    const toValue = (isChecked: boolean) =>
        isTransportChoice
            ? ((isChecked ? WANTS_TRANSPORT : 'NONE') satisfies TransportChoice)
            : ((isChecked ? WANTS_ACCOMMODATION : 'NONE') satisfies AccommodationChoice);

    return (
        <label htmlFor={`event-registration-${prop.name}`} className="flex cursor-pointer items-center gap-2.5">
            <input
                id={`event-registration-${prop.name}`}
                type="checkbox"
                className={clsx(checkboxClasses, 'rounded-sm')}
                name={field.name}
                checked={checked}
                onChange={event => helpers.setValue(toValue(event.target.checked))}
                onBlur={field.onBlur}
                aria-label={label}
            />
            <span className="text-sm text-text">{label}</span>
        </label>
    );
};

const TransportChoiceRadios = ({prop, serverErrors}: {
    prop: HalFormsInputProps['prop'];
    serverErrors: Record<string, string>;
}): ReactElement => {
    const [field, , helpers] = useField<string>(prop.name);
    const [seatsField, seatsMeta, seatsHelpers] = useField<number | ''>('offeredCarSeats');
    const {options} = useHalFormOptions(prop.options, prop);
    const offersCarOffered = options.some(option => option.value === OFFERS_CAR);
    const seatsInvalid = !(Number(seatsField.value) >= 1);
    const seatsError = serverErrors.offeredCarSeats
        ?? (seatsMeta.touched && seatsInvalid ? labels.events.registrationModal.offeredCarSeatsRequired : undefined);
    const choiceError = serverErrors[prop.name];

    if (field.value === OFFERS_CAR && !offersCarOffered) {
        return (
            <div className="flex items-center gap-2.5 text-sm text-text">
                <Bus aria-hidden="true" className="h-[18px] w-[18px] text-text-muted"/>
                <span>{labels.events.registrationModal.offeredCarReadOnly}</span>
            </div>
        );
    }

    return (
        <fieldset className="flex flex-col gap-2">
            <legend className="mb-1.5 text-sm font-medium text-text">
                {labels.fields.transportMode}
            </legend>
            {options.map(option => (
                <label key={option.value} className="flex cursor-pointer items-center gap-2.5 text-sm text-text">
                    <input
                        type="radio"
                        className="h-4 w-4 border-border-strong bg-surface text-primary focus:ring-2 focus:ring-focus-ring"
                        name={prop.name}
                        value={option.value}
                        checked={field.value === String(option.value)}
                        onChange={() => {
                            helpers.setValue(String(option.value));
                            if (option.value !== OFFERS_CAR) seatsHelpers.setValue('');
                        }}
                    />
                    {option.label}
                </label>
            ))}
            {field.value === OFFERS_CAR && (
                <FieldWrapper id="event-registration-offeredCarSeats" label={labels.fields.offeredCarSeats} error={seatsError}>
                    <input
                        id="event-registration-offeredCarSeats"
                        type="number"
                        min={1}
                        {...seatsField}
                        value={seatsField.value ?? ''}
                        className={clsx(controlClasses, controlSizeClasses.default, 'num', seatsError && invalidControlClasses)}
                    />
                </FieldWrapper>
            )}
            {choiceError && <FieldError>{choiceError}</FieldError>}
        </fieldset>
    );
};

/**
 * Field factory for the event-registration dialog. Composes over klabisFieldsFactory,
 * overriding only the four registration properties with presentation the HAL-FORMS
 * template cannot express: an icon-prefixed SI input with a localized format message,
 * a category select whose "required" message is domain-specific, and the shared-service
 * checkboxes with per-offer icons. Server field-validation errors are threaded through
 * `serverFieldErrors` so a rejected submit lands on the right field. Submission itself
 * stays gated by the engine's Yup schema (built from the template's required/regex).
 */
export const createRegistrationFieldsFactory = (
    {mode, siRequirement, transportMode, serverFieldErrors}: RegistrationFactoryOptions
): HalFormFieldFactory => (fieldType, conf) => {
    switch (conf.prop.name) {
        case 'siCardNumber':
            return <SiCardNumberField prop={conf.prop} mode={mode} requirement={siRequirement} serverError={serverFieldErrors[conf.prop.name]}/>;
        case 'categoryId':
            return <CategoryField prop={conf.prop} serverError={serverFieldErrors[conf.prop.name]}/>;
        case 'wantsToRentSi':
            return <RentSiCheckbox prop={conf.prop}/>;
        case 'transportChoice':
            return transportModeAllowsCars(transportMode)
                ? <TransportChoiceRadios prop={conf.prop} serverErrors={serverFieldErrors}/>
                : <SharedServiceCheckbox prop={conf.prop}/>;
        case 'accommodationChoice':
            return <SharedServiceCheckbox prop={conf.prop}/>;
        default:
            return klabisFieldsFactory(fieldType, conf);
    }
};
