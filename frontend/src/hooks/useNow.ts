import {useContext} from 'react';
import type {GetTimeTravelResource} from '../api';
import {ApplicationTimeOffsetContext} from '../contexts/applicationTimeContext';
import {getTodayIso} from '../utils/dateUtils';
import {useAuthorizedQuery} from './useAuthorizedFetch';
import {useRootLinkHref} from './useRootNavigation';

export const TIME_TRAVEL_REFRESH_MS = 60_000;

export function useTimeTravelResource() {
    const {data: href} = useRootLinkHref('timeTravel');
    const query = useAuthorizedQuery<GetTimeTravelResource>(href, {
        staleTime: TIME_TRAVEL_REFRESH_MS,
        refetchInterval: TIME_TRAVEL_REFRESH_MS,
    });
    return {href, ...query};
}

/** Current application time; the browser time when no ApplicationTimeProvider (or time travel) is present. */
export function useNow(): Date {
    return new Date(Date.now() + useContext(ApplicationTimeOffsetContext));
}

/** Today's date (YYYY-MM-DD) in application time; a stable string safe for hook dependencies. */
export function useTodayIso(): string {
    return getTodayIso(useNow());
}
