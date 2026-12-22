import '@testing-library/jest-dom';
import {fireEvent, render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {ApiError} from '../../api/apiError';
import {HalFormsPageLayout} from '../../components/HalNavigator2/HalFormsPageLayout';
import {HalFormProvider} from '../../contexts/HalFormContext';
import {useAuthorizedMutation, useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {useHalPageData} from '../../hooks/useHalPageData';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {EventDetailPage} from './EventDetailPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn(), useAuthorizedMutation: vi.fn()}));
vi.mock('../../contexts/halRouteContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/halRouteContext')>()),
    useHalRoute: () => ({resourceData: {_links: {categoryPresets: {href: '/api/category-presets'}}}}),
}));

const members = {link: {href: '/api/member-options'}};

const updateProperties = [
    {name: 'name', type: 'text', required: true},
    {name: 'eventDate', type: 'date'},
    {name: 'organizer', type: 'text'},
    {name: 'location', type: 'text'},
    {name: 'websiteUrl', type: 'url'},
    {name: 'eventTypeId', type: 'text'},
    {name: 'baseEntryFee', type: 'EntryFeeRequest'},
    {name: 'ranking', type: 'text', options: {link: {href: '/api/ranking-options'}}},
    {name: 'coordinators', type: 'MemberId', multi: true, options: members},
    {name: 'deadlines', type: 'date', multi: true},
    {name: 'categories', type: 'CategoryRequest', multi: true},
    {name: 'transportMode', type: 'TransportMode', options: {inline: ['NONE', 'CLUB_BUS']}},
    {name: 'siUsage', type: 'SiUsage', options: {inline: ['NOT_USED', 'OPTIONAL']}},
    {name: 'memberInfo', type: 'textarea'},
];

const registration = (categoryId: string) => ({firstName: 'A', category: {id: categoryId, name: categoryId}});

const event = (overrides: Record<string, unknown> = {}, properties: object[] = updateProperties): HalResponse => ({
    name: 'Jarní závod',
    eventDate: '2027-04-15',
    organizer: 'ZBM',
    location: 'Brno',
    websiteUrl: 'https://example.com',
    status: 'ACTIVE',
    ranking: {shortName: 'ŽB', name: 'Žebříček B'},
    coordinators: ['42'],
    deadlines: ['2027-04-01'],
    categories: [{id: 'c1', name: 'D21'}, {id: 'c2', name: 'H21'}],
    transportMode: 'NONE',
    siUsage: 'OPTIONAL',
    _embedded: {registrationDtoList: [registration('c1'), registration('c1'), registration('c1'), registration('c2')]},
    _links: {self: {href: '/api/events/1'}},
    _templates: {updateEvent: mockHalFormsTemplate({method: 'PATCH', target: '/api/events/1', title: 'Upravit', properties: properties as never})},
    ...overrides,
} as HalResponse);

const syncLinks = {self: {href: '/api/events/1'}, sync: {href: '/api/events/1/sync'}};

const submit = vi.fn();
let rankingOptions: Array<{value: string; prompt: string}> = [];

const renderPage = (data: HalResponse, initialEntry: string | {pathname: string; state: unknown} = '/events/1') => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: data}));
    render(
        <QueryClientProvider client={new QueryClient()}>
            <MemoryRouter initialEntries={[initialEntry]}>
                <HalFormProvider>
                    <HalFormsPageLayout>
                        <EventDetailPage/>
                    </HalFormsPageLayout>
                </HalFormProvider>
            </MemoryRouter>
        </QueryClientProvider>,
    );
    return userEvent.setup();
};

const openForm = async (data: HalResponse = event()) => {
    const user = renderPage(data);
    await user.click(screen.getByRole('button', {name: 'Upravit'}));
    return user;
};

const input = (label: string) => screen.getByLabelText(new RegExp(`^${label.replace(/[.()]/g, '\\$&')} ?\\*?$`));

const section = (title: string) => screen.getByRole('heading', {level: 2, name: title}).closest('section') as HTMLElement;

const fieldBox = (name: string) => screen.getByTestId(`event-field-${name}`);

const submittedData = async (user: ReturnType<typeof userEvent.setup>) => {
    await user.click(screen.getByRole('button', {name: 'Uložit změny'}));
    await vi.waitFor(() => expect(submit).toHaveBeenCalled());
    return submit.mock.calls[0][0].data as Record<string, unknown>;
};

describe('Event edit form', () => {
    beforeEach(() => {
        submit.mockReset();
        rankingOptions = [{value: 'ŽA', prompt: 'Žebříček A'}, {value: 'ŽB', prompt: 'Žebříček B'}];
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined, opts?: {select?: (d: unknown) => unknown}) => {
            const raw = url === '/api/category-presets'
                ? {_embedded: {categoryPresetDtoList: [{name: 'Sprint', categories: ['D21']}]}}
                : url === '/api/member-options' ? [{value: '42', prompt: 'Petr Novák'}]
                : url === '/api/ranking-options' ? rankingOptions
                    : url === '/api/event-types' ? {_embedded: {eventTypeDtoList: []}} : undefined;
            return {data: raw && opts?.select ? opts.select(raw) : raw, isLoading: false, error: null};
        }) as unknown as typeof useAuthorizedQuery);
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate: submit, isPending: false, error: null} as unknown as ReturnType<typeof useAuthorizedMutation>);
    });

    it('shows the event name as the heading and the line "Úprava akce · <stav>"', async () => {
        await openForm();

        expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod'})).toBeInTheDocument();
        expect(screen.getByText('Úprava akce · Aktivní')).toBeInTheDocument();
        expect(screen.getAllByRole('heading', {level: 2}).map(h => h.textContent)).toEqual([
            'Základní údaje', 'Uzávěrky přihlášek', 'Kategorie', 'Doprava a ubytování', 'Čipy SI', 'Informace pro členy',
        ]);
        expect(screen.getAllByRole('button').slice(-2).map(b => b.textContent)).toEqual(['Zrušit', 'Uložit změny']);
    });

    it('opens the form without the tabs when entered from the list', () => {
        renderPage(
            event({_links: {self: {href: '/api/events/1'}, registrations: {href: '/api/events/1/registrations'}, transport: {href: '/api/events/1/transport'}}}),
            {pathname: '/events/1', state: {editing: true}},
        );

        expect(screen.getByText('Úprava akce · Aktivní')).toBeInTheDocument();
        expect(screen.queryByRole('tablist')).not.toBeInTheDocument();
        expect(screen.queryByRole('table', {name: /přihlášky/i})).not.toBeInTheDocument();
    });

    it('sends a changed name and keeps the stored ranking', async () => {
        const user = await openForm();

        expect(screen.getByRole('combobox', {name: 'Žebříček'})).toHaveValue('ŽB');
        expect(within(screen.getByRole('combobox', {name: 'Žebříček'})).getByRole('option', {name: 'Žebříček A'})).toBeInTheDocument();
        fireEvent.change(input('Název akce'), {target: {value: 'Podzimní závod'}});

        expect(await submittedData(user)).toMatchObject({name: 'Podzimní závod', ranking: 'ŽB'});
    });

    it('keeps showing and sending the stored ranking when there are no options', async () => {
        rankingOptions = [];
        const user = await openForm();

        expect(screen.getByRole('combobox', {name: 'Žebříček'})).toHaveValue('ŽB');

        expect((await submittedData(user)).ranking).toBe('ŽB');
    });

    it('says that the ranking could not be verified', async () => {
        vi.mocked(useAuthorizedMutation).mockReturnValue({
            mutate: submit,
            isPending: false,
            error: new ApiError(400, {type: '/errors/ranking-not-verified', field: 'ranking'}),
        } as unknown as ReturnType<typeof useAuthorizedMutation>);
        await openForm();

        expect(await within(fieldBox('ranking')).findByText('Žebříček se nepodařilo ověřit')).toBeInTheDocument();
    });

    it('warns with the number of registrations of a removed category and still saves', async () => {
        const user = await openForm();
        const categories = within(section('Kategorie'));
        expect(categories.queryByRole('alert')).not.toBeInTheDocument();

        await user.click(categories.getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

        expect(categories.getByRole('alert')).toHaveTextContent('Odebráním kategorie zůstanou 3 přihlášky bez kategorie (přihlášky se zachovají).');
        expect((await submittedData(user)).categories).toEqual([{id: 'c2', name: 'H21'}]);
    });

    it('warns when a preset replaces the categories', async () => {
        const user = await openForm();

        await user.click(screen.getByRole('button', {name: 'Vybrat ze šablon'}));
        await user.click(screen.getByRole('button', {name: 'Sprint'}));

        expect(within(section('Kategorie')).getByRole('alert')).toHaveTextContent('4 přihlášky');
    });

    it('does not warn when the removed category has no registrations', async () => {
        const user = await openForm(event({_embedded: {registrationDtoList: []}}));

        await user.click(screen.getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

        expect(within(section('Kategorie')).queryByRole('alert')).not.toBeInTheDocument();
    });

    it('shows coordinators read-only when the template makes them read-only', async () => {
        await openForm(event({}, updateProperties.map(p => p.name === 'coordinators' ? {...p, readOnly: true} : p)));

        const coordinators = within(fieldBox('coordinators'));
        expect(coordinators.getByText('Petr Novák')).toBeInTheDocument();
        expect(coordinators.getByText('Vedoucí akce')).toBeInTheDocument();
        expect(coordinators.queryByRole('combobox')).not.toBeInTheDocument();
        expect(coordinators.queryByRole('button')).not.toBeInTheDocument();
        expect(coordinators.queryByText(/coordinators/)).not.toBeInTheDocument();
    });

    it('marks what ORIS owns on an imported event', async () => {
        await openForm(event({_links: syncLinks}));

        expect(screen.getByText('Importováno z ORIS')).toBeInTheDocument();
        for (const name of ['name', 'eventDate', 'organizer', 'location', 'websiteUrl', 'ranking', 'baseEntryFee']) {
            expect(within(fieldBox(name)).getByText('ORIS')).toBeInTheDocument();
        }
        for (const name of ['eventTypeId', 'coordinators', 'transportMode', 'siUsage']) {
            expect(within(fieldBox(name)).queryByText('ORIS')).not.toBeInTheDocument();
        }
        expect(within(section('Uzávěrky přihlášek')).getByText('ORIS')).toBeInTheDocument();
        expect(within(section('Informace pro členy')).queryByText('ORIS')).not.toBeInTheDocument();
        expect(within(section('Kategorie')).getByText('Seznam a názvy kategorií pochází z ORIS; vlastní startovné a ručně přidané kategorie se nesynchronizují.')).toBeInTheDocument();
        expect(screen.getByText('Změna pole označeného „ORIS“ pozastaví synchronizaci, dokud správce nerozhodne.')).toBeInTheDocument();
        // The marker stays out of the accessible name of the input.
        expect(screen.getByRole('textbox', {name: /^Název akce ?\*?$/})).toBeInTheDocument();
    });

    it('marks nothing on an event without the sync link', async () => {
        await openForm();

        expect(screen.queryByText('Importováno z ORIS')).not.toBeInTheDocument();
        expect(screen.queryByText('ORIS')).not.toBeInTheDocument();
        expect(screen.queryByText(/pochází z ORIS/)).not.toBeInTheDocument();
        expect(screen.queryByText(/pozastaví synchronizaci/)).not.toBeInTheDocument();
    });
});
