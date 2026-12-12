import type {ReactElement} from 'react';
import {useQueryClient} from '@tanstack/react-query';
import {halResource} from '../../api/halResource';
import {setAuthorizedQueryData, useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useNow, useTimeTravelResource} from '../../hooks/useNow';
import {formatDateTime} from '../../utils/dateUtils';
import {Button} from '../UI';

const CLOCK_TICK_MS = 30_000;

export const TimeTravelIndicator = (): ReactElement | null => {
    const {href, data} = useTimeTravelResource();
    const now = useNow({tickMs: CLOCK_TICK_MS});
    const queryClient = useQueryClient();
    const {mutate, isPending} = useAuthorizedMutation({method: 'POST'});

    if (!href || !data) return null;

    const advance = halResource(data).template('advanceTime');

    const handleAdvance = () => {
        if (!advance?.href) return;
        mutate({url: advance.href}, {
            onSuccess: ({data: response}) => {
                if (response) setAuthorizedQueryData(queryClient, href, response);
            },
        });
    };

    return (
        <div className="flex items-center gap-2">
            <span className="text-sm font-medium text-amber-700 dark:text-amber-400 tabular-nums">
                {formatDateTime(now.toISOString())}
            </span>
            {advance && (
                <Button variant="secondary" size="sm" onClick={handleAdvance} disabled={isPending}>
                    {advance.label}
                </Button>
            )}
        </div>
    );
};
