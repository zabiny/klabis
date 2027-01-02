import '@testing-library/jest-dom';
import {fireEvent, render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {ApiError} from '../../api/apiError';
import {useAuthorizedMutation, useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {useHalPageData} from '../../hooks/useHalPageData';
import {eventFormQueries, inline, input, section, sectionTitles, submittedData} from '../../__mocks__/eventForm';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {EventDetailPage} from './EventDetailPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn(), useAuthorizedMutation: vi.fn()}));
vi.mock('../../contexts/halRouteContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/halRouteContext')>()),
    useHalRoute: () => ({resourceData: {_links: {categoryPresets: {href: '/api/category-presets'}}}}),
}));

// Like the real template, it marks the form-required fields although the update is a PATCH.
const updateProperties = [
    {name: 'name', type: 'text', required: true},
    {name: 'eventDate', type: 'date', required: true},
    {name: 'organizer', type: 'text', required: true},
    {name: 'location', type: 'text'},
    {name: 'websiteUrl', type: 'url'},
    {name: 'eventTypeId', type: 'text'},
    {name: 'baseEntryFee', type: 'Money'},
    {name: 'ranking', type: 'text', options: {link: {href: '/api/ranking-options'}}},
    {name: 'coordinators', type: 'MemberId', multi: true, options: {link: {href: '/api/member-options'}}},
    {name: 'deadlines', type: 'date', multi: true},
    {name: 'categories', type: 'CategoryRequest', multi: true},
    {name: 'transportMode', type: 'TransportMode', options: inline(['NONE', 'CLUB_BUS'])},
    {name: 'siUsage', type: 'SiUsage', options: inline(['NOT_USED', 'OPTIONAL']), required: true},
    {name: 'memberInfo', type: 'textarea'},
];

const REGISTRATIONS_HREF = '/api/events/1/registrations';
const registration = (categoryId: string) => ({firstName: 'A', category: {id: categoryId, name: categoryId}});
const registrationList = {
    _embedded: {registrationDtoList: [registration('c1'), registration('c1'), registration('c1'), registration('c2')]},
};

const event = (overrides: Record<string, unknown> = {}, properties: object[] = updateProperties): HalResponse => ({
    name: 'Jarní závod',
    eventDate: '2027-04-15',
    organizer: 'ZBM',
    location: 'Brno',
    websiteUrl: 'https://example.com',
    status: 'ACTIVE',
    ranking: {shortName: 'ŽB', name: 'Žebříček B'},
    baseEntryFee: '20 EUR',
    coordinators: ['42'],
    deadlines: ['2027-04-01', '2027-04-05'],
    categories: [{id: 'c1', name: 'D21'}, {id: 'c2', name: 'H21'}],
    transportMode: 'NONE',
    siUsage: 'OPTIONAL',
    _links: {self: {href: '/api/events/1'}, registrations: {href: REGISTRATIONS_HREF}},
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
                <EventDetailPage/>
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

const fieldBox = (name: string) => screen.getByTestId(`event-field-${name}`);

const save = (user: ReturnType<typeof userEvent.setup>) => submittedData(user, 'Uložit změny', submit);

const removeFirstCategory = async (user: ReturnType<typeof userEvent.setup>) =>
    user.click(within(section('Kategorie')).getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

const ranking = () => screen.getByRole('combobox', {name: 'Žebříček'});

describe('Event edit form', () => {
    beforeEach(() => {
        submit.mockReset();
        rankingOptions = [{value: 'ŽA', prompt: 'Žebříček A'}, {value: 'ŽB', prompt: 'Žebříček B'}];
        vi.mocked(useAuthorizedQuery).mockImplementation(eventFormQueries(() => ({
            '/api/member-options': [{value: '42', prompt: 'Petr Novák'}],
            '/api/ranking-options': rankingOptions,
            [REGISTRATIONS_HREF]: registrationList,
        })) as unknown as typeof useAuthorizedQuery);
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate: submit, isPending: false, error: null} as unknown as ReturnType<typeof useAuthorizedMutation>);
    });

    it('shows the event name as the heading and the line "Úprava akce · <stav>"', async () => {
        await openForm();

        expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod'})).toBeInTheDocument();
        expect(screen.getByText('Úprava akce · Aktivní')).toBeInTheDocument();
        expect(sectionTitles()).toEqual([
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

    it('falls back to the read view when the edit entered from the list is cancelled', async () => {
        const user = renderPage(event(), {pathname: '/events/1', state: {editing: true}});

        await user.click(screen.getByRole('button', {name: 'Zrušit'}));

        expect(screen.queryByText('Úprava akce · Aktivní')).not.toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Upravit'})).toBeInTheDocument();
    });

    it('saves a changed name and keeps the stored ranking and the fee in EUR', async () => {
        const user = await openForm();

        expect(ranking()).toHaveValue('ŽB');
        fireEvent.change(input('Název akce'), {target: {value: 'Podzimní závod'}});

        expect(await save(user)).toMatchObject({
            name: 'Podzimní závod',
            ranking: 'ŽB',
            baseEntryFee: '20 EUR',
        });
    });

    it.each([
        {option: 'ŽA', sent: 'ŽA'},
        {option: '', sent: null},
    ])('saves the chosen ranking "$option"', async ({option, sent}) => {
        const user = await openForm();

        await user.selectOptions(ranking(), option);

        expect((await save(user)).ranking).toBe(sent);
    });

    it('sends the stored ranking when there are no options', async () => {
        rankingOptions = [];
        const user = await openForm();

        expect((await save(user)).ranking).toBe('ŽB');
    });

    it('saves no deadlines after the first one of an existing event is cleared', async () => {
        const user = await openForm();

        fireEvent.change(input('1. termín'), {target: {value: ''}});

        expect((await save(user)).deadlines).toEqual([]);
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

    it('warns about the registrations of a removed category and still saves', async () => {
        const user = await openForm();
        const categories = within(section('Kategorie'));
        expect(categories.queryByRole('alert')).not.toBeInTheDocument();

        await removeFirstCategory(user);

        expect(categories.getByRole('alert')).toHaveTextContent('3 přihlášky bez kategorie');
        expect((await save(user)).categories).toEqual([{id: 'c2', name: 'H21'}]);
    });

    it.each([
        {state: 'are loading', isLoading: true, error: null},
        {state: 'fail to load', isLoading: false, error: new ApiError(500, {})},
    ])('shows no warning and still saves while the registrations $state', async ({isLoading, error}) => {
        const answer = vi.mocked(useAuthorizedQuery).getMockImplementation()!;
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined, options?: never) =>
            url === REGISTRATIONS_HREF ? {data: undefined, isLoading, error} : answer(url as string, options)
        ) as unknown as typeof useAuthorizedQuery);
        const user = await openForm();

        await removeFirstCategory(user);

        expect(within(section('Kategorie')).queryByRole('alert')).not.toBeInTheDocument();
        expect((await save(user)).categories).toEqual([{id: 'c2', name: 'H21'}]);
    });

    it('shows no warning and still saves a DRAFT event without the registrations link', async () => {
        const user = await openForm(event({status: 'DRAFT', _links: {self: {href: '/api/events/1'}}}));

        await removeFirstCategory(user);

        expect(within(section('Kategorie')).queryByRole('alert')).not.toBeInTheDocument();
        expect((await save(user)).categories).toEqual([{id: 'c2', name: 'H21'}]);
    });

    it.each(['Název akce', 'Datum konání', 'Pořadatel (kód)'])(
        'requires "%s" and shows the error at the field', async (label) => {
            const user = await openForm();
            expect(input(label)).toBeRequired();

            fireEvent.change(input(label), {target: {value: ''}});
            await user.click(screen.getByRole('button', {name: 'Uložit změny'}));

            const box = input(label).closest('[data-testid^="event-field-"]') as HTMLElement;
            expect(await within(box).findByText('Povinné pole')).toBeInTheDocument();
            expect(submit).not.toHaveBeenCalled();
        });

    it('stars the required fields', async () => {
        await openForm();

        for (const name of ['name', 'eventDate', 'organizer']) {
            expect(within(fieldBox(name)).getByText('*')).toBeInTheDocument();
        }
        expect(within(fieldBox('siUsage')).getByText('*')).toBeInTheDocument();
        expect(within(fieldBox('location')).queryByText('*')).not.toBeInTheDocument();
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

    it('marks an imported event in the header and at what ORIS owns', async () => {
        await openForm(event({_links: syncLinks}));

        expect(screen.getByText('Importováno z ORIS')).toBeInTheDocument();
        expect(within(fieldBox('name')).getByText('ORIS')).toBeInTheDocument();
        expect(within(fieldBox('baseEntryFee')).getByText('ORIS')).toBeInTheDocument();
        expect(screen.getByRole('textbox', {name: /^Název akce ?\*?$/})).toBeInTheDocument();
    });

    it('marks nothing on an event without the sync link', async () => {
        await openForm();

        expect(screen.queryByText('Importováno z ORIS')).not.toBeInTheDocument();
        expect(screen.queryByText('ORIS')).not.toBeInTheDocument();
    });
});
