import {useState} from 'react';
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
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {CalendarFeedSection} from './CalendarFeedSection.tsx';
import {CalendarMonthGrid} from './CalendarMonthGrid.tsx';
import {parseDate, parseMonthStart} from './calendarDate.ts';
import type {CalendarItem} from './calendarItem.ts';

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
    usePageTitle(labels.nav.calendar);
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
    // The self link reflects the month actually fetched, the referenceDate parameter is only a fallback
    const selfLink = resourceData._links?.self;
    const explicitDate = (selfLink && parseMonthStart(parseHalHref(toHref(selfLink)).searchParams.get('startDate')))
        ?? parseDate(searchParams.get('referenceDate'));
    const currentDate = explicitDate ?? now;

    const calendarItems = embeddedItems<CalendarItem>(resourceData);

    // Calculate month properties
    const year = currentDate.getFullYear();
    const month = currentDate.getMonth();
    const todayDay = (now.getFullYear() === year && now.getMonth() === month) ? now.getDate() : null;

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

    const monthName = new Intl.DateTimeFormat('cs-CZ', {month: 'long', year: 'numeric'}).format(
        new Date(year, month)
    );

    return (
        <div className="flex flex-col gap-4">
            <div className="flex flex-col gap-3 sm:flex-row sm:flex-wrap sm:items-center sm:justify-between">
                <div className="flex items-center justify-between gap-4 sm:justify-start">
                    <Button
                        variant="secondary"
                        size="sm"
                        onClick={handlePrevMonth}
                        disabled={!resourceData._links?.prev}
                        aria-label={labels.ui.prevMonth}
                    >
                        ←
                    </Button>
                    <div className="text-center sm:text-left">
                        <h1 className="text-2xl lg:text-[28px] font-bold leading-tight text-text first-letter:uppercase">
                            {monthName}
                        </h1>
                        <div className="hidden text-sm text-text-muted sm:block">
                            {labels.ui.calendarSubtitle}
                        </div>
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
                <div className="flex flex-wrap items-center gap-3">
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

            <div className="flex flex-wrap items-center gap-x-5 gap-y-2 rounded-lg border border-border bg-surface px-4 py-3 shadow-sm">
                {SECTIONS.map(({param, label}) => (
                    <FilterCheckbox
                        key={param}
                        label={label}
                        checked={searchParams.get(param) !== 'false'}
                        onChange={(checked) => setSectionFlag(param, checked)}
                    />
                ))}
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

            <CalendarMonthGrid
                year={year}
                month={month}
                todayDay={todayDay}
                items={calendarItems}
                onItemClick={handleItemClick}
            />
        </div>
    );
};

const CalendarPage = () => (
    <HalPageGate
        loading={
            <div className="flex justify-center items-center gap-2 h-96 text-text-muted">
                <Spinner/>
                {labels.ui.loading}
            </div>
        }
    >
        {(resourceData) => <CalendarPageContent resourceData={resourceData}/>}
    </HalPageGate>
);

export default CalendarPage;
