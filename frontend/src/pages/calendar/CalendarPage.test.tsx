import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter, useLocation} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React from 'react';
import CalendarPage from './CalendarPage.tsx';
import {vi} from 'vitest';
import userEvent from '@testing-library/user-event';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import type {HalResponse} from '../../api';

const mockNavigate = vi.fn();
vi.mock('react-router-dom', async () => {
    const actual = await vi.importActual<typeof import('react-router-dom')>('react-router-dom');
    return {
        ...actual,
        useNavigate: () => mockNavigate,
    };
});

// Mock child components
vi.mock('../../components/UI', () => ({
    Alert: ({severity, children}: {severity: string; children: React.ReactNode}) => (
        <div data-testid={`alert-${severity}`} role="alert">
            {children}
        </div>
    ),
    Card: ({children, className}: {children: React.ReactNode; className?: string}) => (
        <div className={className}>{children}</div>
    ),
    Button: ({children, onClick, disabled, ...props}: {children: React.ReactNode; onClick?: () => void; disabled?: boolean; [key: string]: unknown}) => (
        <button onClick={onClick} disabled={disabled} {...props}>
            {children}
        </button>
    ),
    FilterCheckbox: ({label, checked, onChange}: {label: string; checked: boolean; onChange: (checked: boolean) => void}) => (
        <label>
            <input type="checkbox" checked={checked} onChange={(e) => onChange(e.target.checked)}/>
            {label}
        </label>
    ),
    Spinner: () => <div data-testid="spinner" aria-label="Loading"/>,
    Modal: ({isOpen, onClose, title, children}: {isOpen: boolean; onClose: () => void; title?: string; children: React.ReactNode}) =>
        isOpen ? (
            <div role="dialog" aria-label={title}>
                <button onClick={onClose}>Zavřít</button>
                {children}
            </div>
        ) : null,
}));

vi.mock('./CalendarFeedSection.tsx', () => ({
    CalendarFeedSection: ({icalTokenHref}: {icalTokenHref: string}) => (
        <div data-testid="calendar-feed-section">{icalTokenHref}</div>
    ),
}));

vi.mock('../../components/JsonPreview', () => ({
    JsonPreview: ({data, label}: {data: unknown; label?: string}) => (
        <div data-testid="json-preview">
            {label && <h2>{label}</h2>}
            <pre>{JSON.stringify(data, null, 2)}</pre>
        </div>
    ),
}));

vi.mock('../../components/HalNavigator2/HalLinksSection.tsx', () => ({
    HalLinksSection: ({links, onNavigate}: {links: unknown; onNavigate: (href: string) => void}) =>
        links ? (
            <div data-testid="hal-links">
                <button onClick={() => onNavigate('/test')}>Navigate</button>
            </div>
        ) : null,
}));

vi.mock('../../components/HalNavigator2/HalFormsSection.tsx', () => ({
    HalFormsSection: ({templates}: {templates: Record<string, {title?: string}> | undefined}) =>
        templates ? (
            <div data-testid="hal-forms">
                {templates &&
                    Object.entries(templates).map(([key, template]) => (
                        <button key={key} data-testid={`form-button-${key}`}>
                            {template.title || key}
                        </button>
                    ))}
            </div>
        ) : null,
}));

vi.mock('../../components/HalNavigator2/HalFormButton.tsx', () => ({
    HalFormButton: ({name, label}: {name: string; label?: string}) => (
        <button data-testid={`hal-form-button-${name}`}>{label || name}</button>
    ),
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const mockUseHalPageData = vi.mocked(useHalPageData);

describe('CalendarPage Component', () => {
    let queryClient: QueryClient;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });

        vi.clearAllMocks();
        mockNavigate.mockReset();
    });

    afterEach(() => {
        vi.useRealTimers();
    });

    // Helper function to create a complete mock context for useHalPageData
    const createMockContext = (resourceData: HalResponse | null = null) => makePageData({resourceData});

    // Helper function to render with router and query params
    const locationRef: {current: ReturnType<typeof useLocation> | null} = {current: null};
    const LocationCapture = () => {
        locationRef.current = useLocation();
        return null;
    };
    const renderWithRouter = (ui: React.ReactElement, initialRoute: string = '/calendar') => {
        locationRef.current = null;
        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[initialRoute]}>
                    {ui}
                    <LocationCapture/>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    // Mock calendar data
    const mockCalendarData = (items: HalResponse[] = []) => ({
        _links: {
            self: {href: '/api/calendar'},
        },
        _embedded: {
            calendarItemDtoList: items,
        },
    });

    describe('Reference Date Handling', () => {
        it('should use current date when no referenceDate parameter is provided', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>);

            // Check that current month is displayed
            const today = new Date();
            const monthName = new Intl.DateTimeFormat('cs-CZ', {
                month: 'long',
                year: 'numeric',
            }).format(today);

            expect(screen.getByText(monthName)).toBeInTheDocument();
        });

        it('should default to the month of the application time, not the browser time', () => {
            vi.useFakeTimers({toFake: ['Date']});
            vi.setSystemTime(new Date(2031, 2, 10, 12, 0));
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>);

            const monthName = new Intl.DateTimeFormat('cs-CZ', {month: 'long', year: 'numeric'})
                .format(new Date(2031, 2, 1));
            expect(screen.getByText(monthName)).toBeInTheDocument();
        });

        it('should use referenceDate when provided in yyyy-mm-dd format', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');

            // Should display June 2025
            expect(screen.getByText(/červen 2025/i)).toBeInTheDocument();
        });

        it('should display November 2025 when referenceDate=2025-11-26', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-11-26');

            // Should display November 2025, not December
            expect(screen.getByText(/listopadu 2025|listopad 2025/i)).toBeInTheDocument();
            // November 1, 2025 is a Saturday, verify first day cell contains "1"
            const dayCells = screen.getAllByText('1');
            expect(dayCells.length).toBeGreaterThan(0);
        });

        it('should display correct month for different reference dates', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-12-25');

            // Should display December 2025
            expect(screen.getByText(/prosinec 2025/i)).toBeInTheDocument();
        });

        it('should fall back to current date for invalid referenceDate format', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=invalid-date');

            // Check that current month is displayed
            const today = new Date();
            const monthName = new Intl.DateTimeFormat('cs-CZ', {
                month: 'long',
                year: 'numeric',
            }).format(today);

            expect(screen.getByText(monthName)).toBeInTheDocument();
        });

        it('should fall back to current date for malformed dates', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-13-01');

            // Check that current month is displayed (invalid month should be ignored)
            const today = new Date();
            const monthName = new Intl.DateTimeFormat('cs-CZ', {
                month: 'long',
                year: 'numeric',
            }).format(today);

            expect(screen.getByText(monthName)).toBeInTheDocument();
        });
    });

    describe('Calendar Display', () => {
        it('should display calendar grid', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            const {container} = renderWithRouter(<CalendarPage/>);

            // Check for calendar grid with 7 columns (days of week)
            const grids = container.querySelectorAll('.grid-cols-7');
            expect(grids.length).toBeGreaterThan(0);
        });

        it('should display weekday headers', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>);

            // Check for Czech weekday headers
            expect(screen.getByText('Pondělí')).toBeInTheDocument();
            expect(screen.getByText('Úterý')).toBeInTheDocument();
            expect(screen.getByText('Středa')).toBeInTheDocument();
            expect(screen.getByText('Čtvrtek')).toBeInTheDocument();
            expect(screen.getByText('Pátek')).toBeInTheDocument();
            expect(screen.getByText('Sobota')).toBeInTheDocument();
            expect(screen.getByText('Neděle')).toBeInTheDocument();
        });

        it('should display calendar items on their respective dates', () => {
            const items = [
                {
                    id: '123e4567-e89b-12d3-a456-426614174000',
                    name: 'Team Meeting',
                    description: 'Monthly team sync',
                    startDate: '2025-06-15',
                    endDate: '2025-06-15',
                    eventId: null,
                    _links: {
                        self: {href: '/api/calendar-items/123e4567-e89b-12d3-a456-426614174000'},
                    },
                },
            ];

            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData(items)));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');

            expect(screen.getByText('Team Meeting')).toBeInTheDocument();
        });

        it('should not show "null" in tooltip when calendar item has no description', () => {
            const items = [
                {
                    id: '123e4567-e89b-12d3-a456-426614174001',
                    name: 'Klubová schůze',
                    description: null,
                    startDate: '2025-06-15',
                    endDate: '2025-06-15',
                    eventId: null,
                    _links: {
                        self: {href: '/api/calendar-items/123e4567-e89b-12d3-a456-426614174001'},
                    },
                },
            ];

            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData(items)));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');

            const itemEl = screen.getByText('Klubová schůze');
            expect(itemEl).toBeInTheDocument();
            expect(itemEl.getAttribute('title')).not.toContain('null');
        });
    });

    describe('Tags line', () => {
        const calendarItem = (tags?: {id: string; name: string}[]) => ({
            id: '123e4567-e89b-12d3-a456-426614174001',
            name: 'Soustředění',
            description: null,
            startDate: '2025-06-15',
            endDate: '2025-06-15',
            eventId: null,
            ...(tags ? {tags} : {}),
            _links: {self: {href: '/api/calendar-items/123e4567-e89b-12d3-a456-426614174001'}},
        });

        it('lists all tags under the item name without truncating or clipping', () => {
            const tags = ['Dorost', 'Žáci', 'Elite', 'Veteráni', 'Přípravka'].map((name, i) => ({id: `t${i}`, name}));
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData([calendarItem(tags)])));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');

            const line = screen.getByTestId('calendar-item-tags');
            expect(line).toHaveTextContent('Dorost, Žáci, Elite, Veteráni, Přípravka');
            expect(line).toHaveClass('break-words');
            expect(line.className).not.toMatch(/truncate|line-clamp|overflow-hidden|whitespace-nowrap/);
            expect(line.closest('[class*="truncate"]')).toBeNull();
        });

        it('shows no tag line for an untagged item', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData([calendarItem()])));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');

            expect(screen.queryByTestId('calendar-item-tags')).not.toBeInTheDocument();
        });

        it('shows no tag line when the embedded tags are empty', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData([calendarItem([])])));

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');

            expect(screen.queryByTestId('calendar-item-tags')).not.toBeInTheDocument();
        });
    });

    describe('Navigation via HalLinks', () => {
        it('should update calendar when referenceDate changes via URL navigation', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            // Render with December reference date
            const {unmount} = renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-12-15');

            // Should show December 2025
            expect(screen.getByText(/prosinec 2025/i)).toBeInTheDocument();

            unmount();
        });

        it('should correctly display November when referenceDate=2025-11-15', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            // Render with November reference date
            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-11-15');

            // Should show November 2025
            expect(screen.getByText(/listopadu 2025|listopad 2025/i)).toBeInTheDocument();
        });

        it('should display different months for different referenceDate values', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            // Test January
            const {unmount: unmountJan} = renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-01-15');
            expect(screen.getByText(/leden 2025/i)).toBeInTheDocument();
            unmountJan();

            // Test March
            const {unmount: unmountMar} = renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-03-15');
            expect(screen.getByText(/březen 2025/i)).toBeInTheDocument();
            unmountMar();

            // Test September
            const {unmount: unmountSep} = renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-09-15');
            expect(screen.getByText(/září 2025/i)).toBeInTheDocument();
            unmountSep();
        });
    });

    describe('Section checkboxes', () => {
        const sections = [
            {param: 'mySchedule', label: 'Můj rozvrh'},
            {param: 'myGroups', label: 'Moje skupiny'},
            {param: 'otherItems', label: 'Ostatní'},
        ];

        it('has all three sections checked when the URL carries no flags', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, '/calendar');

            sections.forEach(({label}) => expect(screen.getByRole('checkbox', {name: label})).toBeChecked());
        });

        it.each(sections)('reflects $param=false from the URL as unchecked and leaves the others checked', ({param, label}) => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>, `/calendar?${param}=false`);

            sections.forEach((section) => {
                const checkbox = screen.getByRole('checkbox', {name: section.label});
                if (section.label === label) expect(checkbox).not.toBeChecked();
                else expect(checkbox).toBeChecked();
            });
        });

        it.each(sections)('unchecking "$label" writes $param=false to the URL and keeps other params', async ({param, label}) => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));
            const user = userEvent.setup();

            renderWithRouter(<CalendarPage/>, '/calendar?referenceDate=2025-06-15');
            await user.click(screen.getByRole('checkbox', {name: label}));

            const params = new URLSearchParams(locationRef.current?.search);
            expect(params.get(param)).toBe('false');
            expect(params.get('referenceDate')).toBe('2025-06-15');
        });

        it('checking an unchecked section again writes the explicit true flag', async () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));
            const user = userEvent.setup();

            renderWithRouter(<CalendarPage/>, '/calendar?myGroups=false&otherItems=false');
            await user.click(screen.getByRole('checkbox', {name: 'Moje skupiny'}));

            const params = new URLSearchParams(locationRef.current?.search);
            expect(params.get('myGroups')).toBe('true');
            expect(params.get('otherItems')).toBe('false');
        });

        it('keeps the flags when navigating to the previous month via the HAL link', async () => {
            const data = {
                ...mockCalendarData(),
                _links: {
                    self: {href: '/api/calendar-items?startDate=2025-06-01&endDate=2025-06-30&mySchedule=true&myGroups=false&otherItems=true'},
                    prev: {href: '/api/calendar-items?startDate=2025-05-01&endDate=2025-05-31&mySchedule=true&myGroups=false&otherItems=true'},
                },
            };
            mockUseHalPageData.mockReturnValue(createMockContext(data));
            const user = userEvent.setup();

            renderWithRouter(<CalendarPage/>, '/calendar?mySchedule=true&myGroups=false&otherItems=true');
            await user.click(screen.getByRole('button', {name: /předchozí měsíc/i}));

            const navigatedPath: string = mockNavigate.mock.calls[0][0];
            expect(navigatedPath).toContain('myGroups=false');
        });

        it('keeps a section toggled while the month links are still those of the previous data', async () => {
            const staleFlags = 'mySchedule=true&myGroups=true&otherItems=true';
            const data = {
                ...mockCalendarData(),
                _links: {
                    self: {href: `/api/calendar-items?startDate=2025-06-01&endDate=2025-06-30&${staleFlags}`},
                    next: {href: `/api/calendar-items?startDate=2025-07-01&endDate=2025-07-31&${staleFlags}`},
                },
            };
            mockUseHalPageData.mockReturnValue(createMockContext(data));
            const user = userEvent.setup();

            renderWithRouter(<CalendarPage/>, `/calendar?${staleFlags}`);
            await user.click(screen.getByRole('checkbox', {name: 'Moje skupiny'}));
            await user.click(screen.getByRole('button', {name: /následující měsíc/i}));

            const params = new URL(mockNavigate.mock.calls[0][0], 'https://placeholder').searchParams;
            expect(params.get('myGroups')).toBe('false');
            expect(params.get('startDate')).toBe('2025-07-01');
        });

        it('drops a flag from a stale month link when the URL carries none', async () => {
            const data = {
                ...mockCalendarData(),
                _links: {
                    self: {href: '/api/calendar-items?startDate=2025-06-01&endDate=2025-06-30&myGroups=false'},
                    next: {href: '/api/calendar-items?startDate=2025-07-01&endDate=2025-07-31&myGroups=false'},
                },
            };
            mockUseHalPageData.mockReturnValue(createMockContext(data));
            const user = userEvent.setup();

            renderWithRouter(<CalendarPage/>, '/calendar');
            await user.click(screen.getByRole('button', {name: /následující měsíc/i}));

            const params = new URL(mockNavigate.mock.calls[0][0], 'https://placeholder').searchParams;
            expect(params.has('myGroups')).toBe(false);
            expect(params.get('startDate')).toBe('2025-07-01');
        });
    });

    describe('Calendar feed dialog', () => {
        const withIcalToken = () => ({
            ...mockCalendarData(),
            _links: {
                self: {href: '/api/calendar'},
                'ical-token': {href: '/api/me/ical-token'},
            },
        });

        it('shows the "Zpřístupnit kalendář" button when the ical-token link is present', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(withIcalToken()));

            renderWithRouter(<CalendarPage/>);

            expect(screen.getByRole('button', {name: 'Zpřístupnit kalendář'})).toBeInTheDocument();
        });

        it('hides the "Zpřístupnit kalendář" button when the ical-token link is absent', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(mockCalendarData()));

            renderWithRouter(<CalendarPage/>);

            expect(screen.queryByRole('button', {name: 'Zpřístupnit kalendář'})).not.toBeInTheDocument();
        });

        it('does not render the feed content until the dialog is opened', () => {
            mockUseHalPageData.mockReturnValue(createMockContext(withIcalToken()));

            renderWithRouter(<CalendarPage/>);

            expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
            expect(screen.queryByTestId('calendar-feed-section')).not.toBeInTheDocument();
        });

        it('opens the dialog with feed content from the ical-token link and closes it again', async () => {
            mockUseHalPageData.mockReturnValue(createMockContext(withIcalToken()));
            const user = userEvent.setup();

            renderWithRouter(<CalendarPage/>);
            await user.click(screen.getByRole('button', {name: 'Zpřístupnit kalendář'}));

            expect(screen.getByRole('dialog', {name: 'Zpřístupnit kalendář'})).toBeInTheDocument();
            expect(screen.getByTestId('calendar-feed-section')).toHaveTextContent('/api/me/ical-token');

            await user.click(screen.getByRole('button', {name: 'Zavřít'}));

            expect(screen.queryByTestId('calendar-feed-section')).not.toBeInTheDocument();
        });
    });
});
