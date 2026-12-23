import {type ReactElement, useId} from 'react';
import type {components} from '../../api/klabisApi';
import {labels} from '../../localization';

type EventSyncEntry = components['schemas']['EventSyncEntry'];

const EventList = ({heading, events}: {heading: string; events: EventSyncEntry[]}): ReactElement | null => {
    const headingId = useId();
    if (events.length === 0) return null;

    return (
        <div className="flex flex-col gap-2">
            <p id={headingId} className="text-sm font-medium text-text-secondary">{heading}</p>
            <ul aria-labelledby={headingId} className="flex flex-col gap-1">
                {events.map(({eventId, name, error}) => (
                    <li key={eventId} className="text-sm">
                        <span className={`font-medium ${error ? 'text-red-600' : 'text-text-primary'}`}>{name}</span>
                        {error && <>: <span className="text-text-secondary">{error}</span></>}
                    </li>
                ))}
            </ul>
        </div>
    );
};

export const BulkSyncResultSummary = ({result}: {result: components['schemas']['BulkSyncResult'] | null}): ReactElement => {
    if (!result) return <p className="text-text-primary">{labels.bulkSync.noResult}</p>;

    return (
        <div className="flex flex-col gap-4">
            <p className="text-text-primary">
                {`${labels.bulkSync.successCount(result.successCount ?? 0)}, ${labels.bulkSync.failureCount(result.failureCount ?? 0)}`}
            </p>
            <EventList heading={labels.bulkSync.failuresHeading}
                       events={result.results?.filter(({status}) => status === 'FAILED') ?? []}/>
            <EventList heading={labels.bulkSync.awaitingDecisionHeading} events={result.awaitingDecision ?? []}/>
            <EventList heading={labels.bulkSync.stoppedByFailureHeading} events={result.stoppedByFailure ?? []}/>
        </div>
    );
};
