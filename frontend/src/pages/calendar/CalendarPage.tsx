import {useMemo, useState} from 'react';
import {useNavigate, useSearchParams} from 'react-router-dom';
import {Button, FilterCheckbox, Modal, Spinner} from '../../components/UI';
import {useNow} from '../../hooks/useNow.ts';
import {embeddedItems} from '../../hooks/useHalCollection.ts';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {parseHalHref, serializeHalHref, toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath';
import type {HalResourceLinks, HalResponse} from '../../api';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {CalendarFeedSection} from './CalendarFeedSection.tsx';

interface CalendarItem {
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

const SECTIONS = [
    {param: 'mySchedule', label: labels.ui.mySchedule},
    {param: 'myGroups', label: labels.ui.myGroups},
    {param: 'otherItems', label: labels.ui.otherItems},
] as const;

type SectionParam = typeof SECTIONS[number]['param'];

/**
 * CalendarPage - Display calendar with month view and calendar items
 * Shows all calendar items on their respective dates
 */
const CalendarPageContent = ({resourceData}: {resourceData: HalResponse}) => {
    const navigate = useNavigate();
    const [searchParams, setSearchParams] = useSearchParams();

    const [feedOpen, setFeedOpen] = useState(false);
    const icalTokenHref = resourceData._links?.['ical-token'] ? toHref(resourceData._links['ical-token']) : null;

    const setSectionFlag = (param: SectionParam, checked: boolean) => {
        setSearchParams((prev) => {
            const params = new URLSearchParams(prev);
            params.set(param, String(checked));
            return params;
        });
    };

    const now = useNow();
    const explicitDate = useMemo(() => {
        // Primary: use startDate from self link (reflects actual fetched month)
        if (resourceData._links?.self) {
            const selfHref = toHref(resourceData._links.self);
            const url = new URL(selfHref, 'https://placeholder');
            const startDate = url.searchParams.get('startDate');
            if (startDate) {
                const parts = startDate.split('-');
                if (parts.length === 3) {
                    const year = parseInt(parts[0], 10);
                    const month = parseInt(parts[1], 10);
                    if (!isNaN(year) && !isNaN(month) && month >= 1 && month <= 12) {
                        return new Date(year, month - 1, 1);
                    }
                }
            }
        }
        // Fallback: referenceDate URL param or today
        const referenceDate = searchParams.get('referenceDate');
        if (referenceDate) {
            const parts = referenceDate.split('-');
            if (parts.length === 3) {
                const year = parseInt(parts[0], 10);
                const month = parseInt(parts[1], 10);
                const day = parseInt(parts[2], 10);
                if (!isNaN(year) && !isNaN(month) && !isNaN(day) &&
                    month >= 1 && month <= 12 && day >= 1 && day <= 31) {
                    const parsed = new Date(year, month - 1, day);
                    if (parsed.getMonth() === month - 1) {
                        return parsed;
                    }
                }
            }
        }
        return undefined;
    }, [resourceData, searchParams]);
    const currentDate = explicitDate ?? now;

    const calendarItems = embeddedItems<CalendarItem>(resourceData);

    // Calculate month properties
    const year = currentDate.getFullYear();
    const month = currentDate.getMonth();
    const todayDay = (now.getFullYear() === year && now.getMonth() === month) ? now.getDate() : null;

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

    const goToMonth = (link: HalResourceLinks | undefined) => {
        if (!link) return;
        // The link may stem from the data shown before the latest toggle, so the URL alone decides the flags.
        const url = parseHalHref(toRoutePath(toHref(link)));
        SECTIONS.forEach(({param}) => {
            const flag = searchParams.get(param);
            if (flag === null) url.searchParams.delete(param);
            else url.searchParams.set(param, flag);
        });
        navigate(serializeHalHref(url));
    };

    const handlePrevMonth = () => goToMonth(resourceData._links?.prev);

    const handleNextMonth = () => goToMonth(resourceData._links?.next);

    const handleItemClick = (item: CalendarItem) => {
        // Prefer event link if available, otherwise navigate to calendar-item details
        const href = item._links.event?.href || item._links.self.href;
        const itemPath = toRoutePath(href);
        navigate(itemPath);
    };

    // Helper function to check if a calendar item falls on a specific day
    const getItemsForDay = (day: number): CalendarItem[] => {
        const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
        return calendarItems.filter(item => {
            const startDate = new Date(item.startDate);
            const endDate = new Date(item.endDate);
            const currentDay = new Date(dateStr);
            return currentDay >= startDate && currentDay <= endDate;
        });
    };

    // Weekday headers (Czech)
    const weekdayHeaders = ['Pondělí', 'Úterý', 'Středa', 'Čtvrtek', 'Pátek', 'Sobota', 'Neděle'];

    const monthName = new Intl.DateTimeFormat('cs-CZ', {month: 'long', year: 'numeric'}).format(
        new Date(year, month)
    );

    return (
        <div className="flex flex-col gap-8">
            {/* Header */}
            <div className="flex items-center justify-between">
                <div className="flex items-center gap-4">
                    <Button
                        variant="secondary"
                        size="sm"
                        onClick={handlePrevMonth}
                        disabled={!resourceData._links?.prev}
                        aria-label={labels.ui.prevMonth}
                    >
                        ←
                    </Button>
                    <div>
                        <h1 className="text-4xl font-bold text-text-primary mb-2 capitalize">
                            {monthName}
                        </h1>
                        <p className="text-lg text-text-secondary">
                            {labels.ui.calendarSubtitle}
                        </p>
                    </div>
                    <Button
                        variant="secondary"
                        size="sm"
                        onClick={handleNextMonth}
                        disabled={!resourceData._links?.next}
                        aria-label={labels.ui.nextMonth}
                    >
                        →
                    </Button>
                </div>
                <div className="flex items-center gap-3">
                    {SECTIONS.map(({param, label}) => (
                        <FilterCheckbox
                            key={param}
                            label={label}
                            checked={searchParams.get(param) !== 'false'}
                            onChange={(checked) => setSectionFlag(param, checked)}
                        />
                    ))}
                    {icalTokenHref && (
                        <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => setFeedOpen(true)}
                        >
                            {labels.calendarFeed.button}
                        </Button>
                    )}
                    <HalFormButton name="createCalendarItem" modal={true} label={labels.templates.createCalendarItem}/>
                </div>
            </div>

            {icalTokenHref && (
                <Modal
                    isOpen={feedOpen}
                    onClose={() => setFeedOpen(false)}
                    title={labels.calendarFeed.dialogTitle}
                    size="lg"
                >
                    <CalendarFeedSection icalTokenHref={icalTokenHref}/>
                </Modal>
            )}

            {/* Calendar */}
            <div className="bg-surface-raised rounded-md border border-border shadow-sm p-6">
                {/* Weekday Headers */}
                <div className="grid grid-cols-7 gap-2 mb-4">
                    {weekdayHeaders.map((day) => (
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
                                                onClick={() => handleItemClick(item)}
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
        </div>
    );
};

const CalendarPage = () => (
    <HalPageGate
        loading={
            <div className="flex justify-center items-center gap-2 h-96 text-text-secondary">
                <Spinner/>
                {labels.ui.loading}
            </div>
        }
    >
        {(resourceData) => <CalendarPageContent resourceData={resourceData}/>}
    </HalPageGate>
);

export default CalendarPage;
