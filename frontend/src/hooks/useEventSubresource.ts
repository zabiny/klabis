import type {GetEventResource} from '../api';
import {toHref} from '../api/hateoas.ts';
import {useAuthorizedQuery} from './useAuthorizedFetch.ts';

export type EventSubresourceLink = 'transportList' | 'accommodation-list' | 'registeredList' | 'rollCall';

export interface EventSubresource {
    event: GetEventResource | undefined;
    url: string | undefined;
    isLoading: boolean;
    error: Error | null;
}

// Pages below an event have no API resource of their own route, so they start from the event and follow its link.
export const useEventSubresource = (eventId: string | undefined, linkName: EventSubresourceLink): EventSubresource => {
    const {data: event, isLoading, error} = useAuthorizedQuery<GetEventResource>(`/api/events/${eventId}`);
    const link = event?._links?.[linkName];

    return {event, url: link ? toHref(link) : undefined, isLoading, error};
};
