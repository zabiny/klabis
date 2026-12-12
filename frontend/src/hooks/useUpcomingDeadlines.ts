import {useCallback} from 'react';
import type {Link} from '../api';
import {asLinkArray, selfHref} from '../api/hateoas';
import {useHalCollection} from './useHalCollection';
import type {EventSummaryRow} from './eventSummaryRow';
import {getTodayIso} from '../utils/dateUtils';
import {useNow} from './useNow';

export interface UpcomingDeadlineItem {
    selfHref: string;
    name: string;
    eventDate: string;
    deadline: string;
    newRegistration: Link | undefined;
}

export interface UseUpcomingDeadlinesResult {
    items: UpcomingDeadlineItem[];
    totalElements: number;
    refetch: () => void;
}

function pickNextRelevantDeadline(deadlines: string[] | undefined, today: string): string {
    if (!deadlines || deadlines.length === 0) return '';
    return deadlines.find(d => d >= today) ?? deadlines[deadlines.length - 1];
}

const toUpcomingDeadlineItems = (events: EventSummaryRow[], today: string): UpcomingDeadlineItem[] =>
    events.flatMap(e => {
        const href = selfHref(e);
        if (href === undefined) return [];
        return [{
            selfHref: href,
            name: e.name ?? '',
            eventDate: e.eventDate ?? '',
            deadline: pickNextRelevantDeadline(e.deadlines, today),
            newRegistration: asLinkArray(e._links?.newRegistration)[0],
        }];
    });

export function useUpcomingDeadlines(href: string | undefined): UseUpcomingDeadlinesResult {
    const today = getTodayIso(useNow());
    const select = useCallback((events: EventSummaryRow[]) => toUpcomingDeadlineItems(events, today), [today]);
    const {items, pageMetadata, refetch} = useHalCollection<EventSummaryRow, UpcomingDeadlineItem>(href, {
        select,
    });

    return {items, totalElements: pageMetadata?.totalElements ?? 0, refetch};
}
