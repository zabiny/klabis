import {useEffect, useState} from 'react';
import type {GetTimeTravelResource} from '../api';
import {useAuthorizedQuery} from './useAuthorizedFetch';
import {useRootLinkHref} from './useRootNavigation';

export const TIME_TRAVEL_STALE_MS = 60_000;

export function useTimeTravelResource() {
    const {data: href} = useRootLinkHref('timeTravel');
    const query = useAuthorizedQuery<GetTimeTravelResource>(href, {staleTime: TIME_TRAVEL_STALE_MS});
    return {href, ...query};
}

interface UseNowOptions {
    /** Re-render every tickMs milliseconds; omit for components that only read "today" once per render. */
    tickMs?: number;
}

/**
 * Current application time. Without the `timeTravel` root link it is the browser time and nothing is fetched;
 * with it, the time-travel resource is the source of truth and its receive moment anchors the browser clock.
 */
export function useNow({tickMs}: UseNowOptions = {}): Date {
    const {data, dataUpdatedAt} = useTimeTravelResource();
    const [, setTick] = useState(0);

    useEffect(() => {
        if (!tickMs) return;
        const id = setInterval(() => setTick(tick => tick + 1), tickMs);
        return () => clearInterval(id);
    }, [tickMs]);

    const applicationTime = data?.applicationTime ? new Date(data.applicationTime).getTime() : NaN;
    if (Number.isNaN(applicationTime)) {
        return new Date();
    }
    return new Date(Date.now() + (applicationTime - dataUpdatedAt));
}
