import {type ReactElement, useEffect, useState} from 'react';
import {halResource} from '../../api/halResource';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useNow, useTimeTravelResource} from '../../hooks/useNow';
import {formatDateTime} from '../../utils/dateUtils';
import {labels} from '../../localization';
import {Button, Modal} from '../UI';

const CLOCK_TICK_MS = 30_000;

const TickingClock = ({highlighted}: {highlighted: boolean}): ReactElement => {
    const [, setTick] = useState(0);
    useEffect(() => {
        const id = setInterval(() => setTick(tick => tick + 1), CLOCK_TICK_MS);
        return () => clearInterval(id);
    }, []);

    return (
        <span className={`num whitespace-nowrap text-[13px] font-medium ${highlighted
            ? 'rounded-full bg-warning-subtle px-2.5 py-0.5 text-warning'
            : 'text-text-muted'}`}>
            {formatDateTime(useNow().toISOString())}
        </span>
    );
};

export const TimeTravelIndicator = (): ReactElement | null => {
    const {href, data} = useTimeTravelResource();
    const {mutate, isPending} = useAuthorizedMutation({method: 'POST'});
    const [confirmingReset, setConfirmingReset] = useState(false);

    if (!href || !data) return null;

    const advance = halResource(data).template('advanceTime');
    const advanceHref = advance?.href;
    const reset = halResource(data).template('resetTime');
    const resetHref = reset?.href;
    const active = data.active === true;

    if (!advance && !active) return null;

    const confirmReset = () => {
        if (!resetHref) return;
        mutate({url: resetHref}, {onSettled: () => setConfirmingReset(false)});
    };

    return (
        <div className="flex items-center gap-2">
            {resetHref && (
                <Button variant="secondary" size="sm" onClick={() => setConfirmingReset(true)} disabled={isPending}>
                    {reset?.label}
                </Button>
            )}
            <TickingClock highlighted={active}/>
            {advanceHref && (
                <Button variant="secondary" size="sm" onClick={() => mutate({url: advanceHref})} disabled={isPending}>
                    {advance?.label}
                </Button>
            )}
            <Modal
                isOpen={confirmingReset}
                onClose={() => setConfirmingReset(false)}
                title={labels.timeTravel.resetTitle}
                size="sm"
                footer={
                    <div className="flex justify-end gap-2">
                        <Button variant="secondary" onClick={() => setConfirmingReset(false)} disabled={isPending}>
                            {labels.buttons.cancel}
                        </Button>
                        <Button variant="danger" onClick={confirmReset} disabled={isPending}>
                            {labels.timeTravel.resetConfirmButton}
                        </Button>
                    </div>
                }
            >
                <p>{labels.timeTravel.resetConfirm}</p>
            </Modal>
        </div>
    );
};
