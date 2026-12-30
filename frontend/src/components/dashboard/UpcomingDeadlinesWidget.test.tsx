import '@testing-library/jest-dom';
import {act, render, screen, fireEvent, waitFor} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {UpcomingDeadlinesWidget} from './UpcomingDeadlinesWidget';
import {createTestQueryClient, LocationProbe, stubFetch} from '../../__mocks__/halDialogTest.tsx';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {labels} from '../../localization';

const LIST_HREF = '/api/events?status=ACTIVE&deadlineWithin=P7D&notRegisteredBy=me&size=5&sort=registrationDeadline,asc';

interface EventFixture {
    id: string;
    name: string;
    eventDate: string;
    deadline: string | null;
    registrationHref: string | undefined;
}

const makeItem = (overrides: Partial<EventFixture> = {}): EventFixture => ({
    id: 'evt-1',
    name: 'Test akce',
    eventDate: '2026-06-01',
    deadline: '2026-05-14',
    registrationHref: '/api/events/evt-1/registrations/new',
    ...overrides,
});

const makeItems = (count: number): EventFixture[] =>
    Array.from({length: count}, (_, i) => makeItem({
        id: `evt-${i + 1}`,
        name: `Závod ${i + 1}`,
        eventDate: `2026-05-${String(20 + i).padStart(2, '0')}`,
        deadline: `2026-05-${String(14 + i).padStart(2, '0')}`,
        registrationHref: `/api/events/evt-${i + 1}/registrations/new`,
    }));

const eventList = (items: EventFixture[], totalElements: number) => ({
    _embedded: {eventSummaryResponseList: items.map(item => ({
        name: item.name,
        eventDate: item.eventDate,
        deadlines: item.deadline ? [item.deadline] : [],
        _links: {
            self: {href: `/api/events/${item.id}`},
            ...(item.registrationHref && {newRegistration: {href: item.registrationHref}}),
        },
    }))},
    page: {size: 5, totalElements, totalPages: 1, number: 0},
});

const registration = (href: string) => ({
    firstName: 'Jana',
    lastName: 'Nováková',
    _links: {self: {href}, event: {href: '/api/events/evt-1'}},
    _templates: {registerForEvent: mockHalFormsTemplate({method: 'POST', target: href, title: 'Přihlásit se', properties: []})},
});

let items: EventFixture[];
let totalElements: number;
let fetchSpy: ReturnType<typeof stubFetch>['fetchSpy'];
let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

const givenEvents = (events: EventFixture[], total = events.length) => {
    items = events;
    totalElements = total;
};

const listRequests = () => fetchSpy.mock.calls.filter(([url]) => url.startsWith('/api/events?'));

const renderWidget = (...args: [href?: string]) => {
    const href = args.length ? args[0] : LIST_HREF;
    const queryClient = createTestQueryClient();
    render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter>
                <UpcomingDeadlinesWidget upcomingDeadlinesHref={href}/>
                <LocationProbe/>
            </MemoryRouter>
        </QueryClientProvider>
    );
    return queryClient;
};

const renderLoaded = async () => {
    renderWidget();
    await screen.findByText('Končící přihlášky tento týden');
};

// For assertions of absence: every request has been answered and the result rendered
const settle = async (queryClient: ReturnType<typeof createTestQueryClient>) => {
    await waitFor(() => expect(queryClient.isFetching()).toBe(0));
    await act(() => new Promise<void>(resolve => setTimeout(resolve, 0)));
};

const openRegistration = async () => {
    fireEvent.click(screen.getByRole('button', {name: /Přihlásit se/i}));
    return screen.findByRole('dialog', {name: `${labels.dialogTitles.registerForEvent} - Jana Nováková`});
};

describe('UpcomingDeadlinesWidget', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        givenEvents([]);
        ({fetchSpy, writeCalls} = stubFetch((url) => {
            if (url.startsWith('/api/events?')) return eventList(items, totalElements);
            if (url === '/api/events/evt-1') return {name: 'Jarní závod', eventDate: '2026-04-15', deadlines: []};
            return registration(url);
        }));
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    describe('with 5 events (totalElements = 5, no footer link expected)', () => {
        beforeEach(() => {
            givenEvents(makeItems(5), 5);
        });

        it('renders the widget title', async () => {
            await renderLoaded();
            expect(screen.getByText('Končící přihlášky tento týden')).toBeInTheDocument();
        });

        it('renders all 5 event names', async () => {
            await renderLoaded();
            for (let i = 1; i <= 5; i++) {
                expect(screen.getByText(`Závod ${i}`)).toBeInTheDocument();
            }
        });

        it('renders formatted event dates', async () => {
            await renderLoaded();
            expect(screen.getByText('20. 5. 2026')).toBeInTheDocument();
        });

        it('renders "Přihlásit se" buttons for each event with a new-registration link', async () => {
            await renderLoaded();
            const buttons = screen.getAllByRole('button', {name: /Přihlásit se/i});
            expect(buttons).toHaveLength(5);
        });
    });

    describe('with 5 events shown but totalElements = 10 (more than displayed)', () => {
        beforeEach(() => {
            givenEvents(makeItems(5), 10);
        });

        it('renders footer "Zobrazit všechny s končící uzávěrkou" link', async () => {
            await renderLoaded();
            expect(screen.getByRole('link', {name: /Zobrazit všechny s končící uzávěrkou/i})).toBeInTheDocument();
        });

        it('footer link points to events list with deadlineWithin and notRegisteredBy filters', async () => {
            await renderLoaded();
            const link = screen.getByRole('link', {name: /Zobrazit všechny s končící uzávěrkou/i});
            expect(link).toHaveAttribute('href', expect.stringContaining('deadlineWithin=P7D'));
            expect(link).toHaveAttribute('href', expect.stringContaining('notRegisteredBy=me'));
        });
    });

    describe('with 2 events', () => {
        beforeEach(() => {
            givenEvents(makeItems(2), 2);
        });

        it('does not render footer link when totalElements <= displayed count', async () => {
            await renderLoaded();
            expect(screen.queryByRole('link', {name: /Zobrazit všechny s končící uzávěrkou/i})).not.toBeInTheDocument();
        });
    });

    describe('with 0 events', () => {
        it('does not render the widget at all', async () => {
            const queryClient = renderWidget();
            await settle(queryClient);

            expect(listRequests()).toHaveLength(1);
            expect(screen.queryByText('Končící přihlášky tento týden')).not.toBeInTheDocument();
        });
    });

    describe('when href is undefined (no member profile)', () => {
        it('does not render the widget', async () => {
            givenEvents(makeItems(2));

            const queryClient = renderWidget(undefined);
            await settle(queryClient);

            expect(screen.queryByText('Končící přihlášky tento týden')).not.toBeInTheDocument();
            expect(fetchSpy).not.toHaveBeenCalled();
        });
    });

    describe('a11y: row navigation', () => {
        beforeEach(() => {
            givenEvents([makeItem({registrationHref: undefined})]);
        });

        it('row is a RouterLink (has href attribute) for keyboard accessibility', async () => {
            await renderLoaded();
            const links = screen.getAllByRole('link');
            const eventLink = links.find(l => l.getAttribute('href')?.includes('/events/evt-1'));
            expect(eventLink).toBeDefined();
        });

        it('row without a new-registration link shows no register button', async () => {
            await renderLoaded();
            expect(screen.queryByRole('button', {name: /Přihlásit se/i})).not.toBeInTheDocument();
        });
    });

    describe('deadline format', () => {
        it('formats deadline as "DD. MM." with Uzávěrka: prefix', async () => {
            givenEvents([makeItem({deadline: '2026-05-14'})]);
            await renderLoaded();
            expect(screen.getByText(/Uzávěrka:/)).toBeInTheDocument();
            expect(screen.getByText(/14\. 5\. 2026/)).toBeInTheDocument();
        });
    });

    it('puts the icon of the register button beside its label, which does not wrap', async () => {
        givenEvents([makeItem({name: 'Závod', deadline: null})]);

        await renderLoaded();

        const button = screen.getByRole('button', {name: 'Přihlásit se'});
        expect(button.firstElementChild?.querySelector('svg')).toBeInTheDocument();
        expect(button.firstElementChild).not.toHaveTextContent('Přihlásit se');
        expect(button).toHaveClass('whitespace-nowrap');
    });

    describe('"Přihlásit se" opens the customized registration dialog', () => {
        it('opens EventRegistrationDialog with the row new-registration link', async () => {
            givenEvents([makeItem()]);
            await renderLoaded();

            expect(await openRegistration()).toBeInTheDocument();
            expect(fetchSpy.mock.calls.map(([url]) => url)).toContain('/api/events/evt-1/registrations/new');
        });

        it('does not navigate away from the dashboard when the dialog opens', async () => {
            givenEvents(makeItems(1));
            await renderLoaded();

            await openRegistration();

            expect(screen.getByTestId('location')).toHaveTextContent(/^\/$/);
            expect(screen.getByText('Končící přihlášky tento týden')).toBeInTheDocument();
        });

        it('closes the dialog on close', async () => {
            givenEvents(makeItems(1));
            await renderLoaded();
            await openRegistration();

            fireEvent.click(screen.getByRole('button', {name: labels.ui.closeDialog}));

            expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        });

        it('refetches the deadlines query after a successful registration', async () => {
            const user = userEvent.setup();
            givenEvents(makeItems(1));
            await renderLoaded();
            await openRegistration();

            givenEvents([]);
            await user.click(await screen.findByRole('button', {name: labels.events.registrationModal.confirmNew}));

            await waitFor(() => expect(screen.queryByText('Závod 1')).not.toBeInTheDocument());
            expect(writeCalls()).toHaveLength(1);
            // The widget's own reload replaces the one every write starts, hence two requests after the first
            expect(listRequests()).toHaveLength(3);
        });
    });
});
