import {asLinkArray} from '../api/hateoas';
import {halResource} from '../api/halResource';
import {formatPersonName, hasPersonName} from '../components/members/formatPersonName';
import type {GetEventResource, GetRegistrationResource, HalFormsTemplate, Link} from '../api';
import {useAuthorizedQuery} from './useAuthorizedFetch';
import type {TransportMode} from '../utils/transportMode';

export type RegistrationDialogMode = 'new' | 'edit' | 'view';

export interface RegistrationDialogEventContext {
    name?: string;
    eventDate?: string;
    location?: string | null;
    deadlines?: string[];
    transportMode?: TransportMode;
    siUsage?: 'NOT_USED' | 'OPTIONAL' | 'REQUIRED';
}

export interface RegistrationDialogData {
    mode: RegistrationDialogMode | undefined;
    template: HalFormsTemplate | undefined;
    memberName: string;
    prefillData: GetRegistrationResource | undefined;
    eventContext: RegistrationDialogEventContext | undefined;
    isLoading: boolean;
    error: unknown;
}

const resolveMode = (
    registerForEvent: HalFormsTemplate | undefined,
    editRegistration: HalFormsTemplate | undefined,
    isExistingRegistration: boolean,
): RegistrationDialogMode | undefined => {
    if (registerForEvent) return 'new';
    if (editRegistration) return 'edit';
    return isExistingRegistration ? 'view' : undefined;
};

export const useRegistrationDialogData = (registration: Link | null): RegistrationDialogData => {
    const registrationQuery = useAuthorizedQuery<GetRegistrationResource>(registration?.href, {
        retry: false,
    });

    // The form initialises its values once, so it must not start from cached data which are being fetched again
    const isAwaitingFreshRegistration = registrationQuery.isFetching && !registrationQuery.isFetchedAfterMount;

    const eventHref = asLinkArray(registrationQuery.data?._links?.event)[0]?.href;

    const eventQuery = useAuthorizedQuery<GetEventResource>(eventHref, {
        retry: false,
    });

    const registrationData = registrationQuery.data;
    const registrationActions = halResource(registrationData);
    const registerForEvent = registrationActions.template('registerForEvent')?.template;
    const editRegistration = registrationActions.template('editRegistration')?.template;
    const template = registerForEvent ?? editRegistration;
    const mode = resolveMode(registerForEvent, editRegistration, registrationData?.registeredAt != null);

    const event = eventQuery.data;
    const eventContext: RegistrationDialogEventContext | undefined = event
        ? {
            name: event.name,
            eventDate: event.eventDate,
            location: event.location,
            deadlines: event.deadlines,
            transportMode: event.transportMode,
            siUsage: event.siUsage,
        }
        : undefined;

    return {
        mode,
        template,
        memberName: hasPersonName(registrationData) ? formatPersonName(registrationData) : '',
        prefillData: registrationData,
        eventContext,
        isLoading: registrationQuery.isLoading || isAwaitingFreshRegistration || (!!eventHref && eventQuery.isLoading),
        error: registrationQuery.error ?? eventQuery.error,
    };
};
