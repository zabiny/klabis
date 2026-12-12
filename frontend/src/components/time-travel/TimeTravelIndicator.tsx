import {type ReactElement, useEffect, useState} from 'react';
import {halResource} from '../../api/halResource';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useNow, useTimeTravelResource} from '../../hooks/useNow';
import {formatDateTime} from '../../utils/dateUtils';
import {Button} from '../UI';

const CLOCK_TICK_MS = 30_000;

const TickingClock = (): ReactElement => {
    const [, setTick] = useState(0);
    useEffect(() => {
        const id = setInterval(() => setTick(tick => tick + 1), CLOCK_TICK_MS);
        return () => clearInterval(id);
    }, []);

    return (
        <span className="text-sm font-medium text-amber-700 dark:text-amber-400 tabular-nums">
            {formatDateTime(useNow().toISOString())}
        </span>
    );
};

export const TimeTravelIndicator = (): ReactElement | null => {
    const {href, data} = useTimeTravelResource();
    const {mutate, isPending} = useAuthorizedMutation({method: 'POST'});

    if (!href || !data) return null;

    const advance = halResource(data).template('advanceTime');
    const advanceHref = advance?.href;

    return (
        <div className="flex items-center gap-2">
            <TickingClock/>
            {advanceHref && (
                <Button variant="secondary" size="sm" onClick={() => mutate({url: advanceHref})} disabled={isPending}>
                    {advance?.label}
                </Button>
            )}
        </div>
    );
};
