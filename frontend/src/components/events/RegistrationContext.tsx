import {Calendar, Hourglass, MapPin} from 'lucide-react';
import {labels} from '../../localization';
import type {RegistrationDialogData} from '../../hooks/useRegistrationDialogData';
import {useTodayIso} from '../../hooks/useNow';
import {formatDate, getRelevantDeadlineIndex} from '../../utils/dateUtils';

export function RegistrationContext({
    event,
}: {
    event: RegistrationDialogData['eventContext'];
}) {
    const todayIso = useTodayIso();
    const relevantDeadline = event?.deadlines && event.deadlines.length > 0
        ? event.deadlines[getRelevantDeadlineIndex(event.deadlines, todayIso)]
        : undefined;

    return (
        <div className="flex flex-col gap-2.5">
            {event?.name && (
                <p className="text-base font-bold text-text">{event.name}</p>
            )}
            {(event?.eventDate || event?.location) && (
                <div className="flex flex-wrap items-center gap-[18px]">
                    {event?.eventDate && (
                        <span className="flex items-center gap-1.5">
                            <Calendar className="h-3.5 w-3.5 text-primary"/>
                            <span className="text-[13px] text-text-muted">{formatDate(event.eventDate)}</span>
                        </span>
                    )}
                    {event?.location && (
                        <span className="flex items-center gap-1.5">
                            <MapPin className="h-3.5 w-3.5 text-primary"/>
                            <span className="text-[13px] text-text-muted">{event.location}</span>
                        </span>
                    )}
                </div>
            )}
            {relevantDeadline && (
                <span
                    data-testid="registration-deadline-chip"
                    className="inline-flex items-center gap-2 self-start rounded-md bg-warning-subtle px-3 py-1.5"
                >
                    <Hourglass className="h-3.5 w-3.5 text-warning"/>
                    <span className="text-xs font-semibold text-warning">
                        {labels.events.registrationModal.deadlinePrefix(formatDate(relevantDeadline))}
                    </span>
                </span>
            )}
        </div>
    );
}
