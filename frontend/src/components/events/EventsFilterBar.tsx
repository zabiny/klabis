import type {ReactElement} from 'react';
import {labels} from '../../localization';
import {FilterSelect, FulltextSearchInput, PillGroup} from '../UI';
import {useNow} from '../../hooks/useNow';
import {getYearRange, isCurrentYear, type TimeWindow} from './eventsFilterUtils';
import type {EventTypeCatalogItem} from '../../hooks/useEventTypes';

export type EventsFilterValue = {
    q: string;
    timeWindow: TimeWindow;
    registeredByMe: boolean;
    eventTypeIds: string[];
    selectedYear: number | null;
    coordinator: string;
    tag: string;
};

export type CoordinatorOption = {value: string; prompt: string};
export type TagOption = {value: string; prompt: string};

export interface EventsFilterBarProps {
    value: EventsFilterValue;
    onChange: (next: EventsFilterValue) => void;
    showRegisteredByMeToggle: boolean;
    eventTypes?: EventTypeCatalogItem[];
    coordinatorOptions?: CoordinatorOption[];
    tagOptions?: TagOption[];
}

const TIME_WINDOW_OPTIONS: { value: TimeWindow; label: string }[] = [
    { value: 'budouci', label: labels.eventsFilter.budouci },
    { value: 'probehle', label: labels.eventsFilter.probehle },
    { value: 'vse', label: labels.eventsFilter.vse },
];

const ALL_EVENT_TYPES = '';

export function EventsFilterBar({
    value,
    onChange,
    showRegisteredByMeToggle,
    eventTypes,
    coordinatorOptions,
    tagOptions,
}: EventsFilterBarProps): ReactElement {
    const now = useNow();
    const yearOptions = getYearRange(now);
    const eventTypeOptions = eventTypes
        ? [
              { value: ALL_EVENT_TYPES, label: labels.eventsFilter.eventTypeAll },
              ...eventTypes.map((et) => ({ value: et.id, label: et.name })),
          ]
        : [];

    const selectedEventType = value.eventTypeIds[0] ?? ALL_EVENT_TYPES;

    const timeWindowDisabled: TimeWindow[] =
        value.selectedYear !== null && !isCurrentYear(value.selectedYear, now)
            ? ['budouci', 'probehle']
            : [];

    const handleYearChange = (yearStr: string) => {
        if (yearStr === '') {
            onChange({ ...value, selectedYear: null });
        } else {
            const newYear = parseInt(yearStr, 10);
            const needsCoercion = !isCurrentYear(newYear, now) && value.timeWindow !== 'vse';
            onChange({
                ...value,
                selectedYear: newYear,
                timeWindow: needsCoercion ? 'vse' : value.timeWindow,
            });
        }
    };

    const handleTimeWindowChange = (timeWindow: TimeWindow) => {
        onChange({ ...value, timeWindow });
    };

    return (
        <div className="flex flex-wrap items-center gap-3 p-3 bg-surface-raised rounded-md border border-border">
            <FulltextSearchInput
                value={value.q}
                onChange={(q) => onChange({ ...value, q })}
                placeholder={labels.eventsFilter.searchPlaceholder}
                ariaLabel={labels.eventsFilter.search}
            />

            <PillGroup<TimeWindow>
                options={TIME_WINDOW_OPTIONS}
                selectedValue={value.timeWindow}
                onChange={handleTimeWindowChange}
                ariaLabel={labels.eventsFilter.timeWindowLabel}
                disabledValues={timeWindowDisabled}
                disabledTooltip={labels.eventsFilter.timeWindowDisabledTooltip}
            />

            <FilterSelect
                id="events-year-filter"
                label={labels.eventsFilter.eventsFilterYear}
                value={value.selectedYear ?? ''}
                onChange={handleYearChange}
            >
                <option value="">{labels.eventsFilter.noYear}</option>
                {yearOptions.map((y) => (
                    <option key={y} value={y}>{y}</option>
                ))}
            </FilterSelect>

            {coordinatorOptions && (
                <FilterSelect
                    id="events-coordinator-filter"
                    label={labels.eventsFilter.coordinator}
                    value={value.coordinator}
                    onChange={(coordinator) => onChange({ ...value, coordinator })}
                >
                    <option value="">{labels.eventsFilter.coordinatorAll}</option>
                    {coordinatorOptions.map((o) => (
                        <option key={o.value} value={o.value}>{o.prompt}</option>
                    ))}
                </FilterSelect>
            )}

            {tagOptions && (
                <FilterSelect
                    id="events-tag-filter"
                    label={labels.eventsFilter.tag}
                    value={value.tag}
                    onChange={(tag) => onChange({ ...value, tag })}
                >
                    <option value="">{labels.eventsFilter.tagAll}</option>
                    {tagOptions.map((o) => (
                        <option key={o.value} value={o.value}>{o.prompt}</option>
                    ))}
                </FilterSelect>
            )}

            {eventTypes && eventTypes.length > 0 && (
                <PillGroup<string>
                    options={eventTypeOptions}
                    selectedValue={selectedEventType}
                    onChange={(id) =>
                        onChange({
                            ...value,
                            eventTypeIds: id === ALL_EVENT_TYPES ? [] : [id],
                        })
                    }
                    ariaLabel={labels.eventsFilter.eventTypeFilter}
                />
            )}

            {showRegisteredByMeToggle && (
                <label className="inline-flex items-center gap-2 text-sm text-text-primary cursor-pointer select-none">
                    <input
                        type="checkbox"
                        checked={value.registeredByMe}
                        onChange={(e) => onChange({ ...value, registeredByMe: e.target.checked })}
                        aria-label={labels.eventsFilter.mojePřihlaskyLabel}
                        className="w-4 h-4 accent-primary"
                    />
                    {labels.eventsFilter.mojePřihlaskyLabel}
                </label>
            )}
        </div>
    );
}
