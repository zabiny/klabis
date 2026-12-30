import '@testing-library/jest-dom';
import {useState} from 'react';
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
import {eventFormQueries, inline, input, section, sectionTitles, submittedData} from '../../__mocks__/eventForm';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {EventsPage} from './EventsPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn(), useAuthorizedMutation: vi.fn()}));
vi.mock('../../contexts/authContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/authContext')>()),
    useAuth: () => ({getUser: () => ({memberId: 'M001'}), isAuthenticated: true, login: vi.fn(), logout: vi.fn(), isLoading: false}),
}));
vi.mock('../../contexts/halRouteContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/halRouteContext')>()),
    useHalRoute: () => ({resourceData: {_links: {categoryPresets: {href: '/api/category-presets'}}}}),
}));

const createProperties = [
    {name: 'name', type: 'text', required: true},
    {name: 'eventDate', type: 'date', required: true},
    {name: 'organizer', type: 'text', required: true},
    {name: 'location', type: 'text'},
    {name: 'websiteUrl', type: 'url'},
    {name: 'eventTypeId', type: 'text'},
    {name: 'baseEntryFee', type: 'Money'},
    {name: 'coordinators', type: 'MemberId', multi: true},
    {name: 'deadlines', type: 'date', multi: true},
    {name: 'categories', type: 'CategoryRequest', multi: true},
    {name: 'transportMode', type: 'TransportMode', options: inline(['NONE', 'CLUB_BUS', 'CARPOOL', 'COMBINED']), value: 'NONE'},
    {name: 'busCapacity', type: 'number'},
    {name: 'sharedAccommodationEnabled', type: 'Boolean'},
    {name: 'siUsage', type: 'SiUsage', required: true, options: inline(['NOT_USED', 'OPTIONAL', 'REQUIRED'])},
    {name: 'siRentalAllowed', type: 'Boolean'},
    {name: 'memberInfo', type: 'textarea'},
];

const submit = vi.fn();

const failWith = (error: ApiError) => vi.mocked(useAuthorizedMutation)
    .mockReturnValue({mutate: submit, isPending: false, error} as unknown as ReturnType<typeof useAuthorizedMutation>);

const useRejectingMutation = (rejection: ApiError) => {
    const [error, setError] = useState<ApiError | null>(null);
    return {mutate: () => setError(rejection), isPending: false, error} as unknown as ReturnType<typeof useAuthorizedMutation>;
};

const openForm = async () => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData: {
            _links: {self: {href: '/api/events'}},
            _templates: {createEvent: mockHalFormsTemplate({method: 'POST', target: '/api/events', title: 'Přidat akci', properties: createProperties as never})},
        } as HalResponse,
    }));
    const user = userEvent.setup();
    render(
        <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter initialEntries={['/events']}>
            <HalFormProvider>
                <HalFormsPageLayout>
                    <EventsPage/>
                </HalFormsPageLayout>
            </HalFormProvider>
        </MemoryRouter>
        </QueryClientProvider>,
    );
    await user.click(screen.getByRole('button', {name: 'Přidat akci'}));
    return user;
};

const fill = (label: string, value: string) => fireEvent.change(input(label), {target: {value}});

describe('Event creation form', () => {
    beforeEach(() => {
        submit.mockReset();
        vi.mocked(useAuthorizedQuery).mockImplementation(eventFormQueries(() => ({})) as unknown as typeof useAuthorizedQuery);
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate: submit, isPending: false, error: null} as unknown as ReturnType<typeof useAuthorizedMutation>);
    });

    it('shows the heading "Nová akce", the line about the draft and the basic fields without ranking', async () => {
        await openForm();

        expect(screen.getByRole('heading', {level: 1, name: 'Nová akce'})).toBeInTheDocument();
        expect(screen.getByText('Akce se vytvoří jako Koncept; publikovat ji lze až z detailu.')).toBeInTheDocument();
        expect(sectionTitles()).toEqual([
            'Základní údaje', 'Uzávěrky přihlášek', 'Kategorie', 'Doprava a ubytování', 'Čipy SI', 'Informace pro členy',
        ]);
        for (const label of ['Název akce', 'Datum konání', 'Pořadatel (kód)', 'Místo', 'Web', 'Typ akce', 'Základní startovné']) {
            expect(input(label)).toBeInTheDocument();
        }
        expect(within(section('Základní údaje')).getByText('Vedoucí akce')).toBeInTheDocument();
        expect(screen.queryByText('Žebříček')).not.toBeInTheDocument();
    });

    it('ends with "Zrušit" and "Vytvořit akci"; "Zrušit" returns to the list', async () => {
        const user = await openForm();

        expect(screen.getAllByRole('button').slice(-2).map(b => b.textContent)).toEqual(['Zrušit', 'Vytvořit akci']);

        await user.click(screen.getByRole('button', {name: 'Zrušit'}));
        expect(screen.queryByRole('heading', {name: 'Nová akce'})).not.toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Přidat akci'})).toBeInTheDocument();
    });

    it('submits the values of its fields', async () => {
        const user = await openForm();
        fill('Název akce', 'Závod');
        fill('Datum konání', '2027-03-14');
        fill('Pořadatel (kód)', 'ZBM');
        fill('1. termín', '2027-02-01');
        await user.type(input('Základní startovné'), '250');
        await user.click(within(section('Čipy SI')).getByRole('button', {name: 'Volitelný'}));
        await user.click(screen.getByRole('button', {name: 'Společná'}));
        expect(screen.getByLabelText(/^Kapacita autobusu/)).toBeInTheDocument();
        expect(screen.queryByRole('combobox', {name: /Doprava|SI čipu/})).not.toBeInTheDocument();

        expect(await submittedData(user, 'Vytvořit akci', submit)).toMatchObject({
            deadlines: ['2027-02-01'],
            baseEntryFee: '250 CZK',
            siUsage: 'OPTIONAL',
            transportMode: 'CLUB_BUS',
        });
    });

    it('shows the error of an unchosen SI card policy at the buttons', async () => {
        const user = await openForm();

        await user.click(screen.getByRole('button', {name: 'Vytvořit akci'}));

        expect(await within(section('Čipy SI')).findByText('Povinné pole')).toBeInTheDocument();
        expect(submit).not.toHaveBeenCalled();
    });

    it('shows the error of the deadlines at the deadline fields', async () => {
        failWith(new ApiError(400, {fieldErrors: {deadlines: 'Termíny uzávěrek musí jít po sobě'}}));
        await openForm();

        expect(await within(section('Uzávěrky přihlášek')).findByText('Termíny uzávěrek musí jít po sobě')).toBeInTheDocument();
    });

    it('lists the errors by field labels below the buttons', async () => {
        failWith(new ApiError(400, {
            type: '/errors/validation-failed',
            fieldErrors: {websiteUrl: 'musí být platnou adresou URL'},
        }));
        await openForm();

        const summary = await screen.findByText('Web: musí být platnou adresou URL');
        const submitButton = screen.getByRole('button', {name: 'Vytvořit akci'});
        expect(submitButton.compareDocumentPosition(summary)).toBe(Node.DOCUMENT_POSITION_FOLLOWING);
    });

    it('shows the error of a category, sent as "categories[0].name", at its row only', async () => {
        const rejection = new ApiError(400, {
            type: '/errors/validation-failed',
            fieldErrors: {'categories[0].name': 'Název kategorie je povinný'},
        });
        vi.mocked(useAuthorizedMutation).mockImplementation(() => useRejectingMutation(rejection));
        const user = await openForm();
        fill('Název akce', 'Závod');
        fill('Datum konání', '2027-03-14');
        fill('Pořadatel (kód)', 'ZBM');
        await user.click(within(section('Čipy SI')).getByRole('button', {name: 'Volitelný'}));
        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));

        await user.click(screen.getByRole('button', {name: 'Vytvořit akci'}));
        await screen.findByText('Název kategorie je povinný');

        const row = screen.getByRole('textbox', {name: /^Kategorie/}).closest('tr') as HTMLElement;
        expect(within(row).getByText('Název kategorie je povinný')).toBeInTheDocument();
        expect(screen.getAllByText('Název kategorie je povinný')).toHaveLength(1);
    });

    it('shows the error of a category fee, sent as "categories[1].fee", at its row only', async () => {
        failWith(new ApiError(400, {
            type: '/errors/validation-failed',
            fieldErrors: {'categories[1].fee': 'Neplatná částka'},
        }));
        const user = await openForm();

        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));
        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));

        const rows = screen.getAllByTestId('collection-item');
        expect(within(rows[1]).getByText('Neplatná částka')).toBeInTheDocument();
        expect(screen.getAllByText('Neplatná částka')).toHaveLength(1);
    });
});
