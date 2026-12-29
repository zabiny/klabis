import '@testing-library/jest-dom';
import React, {act, StrictMode} from 'react';
import {render, screen, within} from '@testing-library/react';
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
import {labels} from '../localization';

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

const otherMember = {
    ...member,
    firstName: 'Eva',
    lastName: 'Dvořáková',
    _links: {self: link('/api/members/3')},
    _templates: {
        updateMember: {method: 'PATCH', target: '/api/members/3', properties: [{name: 'firstName', type: 'text'}]},
    },
};

const group = (href: string, name: string) => ({id: '1', name, _links: {self: link(href)}});

const deletion = (target: string) => ({method: 'DELETE', target, properties: []});

const freeGroup = {
    ...group('/api/groups/1', 'Žáci A'),
    _templates: {
        deleteGroup: deletion('/api/groups/1'),
        removeGroupMember: deletion('/api/groups/1/members/1'),
    },
};
const trainingGroup = {
    ...group('/api/training-groups/1', 'Dorost'),
    _templates: {deleteTrainingGroup: deletion('/api/training-groups/1')},
};
const familyGroup = {
    ...group('/api/legal-guardian-groups/1', 'Rodina Nováků'),
    minors: [{memberId: '1', firstName: 'Jan', lastName: 'Novák', _links: {member: link('/api/members/1')}}],
};

const feeType = {
    id: '1',
    name: 'Dospělí',
    yearlyFee: '1200 CZK',
    _links: {self: link('/api/membership-fee-types/1'), rules: link('/api/membership-fee-types/1/rules')},
    _templates: {deleteFeeType: deletion('/api/membership-fee-types/1')},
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

const job = {id: 'some-job', _links: {self: link('/api/scheduled-jobs/some-job')}};

const failingEndpoints = new Set<string>();

const respond = (url: string): unknown => {
    const {pathname, searchParams} = new URL(toApiHref(url), 'http://localhost');
    if (failingEndpoints.has(pathname)) return undefined;
    switch (pathname) {
        case '/api':
            return {
                _links: {
                    events: link('/api/events'),
                    calendar: link('/api/calendar-items'),
                    notificationFeed: link('/api/notifications'),
                    settings: link('/api/settings'),
                    syncOverview: link('/api/sync/attempts'),
                    scheduledJobs: link('/api/scheduled-jobs'),
                    // no entry of the real menu leads to a page with a back link, so "Finance" points to one here
                    account: link('/api/members/1'),
                    disciplines: link('/api/disciplines'),
                    'event-types': link('/api/event-types'),
                    'category-presets': link('/api/category-presets'),
                },
            };
        case '/api/dashboard':
            return {_links: {upcomingRegistrations: link('/api/events?registeredBy=me')}};
        case '/api/calendar-items/c1':
            return {name: 'Schůze klubu', startDate: '2027-02-10', endDate: '2027-02-10', _links: {self: link(url)}};
        case '/api/events/1/registration-management':
            return {rows: [], groupFilters: [], _links: {self: link(url)}};
        case '/api/legal-guardians/1':
            return {firstName: 'Eva', lastName: 'Nováková', _links: {self: link(url)}};
        case '/api/members/1/account':
            return {balance: '0 CZK', _links: {self: link(url)}};
        case '/api/attendance-overview':
            return collection(url, 'attendanceOverviewRowDtoList');
        case '/api/sync/attempts':
            return collection(url, 'entityModelSyncAttemptResponseList');
        case '/api/tags':
            return collection(url, 'tagResponseList');
        case '/api/notifications':
            return collection(url, 'notificationDtoList');
        case '/api/settings':
            return {preferences: [], minors: [], pushAvailable: false, _links: {self: link(url)}};
        case '/api/scheduled-jobs':
            return collection(url, 'scheduledJobResponseList', [job]);
        case '/api/disciplines':
            return collection(url, 'disciplineDtoList', [{id: '1', name: 'Sprint', _links: {self: link('/api/disciplines/1')}}]);
        case '/api/category-presets':
            return collection(url, 'categoryPresetDtoList', [{id: '1', name: 'Žactvo', _links: {self: link('/api/category-presets/1')}}]);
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
            return collection(url, 'eventTypeDtoList', [{id: '1', name: 'Trénink', _links: {self: link('/api/event-types/1')}}]);
        case '/api/members':
            return collection(url, 'memberSummaryResponseList', [{...member, _links: {self: link('/api/members/1')}}]);
        case '/api/members/1':
            return member;
        case '/api/members/3':
            return otherMember;
        case '/api/groups':
            return collection(url, 'groupSummaryResponseList', [freeGroup]);
        case '/api/groups/1':
            return freeGroup;
        case '/api/groups/1/members/1':
            return {};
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

const openApp = (path: string, authValue = auth) => {
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
    render(
        <StrictMode>
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[path]}>
                    <AuthContext.Provider value={authValue}>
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

const heading = (name: string) => () => pageHeading(name);
const cell = (name: string) => () => screen.findByRole('cell', {name});

const tabFailed = () => screen.findByText('Data se nepodařilo načíst.');

const otherPages = [
    {path: '/', api: '/api', title: 'Domů', shown: () => screen.findByRole('heading', {name: 'Moje nadcházející akce'})},
    {path: '/index.html', api: '/api', title: 'Domů', shown: () => screen.findByRole('heading', {name: 'Moje nadcházející akce'})},
    {path: '/notifications', api: '/api/notifications', title: 'Notifikace', shown: heading('Notifikace')},
    {path: '/settings/notifications', api: '/api/settings', title: 'Nastavení', shown: heading('Nastavení')},
    {path: '/sync/attempts', api: '/api/sync/attempts', title: 'Synchronizace', shown: heading('Synchronizace')},
    {path: '/attendance-overview', api: '/api/attendance-overview', title: 'Přehled účasti', shown: heading('Přehled účasti')},
    {path: '/members/1/account', api: '/api/members/1/account', title: 'Finance', shown: heading('Finance')},
    {path: '/calendar-items/c1', api: '/api/calendar-items/c1', title: 'Schůze klubu', shown: heading('Schůze klubu')},
    {path: '/events/1/registration-management', api: '/api/events/1/registration-management', title: 'Správa přihlášek', shown: heading('Správa přihlášek')},
    {path: '/legal-guardians/1', api: '/api/legal-guardians/1', title: 'Eva Nováková', shown: heading('Eva Nováková')},
    {path: '/tags', api: '/api/tags', title: 'Štítky', shown: heading('Štítky')},
    {path: '/application-management', api: '/api/scheduled-jobs', title: 'Správa aplikace', shown: cell('some-job')},
    {path: '/event-settings/disciplines', api: '/api/disciplines', title: 'Disciplíny', shown: cell('Sprint'), failed: tabFailed},
    {path: '/event-settings/event-types', api: '/api/event-types', title: 'Typy akcí', shown: cell('Trénink'), failed: tabFailed},
    {path: '/event-settings/category-presets', api: '/api/category-presets', title: 'Šablony kategorií', shown: cell('Žactvo'), failed: tabFailed},
];

const apiResponse = async (url: string | URL) => {
    const body = respond(String(url));
    if (body === undefined) throw new ApiError(404);
    return createMockResponse(body);
};

describe('Back link', () => {
    beforeEach(() => {
        failingEndpoints.clear();
        vi.mocked(authorizedFetch).mockImplementation(apiResponse);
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

    it('stays the same after the query of the event is pushed as a new history position', async () => {
        await openEventFromMarchCalendar();

        await go('/events/1?tab=transport');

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

    it('does not carry the edit mode of one member over to another', async () => {
        const user = openApp('/members/3');
        await pageHeading('Eva Dvořáková');
        await go('/members/1');
        await memberHeading();
        await user.click(screen.getByRole('button', {name: 'Upravit profil'}));
        await screen.findByRole('button', {name: 'Uložit změny'});

        await user.click(backLink('← Eva Dvořáková'));

        await pageHeading('Eva Dvořáková');
        expect(screen.queryByRole('button', {name: 'Uložit změny'})).not.toBeInTheDocument();
        await user.click(screen.getByRole('button', {name: 'Upravit profil'}));
        expect(await screen.findByDisplayValue('Eva')).toBeInTheDocument();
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

    it.each([
        {path: '/groups/1', record: 'Žáci A', button: 'Smazat skupinu', confirm: 'Smazat skupinu', list: 'Skupiny'},
        {path: '/groups/1', record: 'Žáci A', button: 'Opustit skupinu', confirm: 'Opustit skupinu', list: 'Skupiny'},
        {path: '/training-groups/1', record: 'Dorost', button: 'Smazat tréninkovou skupinu', confirm: 'Smazat skupinu', list: 'Tréninkové skupiny'},
        {path: '/membership-fee-types/1', record: undefined, button: 'Smazat typ členského příspěvku', confirm: 'Smazat typ příspěvku', list: 'Členské příspěvky'},
    ])('leaves no history position of the record after "$button"', async ({path, record, button, confirm, list}) => {
        const user = openApp('/events/1');
        await eventHeading();
        await go(path);
        if (record) await pageHeading(record);

        await user.click(await screen.findByRole('button', {name: button}));
        await user.click(await within(await screen.findByRole('dialog')).findByRole('button', {name: confirm}));
        await pageHeading(list);
        await go(-1);

        await eventHeading();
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

    it('is named after the home page when the event is opened from it', async () => {
        const user = openApp('/');
        await user.click((await screen.findAllByText('Jarní závod'))[0]);
        await eventHeading();

        expect(backLink('← Domů')).toHaveAttribute('href', '/');
    });

    it('skips an error page opened from the home page', async () => {
        openApp('/');
        await screen.findByRole('heading', {name: 'Moje nadcházející akce'});

        await go('/events/404');
        await screen.findByRole('heading', {name: 'Stránka nenalezena'});
        await go('/events/1');

        await eventHeading();
        expect(backLink('← Domů')).toBeInTheDocument();
    });

    it.each(otherPages)('offers the page $path as an origin named $title', async ({path, title, shown}) => {
        openApp(path);
        await shown();

        await go('/events/1');

        await eventHeading();
        expect(backLink(`← ${title}`)).toHaveAttribute('href', path);
    });

    it.each(otherPages.filter(({api}) => api !== '/api'))('does not offer the page $path when its data fails to load', async ({path, api, failed}) => {
        failingEndpoints.add(api);
        openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await go(path);
        await (failed ?? (() => screen.findByRole('heading', {name: 'Stránka nenalezena'})))();
        await go('/events/1');

        await eventHeading();
        expect(backLink('← Kalendář')).toBeInTheDocument();
    });
});

describe('Back link after the user name in the header', () => {
    beforeEach(() => {
        failingEndpoints.clear();
        vi.mocked(authorizedFetch).mockImplementation(async (url) => String(url) === '/api'
            ? createMockResponse({_links: {calendar: link('/api/calendar-items'), profile: link('/api/members/1')}})
            : apiResponse(url));
    });

    it('leads to the parent page, not to the page the user left', async () => {
        const user = openApp('/calendar-items', {
            ...auth,
            getUser: () => ({firstName: 'Jan', lastName: 'Novák', userName: 'ZBM9000', id: 1, memberId: '1'}),
        });
        await screen.findByText('Zimní závod');

        await user.click(await screen.findByTitle(labels.ui.showMemberDetails));
        await memberHeading();

        expect(backLink('← Členové')).toHaveAttribute('href', '/members');
    });
});

describe.each([
    {menu: 'bottom navigation', largeScreen: false},
    {menu: 'sidebar', largeScreen: true},
])('Back link after the main menu ($menu)', ({largeScreen}) => {
    const defaultMatchMedia = vi.mocked(window.matchMedia).getMockImplementation()!;

    beforeEach(() => {
        failingEndpoints.clear();
        vi.mocked(authorizedFetch).mockImplementation(apiResponse);
        vi.mocked(window.matchMedia).mockImplementation((query) => ({
            ...defaultMatchMedia(query),
            matches: largeScreen && query === '(min-width: 768px)',
        }));
    });

    afterEach(() => {
        vi.mocked(window.matchMedia).mockImplementation(defaultMatchMedia);
    });

    const openFromMenu = async (user: ReturnType<typeof userEvent.setup>, item: string) =>
        user.click(await screen.findByRole('link', {name: item}));

    it('leads to the parent page, not to the page the user left', async () => {
        const user = openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await openFromMenu(user, 'Finance');
        await memberHeading();

        expect(backLink('← Členové')).toHaveAttribute('href', '/members');
    });

    it('forgets the origin of the open page, which keeps its name', async () => {
        const user = await openMemberFromEventFromCalendar();

        await openFromMenu(user, 'Finance');

        expect(backLink('← Členové')).toHaveAttribute('href', '/members');
        await go('/events/1');
        await eventHeading();
        expect(backLink('← Jan Novák')).toBeInTheDocument();
    });

    it('is not passed on through a page that could not be displayed', async () => {
        failingEndpoints.add('/api/events');
        const user = openApp('/calendar-items');
        await screen.findByText('Zimní závod');

        await openFromMenu(user, 'Akce');
        await screen.findByRole('heading', {name: 'Stránka nenalezena'});
        await go('/events/1');

        await eventHeading();
        expect(backLink('← Akce')).toHaveAttribute('href', '/events');
    });

    it('keeps the links of the positions before it for the browser back button', async () => {
        const user = await openMemberFromEventFromCalendar();
        await openFromMenu(user, 'Akce');
        await pageHeading('Akce');

        await go(-1);

        await memberHeading();
        expect(backLink('← Jarní závod')).toBeInTheDocument();
    });
});

