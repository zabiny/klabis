import {useEffect, useState} from 'react';
import type {HalRouteContextValue} from '../contexts/halRouteContext';

/** Data loaded this recently are taken as current. */
const JUST_LOADED_MS = 2000;

/**
 * Makes an edit form start from the current data of the route. Decided once, on mount: an opened
 * form stays, whatever is fetched later. A failed fetch ends the waiting as well.
 *
 * @param route - the route whose data the form edits; null when there is nothing to wait for
 * @returns true until the current data have arrived
 */
export function useCurrentRouteData(route: HalRouteContextValue | null): boolean {
    const [openedWith] = useState(() => route?.dataUpdatedAt);
    const [isRequired, setIsRequired] = useState(() => route !== null
        && (route.isFetching === true
            || (route.dataUpdatedAt !== undefined && Date.now() - route.dataUpdatedAt > JUST_LOADED_MS)));

    const isArrived = route !== null && !route.isFetching
        && (route.dataUpdatedAt !== openedWith || route.error !== null);
    if (isRequired && isArrived) setIsRequired(false);

    useEffect(() => {
        if (isRequired) void route?.refetch({cancelRefetch: false});
        // eslint-disable-next-line react-hooks/exhaustive-deps -- only the fetch of the opening
    }, []);

    return isRequired && !isArrived;
}
