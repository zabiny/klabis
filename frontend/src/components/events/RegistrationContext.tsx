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
                <p className="text-base font-bold text-text-primary">{event.name}</p>
            )}
            {(event?.eventDate || event?.location) && (
                <div className="flex flex-wrap items-center gap-[18px]">
                    {event?.eventDate && (
                        <span className="flex items-center gap-1.5">
                            <Calendar className="h-3.5 w-3.5 text-primary"/>
                            <span className="text-[13px] text-text-secondary">{formatDate(event.eventDate)}</span>
                        </span>
                    )}
                    {event?.location && (
                        <span className="flex items-center gap-1.5">
                            <MapPin className="h-3.5 w-3.5 text-primary"/>
                            <span className="text-[13px] text-text-secondary">{event.location}</span>
                        </span>
                    )}
                </div>
            )}
            {relevantDeadline && (
                <span
                    data-testid="registration-deadline-chip"
                    className="inline-flex items-center gap-2 self-start rounded-md border border-orange-200 bg-orange-50 px-3 py-1.5"
                >
                    <Hourglass className="h-3.5 w-3.5 text-amber-600"/>
                    <span className="text-xs font-semibold text-amber-800">
                        {labels.events.registrationModal.deadlinePrefix(formatDate(relevantDeadline))}
                    </span>
                </span>
            )}
        </div>
    );
}
