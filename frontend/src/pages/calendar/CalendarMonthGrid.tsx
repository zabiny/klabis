import type {CalendarItem} from './calendarItem.ts';

const WEEKDAY_HEADERS = ['Pondělí', 'Úterý', 'Středa', 'Čtvrtek', 'Pátek', 'Sobota', 'Neděle'];

interface CalendarMonthGridProps {
    year: number;
    /** Zero based, as in Date */
    month: number;
    todayDay: number | null;
    items: CalendarItem[];
    onItemClick: (item: CalendarItem) => void;
}

export const CalendarMonthGrid = ({year, month, todayDay, items, onItemClick}: CalendarMonthGridProps) => {
    // First day of the month and total days in month
    const firstDayOfMonth = new Date(year, month, 1);
    const lastDayOfMonth = new Date(year, month + 1, 0);
    const daysInMonth = lastDayOfMonth.getDate();
    const startingDayOfWeek = firstDayOfMonth.getDay();

    // Create array of day objects for the calendar grid
    const calendarDays = [];
    const weekdayOffset = startingDayOfWeek === 0 ? 6 : startingDayOfWeek - 1; // Monday = 0

    // Add empty cells for days before month starts
    for (let i = 0; i < weekdayOffset; i++) {
        calendarDays.push(null);
    }

    // Add days of the month
    for (let day = 1; day <= daysInMonth; day++) {
        calendarDays.push(day);
    }

    // Helper function to check if a calendar item falls on a specific day
    const getItemsForDay = (day: number): CalendarItem[] => {
        const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
        return items.filter(item => {
            const startDate = new Date(item.startDate);
            const endDate = new Date(item.endDate);
            const currentDay = new Date(dateStr);
            return currentDay >= startDate && currentDay <= endDate;
        });
    };

    return (
        <div className="bg-surface-raised rounded-md border border-border shadow-sm p-6">
            {/* Weekday Headers */}
            <div className="grid grid-cols-7 gap-2 mb-4">
                {WEEKDAY_HEADERS.map((day) => (
                    <div
                        key={day}
                        className="text-center font-semibold text-text-primary py-2 border-b border-border"
                    >
                        {day}
                    </div>
                ))}
            </div>

            {/* Calendar Grid */}
            <div className="grid grid-cols-7 gap-2">
                {calendarDays.map((day, index) => (
                    <div
                        key={index}
                        className={`
                            min-h-24 p-2 rounded-md border
                            ${day === null ? 'bg-surface-base border-border' : ''}
                            ${day !== null ? 'bg-surface-raised border-border' : ''}
                            ${day === todayDay ? 'ring-2 ring-primary ring-opacity-50 border-primary' : ''}
                        `}
                    >
                        {day && (
                            <>
                                <div
                                    className={`
                                        font-semibold mb-1 inline-block px-2 py-1 rounded
                                        ${day === todayDay ? 'bg-primary text-white' : 'text-text-primary'}
                                    `}
                                >
                                    {day}
                                </div>

                                {/* Calendar Items for this day */}
                                <div className="space-y-1 mt-2">
                                    {getItemsForDay(day).map((item, itemIndex) => (
                                        <div
                                            key={itemIndex}
                                            onClick={() => onItemClick(item)}
                                            className="text-xs bg-accent/15 text-accent p-1 rounded cursor-pointer hover:bg-accent/25 transition-colors"
                                        >
                                            <div
                                                className="truncate"
                                                title={item.description ? `${item.name}\n${item.description}` : item.name}
                                            >
                                                {item.name}
                                            </div>
                                            {item.tags && item.tags.length > 0 && (
                                                <div data-testid="calendar-item-tags"
                                                     className="mt-0.5 break-words text-text-secondary">
                                                    {item.tags.map(tag => tag.name).join(', ')}
                                                </div>
                                            )}
                                        </div>
                                    ))}
                                </div>
                            </>
                        )}
                    </div>
                ))}
            </div>
        </div>
    );
};
