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

const options = (values: string[]) => ({inline: values});

const createProperties = [
    {name: 'name', type: 'text', required: true},
    {name: 'eventDate', type: 'date', required: true},
    {name: 'organizer', type: 'text', required: true},
    {name: 'location', type: 'text'},
    {name: 'websiteUrl', type: 'url'},
    {name: 'eventTypeId', type: 'text'},
    {name: 'baseEntryFee', type: 'EntryFeeRequest'},
    {name: 'coordinators', type: 'MemberId', multi: true},
    {name: 'deadlines', type: 'date', multi: true},
    {name: 'categories', type: 'CategoryRequest', multi: true},
    {name: 'transportMode', type: 'TransportMode', options: options(['NONE', 'CLUB_BUS', 'CARPOOL', 'COMBINED']), value: 'NONE'},
    {name: 'busCapacity', type: 'number'},
    {name: 'sharedAccommodationEnabled', type: 'Boolean'},
    {name: 'siUsage', type: 'SiUsage', required: true, options: options(['NOT_USED', 'OPTIONAL', 'REQUIRED'])},
    {name: 'siRentalAllowed', type: 'Boolean'},
    {name: 'memberInfo', type: 'textarea'},
];

const submit = vi.fn();

const openForm = async (properties: object[] = createProperties) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData: {
            _links: {self: {href: '/api/events'}},
            _templates: {createEvent: mockHalFormsTemplate({method: 'POST', target: '/api/events', title: 'Přidat akci', properties: properties as never})},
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

const input = (label: string) => screen.getByLabelText(new RegExp(`^${label.replace(/[.()]/g, '\\$&')} ?\\*?$`));

const section = (title: string) => screen.getByRole('heading', {level: 2, name: title}).closest('section') as HTMLElement;

const fillRequired = async (user: ReturnType<typeof userEvent.setup>) => {
    fireEvent.change(input('Název akce'), {target: {value: 'Závod'}});
    fireEvent.change(input('Datum konání'), {target: {value: '2027-03-14'}});
    fireEvent.change(input('Pořadatel (kód)'), {target: {value: 'ZBM'}});
    await user.click(within(section('Čipy SI')).getByRole('button', {name: 'Volitelný'}));
};

const submittedData = async (user: ReturnType<typeof userEvent.setup>) => {
    await user.click(screen.getByRole('button', {name: 'Vytvořit akci'}));
    await vi.waitFor(() => expect(submit).toHaveBeenCalled());
    return submit.mock.calls[0][0].data as Record<string, unknown>;
};

describe('Event creation form', () => {
    beforeEach(() => {
        submit.mockReset();
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined, opts?: {select?: (d: unknown) => unknown}) => {
            const raw = url === '/api/category-presets'
                ? {_embedded: {categoryPresetDtoList: [{name: 'Sprint', categories: ['D21']}]}}
                : url === '/api/event-types' ? {_embedded: {eventTypeDtoList: []}} : undefined;
            return {data: raw && opts?.select ? opts.select(raw) : raw, isLoading: false, error: null};
        }) as unknown as typeof useAuthorizedQuery);
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate: submit, isPending: false, error: null} as unknown as ReturnType<typeof useAuthorizedMutation>);
    });

    it('shows the heading "Nová akce" and the line about the draft', async () => {
        await openForm();

        expect(screen.getByRole('heading', {level: 1, name: 'Nová akce'})).toBeInTheDocument();
        expect(screen.getByText('Akce se vytvoří jako Koncept; publikovat ji lze až z detailu.')).toBeInTheDocument();
    });

    it('shows the six sections in order', async () => {
        await openForm();

        expect(screen.getAllByRole('heading', {level: 2}).map(h => h.textContent)).toEqual([
            'Základní údaje', 'Uzávěrky přihlášek', 'Kategorie', 'Doprava a ubytování', 'Čipy SI', 'Informace pro členy',
        ]);
    });

    it('shows only the sections that have a field', async () => {
        await openForm([{name: 'name', type: 'text'}]);

        expect(screen.getAllByRole('heading', {level: 2}).map(h => h.textContent)).toEqual(['Základní údaje']);
    });

    it('labels the basic fields and offers no ranking', async () => {
        await openForm();

        const basic = within(section('Základní údaje'));
        for (const label of ['Název akce', 'Datum konání', 'Pořadatel (kód)', 'Místo', 'Web', 'Typ akce', 'Základní startovné']) {
            expect(input(label)).toBeInTheDocument();
        }
        expect(basic.getByText('Vedoucí akce')).toBeInTheDocument();
        expect(screen.queryByText('Žebříček')).not.toBeInTheDocument();
    });

    it('ends with "Zrušit" and "Vytvořit akci"; "Zrušit" returns to the list', async () => {
        const user = await openForm();

        const buttons = screen.getAllByRole('button').slice(-2).map(b => b.textContent);
        expect(buttons).toEqual(['Zrušit', 'Vytvořit akci']);

        await user.click(screen.getByRole('button', {name: 'Zrušit'}));
        expect(screen.queryByRole('heading', {name: 'Nová akce'})).not.toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Přidat akci'})).toBeInTheDocument();
    });

    it('opens each deadline only after the previous one is filled and submits the deadlines array', async () => {
        const user = await openForm();
        await fillRequired(user);

        expect(input('2. termín')).toBeDisabled();
        expect(input('3. termín')).toBeDisabled();
        fireEvent.change(input('1. termín'), {target: {value: '2027-02-01'}});
        expect(input('2. termín')).toBeEnabled();
        expect(input('3. termín')).toBeDisabled();
        fireEvent.change(input('2. termín'), {target: {value: '2027-02-10'}});

        expect((await submittedData(user)).deadlines).toEqual(['2027-02-01', '2027-02-10']);
    });

    it('clears the following deadlines together with a cleared one', async () => {
        const user = await openForm();
        await fillRequired(user);
        fireEvent.change(input('1. termín'), {target: {value: '2027-02-01'}});
        fireEvent.change(input('2. termín'), {target: {value: '2027-02-10'}});
        fireEvent.change(input('3. termín'), {target: {value: '2027-02-20'}});

        fireEvent.change(input('1. termín'), {target: {value: ''}});

        expect(input('2. termín')).toHaveValue('');
        expect(input('3. termín')).toHaveValue('');
        expect((await submittedData(user)).deadlines).toEqual([]);
    });

    it('shows the error of the deadlines at the deadline fields', async () => {
        vi.mocked(useAuthorizedMutation).mockReturnValue({
            mutate: submit,
            isPending: false,
            error: new ApiError(400, {fieldErrors: {deadlines: 'Uzávěrky musí jít po sobě'}}),
        } as unknown as ReturnType<typeof useAuthorizedMutation>);
        await openForm();

        expect(await within(section('Uzávěrky přihlášek')).findByText('Uzávěrky musí jít po sobě')).toBeInTheDocument();
    });

    it('sends the base entry fee as an amount in CZK', async () => {
        const user = await openForm();
        await fillRequired(user);
        await user.type(input('Základní startovné'), '250');

        expect((await submittedData(user)).baseEntryFee).toEqual({amount: '250', currency: 'CZK'});
    });

    it('sends null for an empty base entry fee', async () => {
        const user = await openForm();
        await fillRequired(user);

        expect((await submittedData(user)).baseEntryFee).toBeNull();
    });

    it('offers transport and SI card policy as button rows with label', async () => {
        const user = await openForm();

        const transport = within(screen.getByRole('group', {name: 'Doprava'}));
        expect(transport.getByRole('button', {name: 'Bez dopravy'})).toHaveAttribute('aria-pressed', 'true');
        expect(screen.queryByLabelText(/^Kapacita autobusu/)).not.toBeInTheDocument();

        await user.click(transport.getByRole('button', {name: 'Společná'}));
        expect(screen.getByLabelText(/^Kapacita autobusu/)).toBeInTheDocument();
        expect(screen.getByRole('group', {name: 'Použití SI čipu'})).toBeInTheDocument();
        expect(screen.queryByRole('combobox', {name: /Doprava|SI čipu/})).not.toBeInTheDocument();
    });

    it('shows the error of an unchosen SI card policy at the buttons', async () => {
        const user = await openForm();

        await user.click(screen.getByRole('button', {name: 'Vytvořit akci'}));

        expect(await within(section('Čipy SI')).findByText('Povinné pole')).toBeInTheDocument();
        expect(submit).not.toHaveBeenCalled();
    });

    it('edits categories in a table with the preset picker', async () => {
        const user = await openForm();
        const categories = within(section('Kategorie'));

        expect(categories.getByRole('button', {name: 'Vybrat ze šablon'})).toBeInTheDocument();

        await user.click(categories.getByRole('button', {name: 'Přidat kategorii'}));
        expect(categories.getByRole('columnheader', {name: 'Kategorie'})).toBeInTheDocument();
        expect(categories.getByRole('columnheader', {name: 'Vlastní startovné'})).toBeInTheDocument();
        await user.type(categories.getByLabelText(/^Kategorie/), 'H21');
        expect(categories.getByDisplayValue('H21')).toBeInTheDocument();
        await user.click(categories.getByRole('button', {name: 'Odebrat kategorii'}));
        expect(categories.queryByDisplayValue('H21')).not.toBeInTheDocument();
    });

    it('counts the characters of the information for members', async () => {
        const user = await openForm();
        const memberInfo = within(section('Informace pro členy'));

        expect(memberInfo.getByText('0 / 2000')).toBeInTheDocument();
        await user.type(memberInfo.getByRole('textbox'), 'Sraz!');
        expect(memberInfo.getByText('5 / 2000')).toBeInTheDocument();
    });
});
