import '@testing-library/jest-dom';
import {act, fireEvent, render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {createTestQueryClient, LocationProbe, stubFetch} from '../__mocks__/halDialogTest.tsx';
import {mockHalFormsTemplate} from '../__mocks__/halData';
import {labels} from '../localization';
import HomePage from './HomePage';

const REGISTRATIONS_HREF = '/api/events?registeredBy=me&dateFrom=2026-04-24&sort=eventDate,ASC&size=3'
const DEADLINES_HREF = '/api/events?status=ACTIVE&deadlineWithin=P7D&notRegisteredBy=me&size=5&sort=registrationDeadline,asc&from=dashboard'
const REGISTRATION_HREF = '/api/events/evt-1/registrations/me'

interface EventFixture {
    id: string;
    name: string;
    eventDate: string;
    location?: string;
    editRegistrationTarget?: string;
}

const PROFILE = '/api/members/member-uuid-123'
const threeRegistrations: EventFixture[] = [
    {id: 'evt-1', name: 'Jarní závod', eventDate: '2026-05-01', location: 'Praha'},
    {id: 'evt-2', name: 'Letní kemp', eventDate: '2026-06-15', location: 'Brno'},
    {id: 'evt-3', name: 'Podzimní turnaj', eventDate: '2026-09-10', location: 'Ostrava'},
]

let profileHref: string | undefined;
let dashboardLinks: Record<string, {href: string}>;
let registrations: EventFixture[];
let deadlines: EventFixture[];
let fetchSpy: ReturnType<typeof stubFetch>['fetchSpy'];
let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];
let queryClient: ReturnType<typeof createTestQueryClient>;

const eventList = (events: EventFixture[]) => ({
    _embedded: {eventSummaryResponseList: events.map(event => ({
        name: event.name,
        eventDate: event.eventDate,
        location: event.location,
        deadlines: [],
        _links: {self: {href: `/api/events/${event.id}`}},
        ...(event.editRegistrationTarget && {
            _templates: {editRegistration: mockHalFormsTemplate({method: 'PUT', target: event.editRegistrationTarget, properties: []})},
        }),
    }))},
    page: {size: 5, totalElements: events.length, totalPages: 1, number: 0},
})

const apiResponse = (url: string) => {
    if (url === '/api') {
        return {_links: {events: {href: '/api/events'}, ...(profileHref && {profile: {href: profileHref}})}}
    }
    if (url === '/api/dashboard') return {_links: dashboardLinks}
    if (url === REGISTRATIONS_HREF) return eventList(registrations)
    if (url.startsWith('/api/events?')) return eventList(url === DEADLINES_HREF ? deadlines : [])
    if (url === '/api/events/evt-1') return {name: 'Jarní závod', eventDate: '2026-05-01', deadlines: []}
    return {
        firstName: 'Jana',
        lastName: 'Horáková',
        _links: {self: {href: REGISTRATION_HREF}, event: {href: '/api/events/evt-1'}},
        _templates: {editRegistration: mockHalFormsTemplate({method: 'PUT', target: REGISTRATION_HREF, properties: []})},
    }
}

const requestedUrls = () => fetchSpy.mock.calls.map(([url]) => url)

const renderHomePage = async () => {
    queryClient = createTestQueryClient()
    render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/']}>
                <HomePage/>
                <LocationProbe/>
            </MemoryRouter>
        </QueryClientProvider>
    );
    // every request answered and rendered, so that assertions of absence mean something
    await waitFor(() => expect(queryClient.isFetching()).toBe(0))
    await act(() => new Promise<void>(resolve => setTimeout(resolve, 0)))
};

beforeEach(() => {
    vi.clearAllMocks()
    profileHref = PROFILE
    dashboardLinks = {}
    registrations = []
    deadlines = [];
    ({fetchSpy, writeCalls} = stubFetch(apiResponse))
})

afterEach(() => {
    vi.unstubAllGlobals()
})

describe('HomePage - Regular User Dashboard', () => {
    it('should display my profile quick link', async () => {
        await renderHomePage()
        expect(screen.getByText('Můj profil')).toBeInTheDocument()
    })

    it('should link my profile to member detail page', async () => {
        await renderHomePage()
        const profileLink = screen.getByRole('link', {name: /Můj profil/i})
        expect(profileLink).toHaveAttribute('href', '/members/member-uuid-123')
        expect(profileLink.firstElementChild).toHaveClass('group-hover:border-primary')
    })

    it('should link my profile to the legal guardian profile from the profile link', async () => {
        profileHref = '/api/legal-guardians/u-1'
        await renderHomePage()
        expect(screen.getByRole('link', {name: /Můj profil/i})).toHaveAttribute('href', '/legal-guardians/u-1')
    })

    it('should hide my profile when the root resource has no profile link', async () => {
        profileHref = undefined
        await renderHomePage()
        expect(screen.queryByText('Můj profil')).not.toBeInTheDocument()
    })
})

describe('HomePage - UserDashboard widget: no upcomingRegistrations link', () => {
    it('does not render the "Moje nadcházející akce" section', async () => {
        await renderHomePage()
        expect(screen.queryByText('Moje nadcházející akce')).not.toBeInTheDocument()
    })

    it('does not render "Zobrazit všechny" link', async () => {
        await renderHomePage()
        expect(screen.queryByText('Zobrazit všechny')).not.toBeInTheDocument()
    })
})

describe('HomePage - UserDashboard widget: link present, events returned', () => {
    beforeEach(() => {
        dashboardLinks = {upcomingRegistrations: {href: REGISTRATIONS_HREF}}
        registrations = threeRegistrations
    })

    it('renders the "Moje nadcházející akce" section heading', async () => {
        await renderHomePage()
        expect(screen.getByText('Moje nadcházející akce')).toBeInTheDocument()
    })

    it('renders event names', async () => {
        await renderHomePage()
        expect(screen.getByText('Jarní závod')).toBeInTheDocument()
        expect(screen.getByText('Letní kemp')).toBeInTheDocument()
        expect(screen.getByText('Podzimní turnaj')).toBeInTheDocument()
    })

    it('renders event locations', async () => {
        await renderHomePage()
        expect(screen.getByText('Praha')).toBeInTheDocument()
        expect(screen.getByText('Brno')).toBeInTheDocument()
        expect(screen.getByText('Ostrava')).toBeInTheDocument()
    })

    it('renders "Zobrazit všechny" link pointing to filtered events list', async () => {
        await renderHomePage()
        const link = screen.getByRole('link', {name: /Zobrazit všechny/i})
        expect(link).toBeInTheDocument()
        expect(link).toHaveAttribute('href', '/events?registeredBy=me&time=budouci')
    })

    it('does not render empty-state copy', async () => {
        await renderHomePage()
        expect(screen.queryByText('Žádné nadcházející akce')).not.toBeInTheDocument()
    })

    it('does not render "Prohlédnout nadcházející akce klubu" CTA', async () => {
        await renderHomePage()
        expect(screen.queryByText('Prohlédnout nadcházející akce klubu')).not.toBeInTheDocument()
    })
})

describe('HomePage - UserDashboard widget: edit registration action', () => {
    beforeEach(() => {
        dashboardLinks = {upcomingRegistrations: {href: REGISTRATIONS_HREF}}
        registrations = [
            {id: 'evt-1', name: 'Jarní závod', eventDate: '2026-05-01', location: 'Praha', editRegistrationTarget: REGISTRATION_HREF},
            {id: 'evt-2', name: 'Letní kemp', eventDate: '2026-06-15', location: 'Brno'},
        ]
    })

    const openRegistration = async () => {
        const notPrevented = fireEvent.click(screen.getByRole('button', {name: 'Upravit přihlášku'}))
        await screen.findByRole('dialog', {name: `${labels.dialogTitles.editRegistration} - Jana Horáková`})
        return notPrevented
    }

    it('shows the edit button only for rows with the editRegistration affordance', async () => {
        await renderHomePage()
        expect(screen.getAllByRole('button', {name: 'Upravit přihlášku'})).toHaveLength(1)
    })

    it('opens the registration dialog with the template target and does not navigate', async () => {
        await renderHomePage()
        const notPrevented = await openRegistration()
        expect(notPrevented).toBe(false)
        expect(requestedUrls()).toContain(REGISTRATION_HREF)
        expect(screen.getByTestId('location')).toHaveTextContent(/^\/$/)
    })

    it('refetches the widget data after the dialog reports a change', async () => {
        const user = userEvent.setup()
        await renderHomePage()
        await openRegistration()

        registrations = []
        await user.click(await screen.findByRole('button', {name: labels.events.registrationModal.confirmEdit}))

        await waitFor(() => expect(screen.queryByText('Jarní závod')).not.toBeInTheDocument())
        expect(writeCalls()).toHaveLength(1)
        // the widget's own reload replaces the one every write starts, hence two requests after the first
        expect(requestedUrls().filter(url => url === REGISTRATIONS_HREF)).toHaveLength(3)
    })
})

describe('HomePage - UserDashboard widget: link present, no events (empty state)', () => {
    beforeEach(() => {
        dashboardLinks = {upcomingRegistrations: {href: REGISTRATIONS_HREF}}
    })

    it('renders the "Moje nadcházející akce" section heading', async () => {
        await renderHomePage()
        expect(screen.getByText('Moje nadcházející akce')).toBeInTheDocument()
    })

    it('renders the "Žádné nadcházející akce" empty state message', async () => {
        await renderHomePage()
        expect(screen.getByText('Žádné nadcházející akce')).toBeInTheDocument()
    })

    it('renders "Prohlédnout nadcházející akce klubu" CTA linking to unfiltered future events', async () => {
        await renderHomePage()
        const link = screen.getByRole('link', {name: /Prohlédnout nadcházející akce klubu/i})
        expect(link).toBeInTheDocument()
        expect(link).toHaveAttribute('href', '/events?time=budouci')
    })

    it('does not render "Zobrazit všechny" when no events', async () => {
        await renderHomePage()
        expect(screen.queryByText('Zobrazit všechny')).not.toBeInTheDocument()
    })
})

describe('HomePage - UserDashboard: UpcomingDeadlinesWidget integration', () => {
    it('passes upcomingDeadlinesHref to UpcomingDeadlinesWidget when member profile exists', async () => {
        dashboardLinks = {
            upcomingRegistrations: {href: REGISTRATIONS_HREF},
            upcomingDeadlines: {href: DEADLINES_HREF},
        }
        deadlines = [{id: 'evt-9', name: 'Závod s uzávěrkou', eventDate: '2026-05-20'}]
        await renderHomePage()
        expect(screen.getByText(labels.dashboard.upcomingDeadlinesTitle)).toBeInTheDocument()
        expect(screen.getByText('Závod s uzávěrkou')).toBeInTheDocument()
    })

    it('passes undefined upcomingDeadlinesHref when no member profile', async () => {
        deadlines = [{id: 'evt-9', name: 'Závod s uzávěrkou', eventDate: '2026-05-20'}]
        await renderHomePage()
        expect(screen.queryByText(labels.dashboard.upcomingDeadlinesTitle)).not.toBeInTheDocument()
        expect(requestedUrls().filter(url => url.startsWith('/api/events'))).toEqual([])
    })
})

describe('HomePage - mobile', () => {
    it('keeps the "Můj profil" link shown on small screens', async () => {
        profileHref = '/api/members/me'
        await renderHomePage();

        // jsdom applies no media queries, so visibility can only be read from the classes
        expect(screen.getByRole('link', {name: /Můj profil/}).closest('.hidden')).toBeNull();
    });
});
