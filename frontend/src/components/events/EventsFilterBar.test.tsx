import '@testing-library/jest-dom';
import {useState} from 'react';
import {act, fireEvent, render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {EventsFilterBar, type EventsFilterBarProps, type EventsFilterValue} from './EventsFilterBar';
import {labels} from '../../localization';
import type {EventTypeCatalogItem} from '../../hooks/useEventTypes';

vi.mock('../../hooks/useNow', () => ({useNow: () => new Date()}));

const mockEventTypes: EventTypeCatalogItem[] = [
    { id: 'et-1', name: 'Klub', sortOrder: 1 },
    { id: 'et-2', name: 'Oblastní', sortOrder: 2, color: '#ff0000' },
];

const defaultValue: EventsFilterValue = {
    q: '',
    timeWindow: 'budouci',
    registeredByMe: false,
    eventTypeIds: [],
    selectedYear: null,
    coordinator: '',
    tag: '',
};

const defaultProps: EventsFilterBarProps = {
    value: defaultValue,
    onChange: vi.fn(),
    showRegisteredByMeToggle: true,
    eventTypes: [],
};

const renderFilterBar = (props: Partial<EventsFilterBarProps> = {}) =>
    render(
        <MemoryRouter initialEntries={['/']}>
            <EventsFilterBar {...defaultProps} {...props} />
        </MemoryRouter>,
    );

describe('EventsFilterBar', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    describe('search input', () => {
        it('renders search input with correct placeholder', () => {
            renderFilterBar();
            expect(
                screen.getByPlaceholderText(labels.eventsFilter.searchPlaceholder),
            ).toBeInTheDocument();
        });

        it('renders search input with correct aria-label', () => {
            renderFilterBar();
            expect(
                screen.getByRole('textbox', { name: labels.eventsFilter.search }),
            ).toBeInTheDocument();
        });

        it('shows value from value.q prop', () => {
            renderFilterBar({ value: { ...defaultValue, q: 'jihlava' } });
            expect(screen.getByDisplayValue('jihlava')).toBeInTheDocument();
        });

        it('calls onChange with updated q when user types 2+ chars', () => {
            vi.useFakeTimers();
            const onChange = vi.fn();
            renderFilterBar({ value: { ...defaultValue, q: '' }, onChange });
            const input = screen.getByPlaceholderText(labels.eventsFilter.searchPlaceholder);
            fireEvent.change(input, { target: { value: 'ab' } });
            act(() => { vi.advanceTimersByTime(300); });
            expect(onChange).toHaveBeenCalledWith({ ...defaultValue, q: 'ab' });
            vi.useRealTimers();
        });

        it('keeps a filter changed while the search debounce is pending', () => {
            vi.useFakeTimers();
            try {
                const StatefulFilterBar = () => {
                    const [value, setValue] = useState(defaultValue);
                    return <EventsFilterBar {...defaultProps} value={value} onChange={setValue} />;
                };
                render(
                    <MemoryRouter initialEntries={['/']}>
                        <StatefulFilterBar />
                    </MemoryRouter>,
                );

                fireEvent.change(screen.getByPlaceholderText(labels.eventsFilter.searchPlaceholder), {
                    target: { value: 'jihlava' },
                });
                fireEvent.click(screen.getByRole('button', { name: labels.eventsFilter.vse }));
                act(() => { vi.advanceTimersByTime(300); });

                expect(screen.getByRole('button', { name: labels.eventsFilter.vse })).toHaveAttribute('aria-pressed', 'true');
                expect(screen.getByDisplayValue('jihlava')).toBeInTheDocument();
            } finally {
                vi.useRealTimers();
            }
        });
    });

    describe('time window pill group', () => {
        it('renders three time window options', () => {
            renderFilterBar();
            expect(
                screen.getByRole('button', { name: labels.eventsFilter.budouci }),
            ).toBeInTheDocument();
            expect(
                screen.getByRole('button', { name: labels.eventsFilter.probehle }),
            ).toBeInTheDocument();
            expect(
                screen.getByRole('button', { name: labels.eventsFilter.vse }),
            ).toBeInTheDocument();
        });

        it('highlights the active time window (Budoucí)', () => {
            renderFilterBar({ value: { ...defaultValue, timeWindow: 'budouci' } });
            const activeBtn = screen.getByRole('button', { name: labels.eventsFilter.budouci });
            expect(activeBtn).toHaveAttribute('aria-pressed', 'true');
        });

        it('highlights the active time window (Proběhlé)', () => {
            renderFilterBar({ value: { ...defaultValue, timeWindow: 'probehle' } });
            const activeBtn = screen.getByRole('button', { name: labels.eventsFilter.probehle });
            expect(activeBtn).toHaveAttribute('aria-pressed', 'true');
        });

        it('calls onChange with updated timeWindow when Proběhlé is clicked', async () => {
            const onChange = vi.fn();
            renderFilterBar({ onChange });
            await userEvent.click(screen.getByRole('button', { name: labels.eventsFilter.probehle }));
            expect(onChange).toHaveBeenCalledWith({ ...defaultValue, timeWindow: 'probehle' });
        });

        it('calls onChange with updated timeWindow when Vše is clicked', async () => {
            const onChange = vi.fn();
            renderFilterBar({ onChange });
            await userEvent.click(screen.getByRole('button', { name: labels.eventsFilter.vse }));
            expect(onChange).toHaveBeenCalledWith({ ...defaultValue, timeWindow: 'vse' });
        });
    });

    describe('"Moje přihlášky" checkbox', () => {
        it('shows checkbox when showRegisteredByMeToggle is true', () => {
            renderFilterBar({ showRegisteredByMeToggle: true });
            expect(
                screen.getByRole('checkbox', { name: labels.eventsFilter.mojePřihlaskyLabel }),
            ).toBeInTheDocument();
        });

        it('hides checkbox when showRegisteredByMeToggle is false', () => {
            renderFilterBar({ showRegisteredByMeToggle: false });
            expect(
                screen.queryByRole('checkbox', { name: labels.eventsFilter.mojePřihlaskyLabel }),
            ).not.toBeInTheDocument();
        });

        it('reflects checked state from value.registeredByMe', () => {
            renderFilterBar({ value: { ...defaultValue, registeredByMe: true } });
            const checkbox = screen.getByRole('checkbox', {
                name: labels.eventsFilter.mojePřihlaskyLabel,
            });
            expect(checkbox).toBeChecked();
        });

        it('calls onChange with updated registeredByMe when checkbox is toggled', async () => {
            const onChange = vi.fn();
            renderFilterBar({ onChange });
            const checkbox = screen.getByRole('checkbox', {
                name: labels.eventsFilter.mojePřihlaskyLabel,
            });
            await act(async () => {
                await userEvent.click(checkbox);
            });
            expect(onChange).toHaveBeenCalledWith({ ...defaultValue, registeredByMe: true });
        });
    });

    describe('"Typ akce" pill group', () => {
        it('renders event type filter group with label', () => {
            renderFilterBar({ eventTypes: mockEventTypes });
            expect(
                screen.getByRole('group', { name: labels.eventsFilter.eventTypeFilter }),
            ).toBeInTheDocument();
        });

        it('renders a pill for each event type plus "Vše"', () => {
            renderFilterBar({ eventTypes: mockEventTypes });
            const group = screen.getByRole('group', { name: labels.eventsFilter.eventTypeFilter });
            expect(
                within(group).getByRole('button', { name: labels.eventsFilter.eventTypeAll }),
            ).toBeInTheDocument();
            expect(group).toHaveTextContent('Klub');
            expect(group).toHaveTextContent('Oblastní');
        });

        it('does not render event type filter when eventTypes is empty', () => {
            renderFilterBar({ eventTypes: [] });
            expect(
                screen.queryByRole('group', { name: labels.eventsFilter.eventTypeFilter }),
            ).not.toBeInTheDocument();
        });

        it('does not render event type filter when eventTypes is undefined', () => {
            renderFilterBar({ eventTypes: undefined });
            expect(
                screen.queryByRole('group', { name: labels.eventsFilter.eventTypeFilter }),
            ).not.toBeInTheDocument();
        });

        it('marks "Vše" as active when no event type is selected', () => {
            renderFilterBar({ eventTypes: mockEventTypes });
            const group = screen.getByRole('group', { name: labels.eventsFilter.eventTypeFilter });
            const allBtn = within(group).getByRole('button', { name: labels.eventsFilter.eventTypeAll });
            expect(allBtn).toHaveAttribute('aria-pressed', 'true');
        });

        it('reflects selected eventTypeIds by pressing matching pill', () => {
            renderFilterBar({
                eventTypes: mockEventTypes,
                value: { ...defaultValue, eventTypeIds: ['et-1'] },
            });
            const klubBtn = screen.getByRole('button', { name: 'Klub' });
            expect(klubBtn).toHaveAttribute('aria-pressed', 'true');
        });

        it('calls onChange with the selected eventTypeId when a pill is clicked', async () => {
            const onChange = vi.fn();
            renderFilterBar({ eventTypes: mockEventTypes, onChange });
            await userEvent.click(screen.getByRole('button', { name: 'Klub' }));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ eventTypeIds: ['et-1'] }),
            );
        });

        it('calls onChange with empty eventTypeIds when "Vše" is clicked', async () => {
            const onChange = vi.fn();
            renderFilterBar({
                eventTypes: mockEventTypes,
                value: { ...defaultValue, eventTypeIds: ['et-1'] },
                onChange,
            });
            const group = screen.getByRole('group', { name: labels.eventsFilter.eventTypeFilter });
            await userEvent.click(within(group).getByRole('button', { name: labels.eventsFilter.eventTypeAll }));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ eventTypeIds: [] }),
            );
        });
    });

    describe('year selector', () => {
        it('renders year selector with label', () => {
            renderFilterBar();
            expect(screen.getByLabelText(labels.eventsFilter.eventsFilterYear)).toBeInTheDocument();
        });

        it('shows "no year" option as default when selectedYear is null', () => {
            renderFilterBar({ value: { ...defaultValue, selectedYear: null } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            expect((select as HTMLSelectElement).value).toBe('');
        });

        it('shows selected year when selectedYear is set', () => {
            const currentYear = new Date().getFullYear();
            renderFilterBar({ value: { ...defaultValue, selectedYear: currentYear } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            expect((select as HTMLSelectElement).value).toBe(String(currentYear));
        });

        it('renders current year and nearby years as options', () => {
            renderFilterBar();
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            const currentYear = new Date().getFullYear();
            expect(within(select as HTMLElement).getByRole('option', { name: String(currentYear) })).toBeInTheDocument();
            expect(within(select as HTMLElement).getByRole('option', { name: String(currentYear + 2) })).toBeInTheDocument();
            expect(within(select as HTMLElement).getByRole('option', { name: String(currentYear - 10) })).toBeInTheDocument();
        });

        it('renders "no year" option as first option', () => {
            renderFilterBar();
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            const options = within(select as HTMLElement).getAllByRole('option');
            expect(options[0]).toHaveValue('');
            expect(options[0]).toHaveTextContent(labels.eventsFilter.noYear);
        });

        it('calls onChange with selectedYear while keeping current timeWindow when a year is selected', async () => {
            const onChange = vi.fn();
            const currentYear = new Date().getFullYear();
            renderFilterBar({ onChange, value: { ...defaultValue, timeWindow: 'budouci' } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(currentYear));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: currentYear, timeWindow: 'budouci' }),
            );
        });

        it('calls onChange with selectedYear=null when "no year" is selected', async () => {
            const onChange = vi.fn();
            const currentYear = new Date().getFullYear();
            renderFilterBar({
                onChange,
                value: { ...defaultValue, selectedYear: currentYear, timeWindow: 'vse' },
            });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, '');
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: null }),
            );
        });

        it('does NOT reset timeWindow when "no year" is selected (restores previous value)', async () => {
            const onChange = vi.fn();
            const currentYear = new Date().getFullYear();
            renderFilterBar({
                onChange,
                value: { ...defaultValue, selectedYear: currentYear, timeWindow: 'vse' },
            });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, '');
            const called = onChange.mock.calls[0][0] as EventsFilterValue;
            expect(called.selectedYear).toBeNull();
            expect(called.timeWindow).toBe('vse');
        });
    });

    describe('time window disabled state for non-current years', () => {
        it('disables Budoucí and Proběhlé when a past year is selected', () => {
            const pastYear = new Date().getFullYear() - 1;
            renderFilterBar({ value: { ...defaultValue, selectedYear: pastYear, timeWindow: 'vse' } });
            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.vse })).not.toHaveAttribute('aria-disabled', 'true');
        });

        it('disables Budoucí and Proběhlé when a future year is selected', () => {
            const futureYear = new Date().getFullYear() + 1;
            renderFilterBar({ value: { ...defaultValue, selectedYear: futureYear, timeWindow: 'vse' } });
            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).toHaveAttribute('aria-disabled', 'true');
        });

        it('keeps all time window options enabled for the current year', () => {
            const currentYear = new Date().getFullYear();
            renderFilterBar({ value: { ...defaultValue, selectedYear: currentYear, timeWindow: 'budouci' } });
            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).not.toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).not.toHaveAttribute('aria-disabled', 'true');
        });

        it('keeps all time window options enabled when no year is selected', () => {
            renderFilterBar({ value: { ...defaultValue, selectedYear: null, timeWindow: 'budouci' } });
            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).not.toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).not.toHaveAttribute('aria-disabled', 'true');
        });

        it('shows disabled tooltip on Budoucí and Proběhlé for non-current year', () => {
            const pastYear = new Date().getFullYear() - 1;
            renderFilterBar({ value: { ...defaultValue, selectedYear: pastYear, timeWindow: 'vse' } });
            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).toHaveAttribute('title', labels.eventsFilter.timeWindowDisabledTooltip);
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).toHaveAttribute('title', labels.eventsFilter.timeWindowDisabledTooltip);
        });
    });

    describe('time window coercion when selecting non-current year', () => {
        it('coerces timeWindow to "vse" when selecting a past year while Budoucí is active', async () => {
            const onChange = vi.fn();
            const pastYear = new Date().getFullYear() - 1;
            renderFilterBar({ onChange, value: { ...defaultValue, timeWindow: 'budouci', selectedYear: null } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(pastYear));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: pastYear, timeWindow: 'vse' }),
            );
        });

        it('coerces timeWindow to "vse" when selecting a future year while Proběhlé is active', async () => {
            const onChange = vi.fn();
            const futureYear = new Date().getFullYear() + 1;
            renderFilterBar({ onChange, value: { ...defaultValue, timeWindow: 'probehle', selectedYear: null } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(futureYear));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: futureYear, timeWindow: 'vse' }),
            );
        });

        it('does NOT coerce timeWindow when selecting the current year', async () => {
            const onChange = vi.fn();
            const currentYear = new Date().getFullYear();
            renderFilterBar({ onChange, value: { ...defaultValue, timeWindow: 'budouci', selectedYear: null } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(currentYear));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: currentYear, timeWindow: 'budouci' }),
            );
        });

        it('does NOT coerce timeWindow when "vse" is already active and a past year is selected', async () => {
            const onChange = vi.fn();
            const pastYear = new Date().getFullYear() - 1;
            renderFilterBar({ onChange, value: { ...defaultValue, timeWindow: 'vse', selectedYear: null } });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(pastYear));
            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: pastYear, timeWindow: 'vse' }),
            );
        });
    });

    describe('switch-back and "no year" behaviour', () => {
        it('re-enables Budoucí and Proběhlé when switching from a past year back to the current year', async () => {
            const currentYear = new Date().getFullYear();
            const pastYear = currentYear - 1;
            const onChange = vi.fn();
            const { rerender } = render(
                <MemoryRouter initialEntries={['/']}>
                    <EventsFilterBar
                        {...defaultProps}
                        onChange={onChange}
                        value={{ ...defaultValue, selectedYear: pastYear, timeWindow: 'vse' }}
                    />
                </MemoryRouter>,
            );

            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(currentYear));

            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: currentYear, timeWindow: 'vse' }),
            );

            const [called] = onChange.mock.calls[0] as [EventsFilterValue];
            rerender(
                <MemoryRouter initialEntries={['/']}>
                    <EventsFilterBar {...defaultProps} onChange={onChange} value={called} />
                </MemoryRouter>,
            );

            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).not.toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).not.toHaveAttribute('aria-disabled', 'true');
        });

        it('re-enables Budoucí and Proběhlé when switching from a past year to "no year", and timeWindow stays "Vše"', async () => {
            const pastYear = new Date().getFullYear() - 1;
            const onChange = vi.fn();
            const { rerender } = render(
                <MemoryRouter initialEntries={['/']}>
                    <EventsFilterBar
                        {...defaultProps}
                        onChange={onChange}
                        value={{ ...defaultValue, selectedYear: pastYear, timeWindow: 'vse' }}
                    />
                </MemoryRouter>,
            );

            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, '');

            expect(onChange).toHaveBeenCalledWith(
                expect.objectContaining({ selectedYear: null, timeWindow: 'vse' }),
            );

            const [called] = onChange.mock.calls[0] as [EventsFilterValue];
            rerender(
                <MemoryRouter initialEntries={['/']}>
                    <EventsFilterBar {...defaultProps} onChange={onChange} value={called} />
                </MemoryRouter>,
            );

            expect(screen.getByRole('button', { name: labels.eventsFilter.budouci })).not.toHaveAttribute('aria-disabled', 'true');
            expect(screen.getByRole('button', { name: labels.eventsFilter.probehle })).not.toHaveAttribute('aria-disabled', 'true');
        });

        it('does not restore any previous timeWindow value when switching back to current year — timeWindow stays "Vše"', async () => {
            const currentYear = new Date().getFullYear();
            const pastYear = currentYear - 1;
            const onChange = vi.fn();

            renderFilterBar({
                onChange,
                value: { ...defaultValue, selectedYear: pastYear, timeWindow: 'vse' },
            });

            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(currentYear));

            const [called] = onChange.mock.calls[0] as [EventsFilterValue];
            expect(called.timeWindow).toBe('vse');
            expect(called.selectedYear).toBe(currentYear);
        });
    });

    describe('AND semantics: no mutual exclusion between year and time window', () => {
        it('does NOT clear selectedYear when time window changes', async () => {
            const onChange = vi.fn();
            const currentYear = new Date().getFullYear();
            renderFilterBar({
                onChange,
                value: { ...defaultValue, selectedYear: currentYear, timeWindow: 'vse' },
            });
            await userEvent.click(screen.getByRole('button', { name: labels.eventsFilter.budouci }));
            const called = onChange.mock.calls[0][0] as EventsFilterValue;
            expect(called.timeWindow).toBe('budouci');
            expect(called.selectedYear).toBe(currentYear);
        });

        it('does NOT reset timeWindow to vse when a year is selected', async () => {
            const onChange = vi.fn();
            const currentYear = new Date().getFullYear();
            renderFilterBar({
                onChange,
                value: { ...defaultValue, timeWindow: 'budouci', selectedYear: null },
            });
            const select = screen.getByLabelText(labels.eventsFilter.eventsFilterYear);
            await userEvent.selectOptions(select, String(currentYear));
            const called = onChange.mock.calls[0][0] as EventsFilterValue;
            expect(called.selectedYear).toBe(currentYear);
            expect(called.timeWindow).toBe('budouci');
        });
    });

    describe('tag filter', () => {
        const tagOptions = [
            {value: 't-1', prompt: 'Žáci'},
            {value: 't-2', prompt: 'Dorost'},
        ];

        it('is not rendered without tag options', () => {
            renderFilterBar();
            expect(screen.queryByLabelText(labels.eventsFilter.tag)).not.toBeInTheDocument();
        });

        it('lists the options and selects the current one', () => {
            renderFilterBar({tagOptions, value: {...defaultValue, tag: 't-1'}});
            const select = screen.getByLabelText(labels.eventsFilter.tag) as HTMLSelectElement;
            expect(select.value).toBe('t-1');
            expect(screen.getByRole('option', {name: 'Dorost'})).toBeInTheDocument();
        });

        it('emits the chosen tag', async () => {
            const onChange = vi.fn();
            renderFilterBar({tagOptions, onChange});
            await userEvent.selectOptions(screen.getByLabelText(labels.eventsFilter.tag), 't-2');
            expect(onChange).toHaveBeenCalledWith({...defaultValue, tag: 't-2'});
        });

        it('emits an empty tag when cleared', async () => {
            const onChange = vi.fn();
            renderFilterBar({tagOptions, onChange, value: {...defaultValue, tag: 't-1'}});
            await userEvent.selectOptions(screen.getByLabelText(labels.eventsFilter.tag), '');
            expect(onChange).toHaveBeenCalledWith({...defaultValue, tag: ''});
        });
    });

    describe('coordinator filter', () => {
        const coordinatorOptions = [
            {value: 'm-1', prompt: 'Jan Novák (ZBM0001)'},
            {value: 'm-2', prompt: 'Eva Svobodová (ZBM0002)'},
        ];

        it('is not rendered without coordinator options', () => {
            renderFilterBar();
            expect(screen.queryByLabelText(labels.eventsFilter.coordinator)).not.toBeInTheDocument();
        });

        it('lists the members as options', () => {
            renderFilterBar({coordinatorOptions});
            const select = screen.getByLabelText(labels.eventsFilter.coordinator);
            expect(within(select).getByRole('option', {name: 'Jan Novák (ZBM0001)'})).toBeInTheDocument();
            expect(within(select).getByRole('option', {name: 'Eva Svobodová (ZBM0002)'})).toBeInTheDocument();
        });

        it('emits the selected member', async () => {
            const onChange = vi.fn();
            renderFilterBar({coordinatorOptions, onChange});
            await userEvent.selectOptions(screen.getByLabelText(labels.eventsFilter.coordinator), 'm-2');
            expect(onChange).toHaveBeenCalledWith({...defaultValue, coordinator: 'm-2'});
        });

        it('emits an empty coordinator when cleared', async () => {
            const onChange = vi.fn();
            renderFilterBar({coordinatorOptions, onChange, value: {...defaultValue, coordinator: 'm-1'}});
            await userEvent.selectOptions(screen.getByLabelText(labels.eventsFilter.coordinator), '');
            expect(onChange).toHaveBeenCalledWith({...defaultValue, coordinator: ''});
        });
    });
});
