import {useCallback, useEffect, useRef} from 'react';
import {useQueryClient} from '@tanstack/react-query';
import {invalidateAuthorizedQueries} from './useAuthorizedFetch.ts';

/**
 * Reload after a refused save of a form, postponed until the form closes: the current data may no
 * longer allow the edit, and the form would disappear with its message and the typed values.
 * Returns the callback to call on the refusal.
 */
export function useReloadOnFormClose(): () => void {
    const queryClient = useQueryClient();
    const isFormOpen = useRef(true);
    const isReloadOwed = useRef(false);

    const reload = useCallback(() => {
        void invalidateAuthorizedQueries(queryClient).catch(() => undefined);
    }, [queryClient]);

    useEffect(() => {
        isFormOpen.current = true;
        return () => {
            isFormOpen.current = false;
            if (isReloadOwed.current) {
                isReloadOwed.current = false;
                reload();
            }
        };
    }, [reload]);

    return useCallback(() => {
        if (isFormOpen.current) {
            isReloadOwed.current = true;
        } else {
            reload();
        }
    }, [reload]);
}
