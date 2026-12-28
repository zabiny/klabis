import clsx from 'clsx';
import type {CalendarItem} from './calendarItem.ts';
import {labels} from '../../localization';
import {useMediaQuery} from '../../hooks/useMediaQuery';

interface CalendarMonthGridProps {
    year: number;
    /** Zero based, as in Date */
    month: number;
    todayDay: number | null;
    items: CalendarItem[];
    onItemClick: (item: CalendarItem) => void;
}

const weekdayShort = new Intl.DateTimeFormat('cs-CZ', {weekday: 'short'});

const CalendarItemChip = ({item, onClick}: {item: CalendarItem; onClick: (item: CalendarItem) => void}) => (
    <button
        type="button"
        onClick={() => onClick(item)}
        className="block w-full rounded-sm bg-primary-subtle px-1.5 py-0.5 text-left text-xs leading-4 text-primary-subtle-text transition hover:brightness-95 focus-visible:outline focus-visible:outline-2 focus-visible:outline-focus-ring"
    >
        <div className="truncate" title={item.description ? `${item.name}\n${item.description}` : item.name}>
            {item.name}
        </div>
        {item.tags && item.tags.length > 0 && (
            <div data-testid="calendar-item-tags" className="mt-0.5 break-words">
                {item.tags.map(tag => tag.name).join(', ')}
            </div>
        )}
    </button>
);

const DayNumber = ({isToday, children}: {isToday: boolean; children: React.ReactNode}) => (
    <div
        aria-current={isToday ? 'date' : undefined}
        className={clsx('num text-[13px] font-semibold', isToday ? 'rounded-full bg-primary px-2 text-on-primary' : 'text-text')}
    >
        {children}
    </div>
);

export const CalendarMonthGrid = ({year, month, todayDay, items, onItemClick}: CalendarMonthGridProps) => {
    const isMobile = useMediaQuery('(max-width: 639px)');
    const daysInMonth = new Date(year, month + 1, 0).getDate();
    const days = Array.from({length: daysInMonth}, (_, index) => index + 1);

    const getItemsForDay = (day: number): CalendarItem[] => {
        const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
        return items.filter(item => {
            const startDate = new Date(item.startDate);
            const endDate = new Date(item.endDate);
            const currentDay = new Date(dateStr);
            return currentDay >= startDate && currentDay <= endDate;
        });
    };

    const renderItems = (day: number) => getItemsForDay(day).map((item, index) => (
        <CalendarItemChip key={index} item={item} onClick={onItemClick}/>
    ));

    if (isMobile) {
        return (
            <ul className="m-0 list-none space-y-0 divide-y divide-border overflow-hidden rounded-lg border border-border bg-surface shadow-sm">
                {days.map((day) => (
                    <li key={day} className={clsx('flex items-start gap-3 px-3 py-1.5', day === todayDay && 'bg-surface-hover')}>
                        <div className="w-12 flex-none">
                            <DayNumber isToday={day === todayDay}>
                                {weekdayShort.format(new Date(year, month, day))} {day}.
                            </DayNumber>
                        </div>
                        <div className="flex min-w-0 flex-1 flex-col gap-1">{renderItems(day)}</div>
                    </li>
                ))}
            </ul>
        );
    }

    // Monday = 0
    const leading = (new Date(year, month, 1).getDay() + 6) % 7;
    const trailing = (7 - (leading + daysInMonth) % 7) % 7;
    const cells: (number | null)[] = [...Array(leading).fill(null), ...days, ...Array(trailing).fill(null)];

    return (
        <div className="overflow-hidden rounded-lg border border-border bg-surface shadow-sm">
            <div className="grid grid-cols-7 gap-px bg-border">
                {labels.ui.weekdays.map((weekday) => (
                    <div key={weekday} className="truncate bg-surface-sunken p-2 text-xs font-semibold uppercase tracking-wide text-text-muted">
                        {weekday}
                    </div>
                ))}
                {cells.map((day, index) => (
                    <div key={index} className={clsx('flex min-h-[104px] min-w-0 flex-col items-start gap-1 p-1.5', day === null ? 'bg-surface-sunken' : 'bg-surface')}>
                        {day !== null && (
                            <>
                                <DayNumber isToday={day === todayDay}>{day}</DayNumber>
                                <div className="flex w-full flex-col gap-1">{renderItems(day)}</div>
                            </>
                        )}
                    </div>
                ))}
            </div>
        </div>
    );
};
