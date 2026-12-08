import {EVENT_DATE} from './eventsApi';
import type {ApiClient} from './fixtures';
import {embeddedList} from './halApi';

// Same day as the events of the scenarios, so one month page shows manual and event items together.
export const MANUAL_ITEM_DATE = EVENT_DATE;

const monthOf = (isoDate: string) => {
    const [year, month] = isoDate.split('-').map(Number);
    const last = new Date(year, month, 0).getDate();
    const first = `${year}-${String(month).padStart(2, '0')}-01`;
    return {startDate: first, endDate: `${year}-${String(month).padStart(2, '0')}-${String(last).padStart(2, '0')}`};
};

// Address of the calendar page showing the month of the given day.
export const calendarMonthAddress = (isoDate: string) => {
    const {startDate, endDate} = monthOf(isoDate);
    return `/calendar-items?startDate=${startDate}&endDate=${endDate}`;
};

export const createManualCalendarItem = async (admin: ApiClient, name: string, date = MANUAL_ITEM_DATE) => {
    const list = await admin.get('/api/calendar-items');
    const path = await admin.create(admin.templateTarget(list, 'createCalendarItem'), {name, description: 'E2E', startDate: date, endDate: date});
    return path.split('/').pop()!;
};

export const findCalendarItemId = async (client: ApiClient, name: string, isoDate: string) => {
    const {startDate, endDate} = monthOf(isoDate);
    const list = await client.get(`/api/calendar-items?startDate=${startDate}&endDate=${endDate}`);
    const found = embeddedList(list).find((item) => item.name === name);
    if (!found) throw new Error(`calendarApi: calendar item "${name}" not found around ${isoDate}`);
    return found.id as string;
};
