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
        accommodation: link('/api/events/1/accommodation'),
        registeredList: link('/api/events/1/registered-list'),
        transportList: link('/api/events/1/transport-list'),
        'accommodation-list': link('/api/events/1/accommodation-list'),
        rollCall: link('/api/events/1/roll-call'),
        coordinator: link('/api/members/1'),
    },
    _templates: {
        updateEvent: {method: 'PATCH', target: '/api/events/1', properties: [{name: 'name', type: 'text'}]},
    },
};

const member = {
    firstName: 'Jan',
    lastName: 'Novák',
    registrationNumber: 'ZBM9000',
    active: true,
    _links: {
        self: link('/api/members/1'),
        trainingGroup: link('/api/training-groups/1'),
        legalGuardianGroup: link('/api/legal-guardian-groups/1'),
        feeHistory: link('/api/members/1/fee-history'),
    },
    _templates: {
        updateMember: {method: 'PATCH', target: '/api/members/1', properties: [{name: 'firstName', type: 'text'}]},
    },
};

const group = (href: string, name: string) => ({id: '1', name, _links: {self: link(href)}});

const freeGroup = group('/api/groups/1', 'Žáci A');
const trainingGroup = group('/api/training-groups/1', 'Dorost');
const familyGroup = {
    ...group('/api/legal-guardian-groups/1', 'Rodina Nováků'),
    minors: [{memberId: '1', firstName: 'Jan', lastName: 'Novák', _links: {member: link('/api/members/1')}}],
};

const feeType = {
    id: '1',
    name: 'Dospělí',
    yearlyFee: '1200 CZK',
    _links: {self: link('/api/membership-fee-types/1'), rules: link('/api/membership-fee-types/1/rules')},
};

const feeGroup = {
    id: '1',
    name: 'Dospělí 2027',
    yearlyFee: '1200 CZK',
    status: 'FROZEN',
    _links: {
        self: link('/api/membership-fee-groups/1'),
        rules: link('/api/membership-fee-groups/1/rules'),
        sourceType: link('/api/membership-fee-types/1'),
    },
};

const feeGroupWithoutType = {
    ...feeGroup,
    name: 'Junioři 2027',
    _links: {self: link('/api/membership-fee-groups/2'), rules: link('/api/membership-fee-groups/1/rules')},
};

const campaign = {
    id: '1',
    year: 2027,
    votingDeadline: '2027-03-31',
    _links: {self: link('/api/fee-selection-campaigns/1'), levels: link('/api/fee-selection-campaigns/1/groups')},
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
        case '/api/events/1/accommodation':
            return {totals: {count: 0}, members: [], _links: {self: link(url)}};
        case '/api/events/1/registered-list':
            return collection(url, 'registeredListItemDtoList');
        case '/api/events/1/transport-list':
            return {count: 0, rows: [], _links: {self: link(url)}};
        case '/api/events/1/accommodation-list':
            return collection(url, 'accommodationListItemDtoList');
        case '/api/events/1/roll-call':
            return collection(url, 'rollCallItemDtoList');
        case '/api/event-types':
            return collection(url, 'eventTypeDtoList');
        case '/api/members':
            return collection(url, 'memberSummaryResponseList', [{...member, _links: {self: link('/api/members/1')}}]);
        case '/api/members/1':
            return member;
        case '/api/groups':
            return collection(url, 'groupSummaryResponseList', [freeGroup]);
        case '/api/groups/1':
            return freeGroup;
        case '/api/invitations/pending':
            return collection(url, 'pendingInvitationResponseList');
        case '/api/training-groups':
            return collection(url, 'trainingGroupSummaryResponseList', [trainingGroup]);
        case '/api/training-groups/1':
            return trainingGroup;
        case '/api/legal-guardian-groups':
            return collection(url, 'legalGuardianGroupSummaryResponseList', [familyGroup]);
        case '/api/legal-guardian-groups/1':
            return familyGroup;
        case '/api/membership-fee-types':
            return {
                ...collection(url, 'membershipFeeTypeSummaryResponseList', [feeType]),
                _links: {self: link(url), pastCampaigns: link('/api/fee-selection-campaigns')},
            };
        case '/api/membership-fee-types/1':
            return feeType;
        case '/api/membership-fee-types/1/rules':
        case '/api/membership-fee-groups/1/rules':
            return collection(url, 'paymentRuleResponseList');
        case '/api/membership-fee-groups/1':
            return feeGroup;
        case '/api/membership-fee-groups/2':
            return feeGroupWithoutType;
        case '/api/fee-selection-campaigns':
            return collection(url, 'feeSelectionCampaignSummaryResponseList', [campaign]);
        case '/api/fee-selection-campaigns/1':
            return campaign;
        case '/api/fee-selection-campaigns/1/groups':
            return collection(url, 'membershipFeeGroupResponseList', [{...feeGroup, memberCount: 0}]);
        case '/api/members/1/fee-history':
            return {assignments: [], _links: {self: link(url), member: link('/api/members/1')}};
        case '/api/members/2/fee-history':
            return {assignments: [], _links: {self: link(url), member: link('/api/members/2')}};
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

const pageHeading = (name: string) => screen.findByRole('heading', {level: 1, name});
const eventHeading = () => pageHeading('Jarní závod');
const memberHeading = () => pageHeading('Jan Novák');
const backLink = (name: string) => screen.getByRole('link', {name});

const openEventFromMarchCalendar = async () => {
    const user = openApp('/calendar-items');
    await user.click(await screen.findByRole('button', {name: 'Následující měsíc'}));
    await user.click(await screen.findByText('Jarní závod'));
    await eventHeading();
    return user;
};

const openMemberFromEventFromCalendar = async () => {
    const user = await openEventFromMarchCalendar();
    await user.click(await screen.findByRole('link', {name: 'Jan Novák'}));
    await memberHeading();
    return user;
};

const groupPages = [
    {listPath: '/groups', listTitle: 'Skupiny', name: 'Žáci A'},
    {listPath: '/training-groups', listTitle: 'Tréninkové skupiny', name: 'Dorost'},
    {listPath: '/legal-guardian-groups', listTitle: 'Zákonní zástupci', name: 'Rodina Nováků'},
];

const eventLists = [
    {path: '/events/1/registered-list', title: 'Seznam přihlášených', tab: undefined, eventPath: '/events/1'},
    {path: '/events/1/transport-list', title: 'Seznam na dopravu', tab: 'Doprava', eventPath: '/events/1?tab=transport'},
    {path: '/events/1/accommodation-list', title: 'Seznam pro ubytování', tab: 'Ubytování', eventPath: '/events/1?tab=accommodation'},
    {path: '/events/1/roll-call', title: 'Prezenčka', tab: undefined, eventPath: '/events/1'},
];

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

    it('returns to the filtered member list', async () => {
        const user = openApp('/members');
        await user.type(await screen.findByRole('textbox', {name: 'Hledat člena'}), 'novák');
        await vi.waitFor(() => expect(vi.mocked(authorizedFetch).mock.calls.some(([url]) => String(url).includes('q=nov')))
            .toBe(true));
        await user.click(await screen.findByRole('cell', {name: 'ZBM9000'}));
        await memberHeading();

        await user.click(backLink('← Členové'));

        expect(await screen.findByRole('textbox', {name: 'Hledat člena'})).toHaveValue('novák');
    });

    it('leads to the member list when the member is opened directly, also in edit mode', async () => {
        const user = openApp('/members/1');
        await memberHeading();
        expect(backLink('← Členové')).toHaveAttribute('href', '/members');

        await user.click(screen.getByRole('button', {name: 'Upravit profil'}));
        await screen.findByRole('button', {name: 'Uložit změny'});

        expect(backLink('← Členové')).toHaveAttribute('href', '/members');
    });

    it('is named after the group the member is opened from', async () => {
        const user = openApp('/legal-guardian-groups/1');
        await user.click(await screen.findByRole('link', {name: 'Jan Novák'}));
        await memberHeading();

        await user.click(backLink('← Rodina Nováků'));

        await pageHeading('Rodina Nováků');
        expect(backLink('← Zákonní zástupci')).toBeInTheDocument();
    });

    it.each([
        {button: 'Tréninková skupina', heading: 'Dorost'},
        {button: 'Zákonní zástupci', heading: 'Rodina Nováků'},
    ])('is named after the member on the group opened from them: $heading', async ({button, heading}) => {
        const user = openApp('/members/1');
        await memberHeading();

        await user.click(screen.getByRole('button', {name: button}));
        await pageHeading(heading);

        expect(backLink('← Jan Novák')).toHaveAttribute('href', '/members/1');
    });

    it('returns step by step by the back link', async () => {
        const user = await openMemberFromEventFromCalendar();

        await user.click(backLink('← Jarní závod'));
        await eventHeading();
        await user.click(backLink('← Kalendář'));

        expect(await screen.findByRole('heading', {name: 'březen 2027'})).toBeInTheDocument();
    });

    it('is kept when the user returns step by step by the browser', async () => {
        await openMemberFromEventFromCalendar();

        await go(-1);

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it.each(groupPages)('leads to the parent list when the group $name is opened directly', async ({listPath, listTitle, name}) => {
        openApp(`${listPath}/1`);
        await pageHeading(name);

        expect(backLink(`← ${listTitle}`)).toHaveAttribute('href', listPath);
    });

    it.each(groupPages)('offers the list $listPath and the group $name as origins', async ({listPath, listTitle, name}) => {
        openApp(listPath);
        await screen.findByRole('cell', {name});

        await go('/events/1');
        await eventHeading();
        expect(backLink(`← ${listTitle}`)).toHaveAttribute('href', listPath);

        await go(`${listPath}/1`);
        await pageHeading(name);
        expect(backLink('← Jarní závod')).toBeInTheDocument();

        await go('/events/1');
        await eventHeading();
        expect(backLink(`← ${name}`)).toHaveAttribute('href', `${listPath}/1`);
    });

    it.each(eventLists)('leads to the event when its page $title is opened directly', async ({path, title}) => {
        const user = openApp(path);
        await pageHeading(title);

        await user.click(await screen.findByRole('link', {name: '← Jarní závod'}));

        await eventHeading();
    });

    it.each(eventLists)('returns from the page $title to the event as it was left', async ({title, tab, eventPath}) => {
        const user = await openEventFromMarchCalendar();
        if (tab) await user.click(screen.getByRole('tab', {name: tab}));
        await user.click(await screen.findByRole('link', {name: title}));
        await pageHeading(title);
        expect(backLink('← Jarní závod')).toHaveAttribute('href', eventPath);

        await user.click(backLink('← Jarní závod'));

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it.each(eventLists)('offers the page $title as an origin', async ({path, title}) => {
        openApp(path);
        await pageHeading(title);

        await go('/events/1');

        await eventHeading();
        expect(backLink(`← ${title}`)).toHaveAttribute('href', path);
    });

    it.each(eventLists)('does not offer the page $title that could not be displayed', async ({path}) => {
        openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await go(path.replace('/1/', '/404/'));
        await screen.findByRole('heading', {name: 'Stránka nenalezena'});
        await go('/events/1');

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });

    it('returns from a fee group to the fee type it was opened from', async () => {
        const user = openApp('/membership-fee-types/1');
        await screen.findByText('Název typu příspěvku');

        await go('/membership-fee-groups/1');
        await pageHeading('Dospělí 2027');
        await user.click(backLink('← Dospělí'));

        await screen.findByText('Název typu příspěvku');
        expect(backLink('← Členské příspěvky')).toHaveAttribute('href', '/membership-fee-types');
    });

    it('leads from a fee group opened directly to its fee type, which keeps its own parent', async () => {
        const user = openApp('/membership-fee-groups/1');
        await pageHeading('Dospělí 2027');
        expect(backLink('← Typ členského příspěvku')).toHaveAttribute('href', '/membership-fee-types/1');

        await user.click(backLink('← Typ členského příspěvku'));

        await screen.findByText('Název typu příspěvku');
        expect(backLink('← Členské příspěvky')).toHaveAttribute('href', '/membership-fee-types');
    });

    it('leads from a fee group without a fee type to the membership fees page', async () => {
        openApp('/membership-fee-groups/2');
        await pageHeading('Junioři 2027');

        expect(backLink('← Členské příspěvky')).toHaveAttribute('href', '/membership-fee-types');
    });

    it('returns step by step from a fee group through a campaign to the membership fees page', async () => {
        const user = openApp('/membership-fee-types');
        await user.click(await screen.findByRole('link', {name: '2027'}));
        await pageHeading('2027');
        await user.click(await screen.findByRole('link', {name: 'Dospělí 2027'}));
        await pageHeading('Dospělí 2027');

        await user.click(backLink('← 2027'));
        await pageHeading('2027');
        await user.click(backLink('← Členské příspěvky'));

        await pageHeading('Členské příspěvky');
    });

    it('leads from a campaign opened directly to the membership fees page', async () => {
        openApp('/fee-selection-campaigns/1');
        await pageHeading('2027');

        expect(backLink('← Členské příspěvky')).toHaveAttribute('href', '/membership-fee-types');
    });

    it('returns from the fee history to the member it was opened from', async () => {
        const user = openApp('/members/1');
        await memberHeading();
        await user.click(screen.getByRole('button', {name: 'Členské příspěvky'}));
        await pageHeading('Členské příspěvky');

        await user.click(backLink('← Jan Novák'));

        await memberHeading();
        expect(backLink('← Členové')).toBeInTheDocument();
    });

    it('leads from the fee history opened directly to the member', async () => {
        openApp('/members/1/fee-history');

        expect(await screen.findByRole('link', {name: '← Jan Novák'})).toHaveAttribute('href', '/members/1');
    });

    it('leads from the fee history to a member that cannot be loaded', async () => {
        openApp('/members/2/fee-history');

        expect(await screen.findByRole('link', {name: '← Detail člena'})).toHaveAttribute('href', '/members/2');
    });

    it('leads from the fee history of a member that cannot be loaded to the known origin', async () => {
        openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await go('/members/2/fee-history');
        await pageHeading('Členské příspěvky');

        expect(backLink('← Kalendář')).toHaveAttribute('href', '/calendar-items');
    });
});
