export interface CalendarItem {
    id: string;
    name: string;
    description: string | null;
    startDate: string;
    endDate: string;
    eventId: string | null;
    tags?: {id?: string; name?: string}[];
    _links: {
        event?: { href: string };
        self: { href: string };
    };
}
