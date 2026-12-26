import '@testing-library/jest-dom';
import React, {act, StrictMode} from 'react';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, type NavigateFunction, useNavigate} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import App from '../App';
import {AuthContext} from '../contexts/authContext';
import {HalRouteProvider} from '../contexts/HalRouteContext';
import {authorizedFetch} from '../api/authorizedFetch';
import {toApiHref} from '../api/apiPath';
import {ApiError} from '../api/apiError';
import {createMockResponse} from '../__mocks__/mockFetch';

vi.mock('../api/authorizedFetch', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../api/authorizedFetch')>()),
    authorizedFetch: vi.fn(),
}));

const link = (href: string) => ({href});

const calendar = (month: '02' | '03') => ({
    _embedded: {
        calendarItemDtoList: [{
            name: month === '02' ? 'Zimní závod' : 'Jarní závod',
            startDate: `2027-${month}-10`,
            endDate: `2027-${month}-10`,
            _links: {self: link('/api/calendar-items/c1'), event: link('/api/events/1')},
        }],
    },
    _links: {
        self: link(`/api/calendar-items?startDate=2027-${month}-01`),
        next: link('/api/calendar-items?startDate=2027-03-01'),
    },
});

const collection = (href: string, key: string, items: unknown[] = []) => ({
    _embedded: {[key]: items},
    page: {totalElements: items.length, totalPages: 1, size: 10, number: 0},
    _links: {self: link(href)},
});

const eventRow = {
    id: '1',
    name: 'Jarní závod',
    eventDate: '2027-03-10',
    _links: {self: link('/api/events/1')},
};

const event = {
    ...eventRow,
    status: 'ACTIVE',
    _links: {
        self: link('/api/events/1'),
        registrations: link('/api/events/1/registrations'),
        transport: link('/api/events/1/transport'),
    },
    _templates: {
        updateEvent: {method: 'PATCH', target: '/api/events/1', properties: [{name: 'name', type: 'text'}]},
    },
};

const respond = (url: string): unknown => {
    const {pathname, searchParams} = new URL(toApiHref(url), 'http://localhost');
    switch (pathname) {
        case '/api':
            return {_links: {events: link('/api/events'), calendar: link('/api/calendar-items')}};
        case '/api/calendar-items':
            return calendar(searchParams.get('startDate')?.startsWith('2027-03') ? '03' : '02');
        case '/api/events':
            return collection('/api/events', 'eventSummaryDtoList', [eventRow]);
        case '/api/events/1':
            return event;
        case '/api/events/1/registrations':
            return collection(url, 'registrationDtoList');
        case '/api/events/1/transport':
            return {transportMode: 'CLUB_BUS', totals: {count: 0}, cars: [], members: [], _links: {self: link(url)}};
        case '/api/event-types':
            return collection(url, 'eventTypeDtoList');
        default:
            return undefined;
    }
};

const auth: React.ContextType<typeof AuthContext> = {
    isAuthenticated: true,
    isLoading: false,
    login: vi.fn(),
    logout: vi.fn(),
    getUser: () => null,
};

let navigate: NavigateFunction;
const History = () => {
    navigate = useNavigate();
    return null;
};

const openApp = (path: string) => {
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
    render(
        <StrictMode>
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[path]}>
                    <AuthContext.Provider value={auth}>
                        <HalRouteProvider>
                            <History/>
                            <App/>
                        </HalRouteProvider>
                    </AuthContext.Provider>
                </MemoryRouter>
            </QueryClientProvider>
        </StrictMode>,
    );
    return userEvent.setup();
};

const go = async (to: string | number, options?: {replace?: boolean}) => {
    await act(async () => {
        if (typeof to === 'number') await navigate(to);
        else await navigate(to, options);
    });
};

const eventHeading = () => screen.findByRole('heading', {level: 1, name: 'Jarní závod'});
const backLink = (name: string) => screen.getByRole('link', {name});

const openEventFromMarchCalendar = async () => {
    const user = openApp('/calendar-items');
    await user.click(await screen.findByRole('button', {name: 'Následující měsíc'}));
    await user.click(await screen.findByText('Jarní závod'));
    await eventHeading();
    return user;
};

describe('Back link', () => {
    beforeEach(() => {
        vi.mocked(authorizedFetch).mockImplementation(async (url) => {
            const body = respond(String(url));
            if (body === undefined) throw new ApiError(404);
            return createMockResponse(body);
        });
    });

    it('returns to the calendar month the event was opened from', async () => {
        const user = await openEventFromMarchCalendar();

        await user.click(backLink('← Kalendář'));

        expect(await screen.findByRole('heading', {name: 'březen 2027'})).toBeInTheDocument();
    });

    it('stays the same after switching a tab of the event', async () => {
        const user = await openEventFromMarchCalendar();

        await user.click(screen.getByRole('tab', {name: 'Doprava'}));

        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('stays the same in edit mode of the event', async () => {
        const user = await openEventFromMarchCalendar();

        await user.click(screen.getByRole('button', {name: 'Upravit'}));
        await screen.findByRole('button', {name: 'Uložit změny'});

        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('leads to the event list when the event is opened directly', async () => {
        const user = openApp('/events/1');
        await eventHeading();

        await user.click(backLink('← Akce'));

        expect(await screen.findByRole('heading', {level: 1, name: 'Akce'})).toBeInTheDocument();
    });

    it('is named after the event list when the event is opened from it', async () => {
        const user = openApp('/events?when=vse');
        await user.click(await screen.findByRole('cell', {name: 'Jarní závod'}));
        await eventHeading();

        expect(backLink('← Akce')).toHaveAttribute('href', '/events?when=vse');
    });

    it('does not count returning by the back link as coming from the event', async () => {
        const user = await openEventFromMarchCalendar();
        await user.click(backLink('← Kalendář'));
        await screen.findByRole('heading', {name: 'březen 2027'});

        await go(-1);

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('is kept when the user goes back and forward in the browser', async () => {
        await openEventFromMarchCalendar();
        await go(-1);
        await screen.findByRole('heading', {name: 'březen 2027'});

        await go(1);

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('does not offer the page left by the browser back button', async () => {
        const user = await openEventFromMarchCalendar();
        await user.click(screen.getAllByRole('link', {name: 'Akce'})[0]);
        await screen.findByRole('heading', {level: 1, name: 'Akce'});

        await go(-1);

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('skips a page that ended with an error', async () => {
        openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await go('/events/404');
        await screen.findByRole('heading', {name: 'Stránka nenalezena'});
        await go('/events/1');

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('is taken over from the replaced page', async () => {
        openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await go('/events');
        await screen.findByRole('heading', {level: 1, name: 'Akce'});
        await go('/events/1', {replace: true});

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });
});
