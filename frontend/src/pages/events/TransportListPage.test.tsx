import '@testing-library/jest-dom';
import {render, screen, fireEvent, waitFor, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {TransportListPage} from './TransportListPage';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {authorizedFetch} from '../../api/authorizedFetch';

vi.mock('react-router-dom', async () => {
    const actual = await vi.importActual('react-router-dom');
    return {
        ...actual,
        useParams: () => ({id: '42'}),
    };
});

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn(),
}));

vi.mock('../ErrorPage', () => ({
    ErrorPage: ({error}: {error?: {status?: number; message?: string} | null}) => (
        <div data-testid="error-page" data-status={error?.status}>
            {error?.status === 403
                ? <div data-testid="forbidden-page">Přístup odepřen</div>
                : <div>{error?.message}</div>
            }
        </div>
    ),
}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

vi.mock('../../api/authorizedFetch', async () => {
    const actual = await vi.importActual('../../api/authorizedFetch');
    return {
        ...actual,
        authorizedFetch: vi.fn(),
    };
});

const EVENT_URL = '/api/events/42';
const LIST_URL = '/api/events/42/transport-list';

const eventData = {
    name: 'Jarní závod 2025',
    _links: {self: {href: EVENT_URL}, transportList: {href: LIST_URL}},
};

const setup = (list: unknown, event: unknown = eventData) => {
    vi.mocked(useAuthorizedQuery).mockImplementation((url: string | undefined) => ({
        data: url?.includes('transport-list') ? list : event,
        isLoading: false,
        error: null,
    }) as unknown as ReturnType<typeof useAuthorizedQuery>);
};

const renderPage = () => {
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/events/42/transport-list']}>
                <TransportListPage/>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('TransportListPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('renders heading, event name, back link, count and buttons', () => {
        setup({count: 2, rows: []});
        renderPage();
        expect(screen.getByRole('heading', {name: 'Seznam na dopravu'})).toBeInTheDocument();
        expect(screen.getByText('Jarní závod 2025')).toBeInTheDocument();
        expect(screen.getByText('Počet osob: 2')).toBeInTheDocument();
        expect(screen.getByRole('link', {name: '← Jarní závod 2025'})).toHaveAttribute('href', '/events/42');
        expect(screen.getByRole('button', {name: /tisknout/i})).toBeInTheDocument();
        expect(screen.getByRole('button', {name: /stáhnout csv/i})).toBeInTheDocument();
    });

    it('renders column headers and rows', () => {
        setup({count: 1, rows: [{firstName: 'Jana', lastName: 'Nováková', telephone: '+420777111222'}]});
        renderPage();
        for (const name of ['Jméno', 'Příjmení', 'Telefon']) {
            expect(screen.getByRole('columnheader', {name})).toBeInTheDocument();
        }
        for (const text of ['Jana', 'Nováková', '+420777111222']) {
            expect(screen.getByRole('cell', {name: text})).toBeInTheDocument();
        }
    });

    it('lists seated members in main list and substitutes in a separate section in API order', () => {
        setup({
            count: 2,
            rows: [
                {firstName: 'Zdena', lastName: 'Zelená', telephone: '111', substitute: false},
                {firstName: 'Adam', lastName: 'Bílý', telephone: '222', substitute: false},
                {firstName: 'Petr', lastName: 'Novák', telephone: '333', substitute: true},
                {firstName: 'Eva', lastName: 'Černá', telephone: '444', substitute: true},
            ],
        });
        renderPage();

        expect(screen.getByText('Počet osob: 2')).toBeInTheDocument();
        const section = screen.getByRole('region', {name: 'Náhradníci'});
        const main = screen.getAllByRole('table')[0];
        expect(within(main).getAllByRole('row').slice(1).map(r => r.textContent))
            .toEqual(['ZdenaZelená111', 'AdamBílý222']);
        expect(within(section).getAllByRole('row').slice(1).map(r => r.textContent))
            .toEqual(['PetrNovák333', 'EvaČerná444']);
    });

    it('does not render Náhradníci section without substitutes', () => {
        setup({count: 1, rows: [{firstName: 'Jana', lastName: 'Nováková', telephone: '1', substitute: false}]});
        renderPage();
        expect(screen.queryByText('Náhradníci')).not.toBeInTheDocument();
    });

    it('shows forbidden page when event offers no transportList link', () => {
        setup({count: 0, rows: []}, {name: 'X', _links: {self: {href: EVENT_URL}}});
        renderPage();
        expect(screen.getByTestId('forbidden-page')).toBeInTheDocument();
    });

    describe('grouped by cars', () => {
        const carEvent = {...eventData, transportMode: 'COMBINED'};
        const groupedList = {
            count: 3,
            rows: [
                {firstName: 'Petr', lastName: 'Novák', telephone: '111', substitute: false, group: 'CAR', driverName: 'Petr Novák'},
                {firstName: 'Alena', lastName: 'Aaa', telephone: '222', substitute: false, group: 'CAR', driverName: 'Petr Novák'},
                {firstName: 'Božena', lastName: 'Bbb', telephone: '333', substitute: false, group: 'BUS'},
                {firstName: 'Cyril', lastName: 'Ccc', telephone: '444', substitute: true, group: 'BUS'},
                {firstName: 'Dana', lastName: 'Ddd', telephone: '555', substitute: false, group: 'NOT_SEATED'},
            ],
        };

        const rowTexts = (region: HTMLElement) =>
            within(region).getAllByRole('row').slice(1).map(r => r.textContent);

        it('renders a section per car, the bus with substitutes marked, and not seated members', () => {
            setup(groupedList, carEvent);
            renderPage();

            expect(rowTexts(screen.getByRole('region', {name: 'Auto: Petr Novák'})))
                .toEqual(['PetrNovák111', 'AlenaAaa222']);
            const bus = screen.getByRole('region', {name: 'Autobus'});
            expect(rowTexts(bus)).toEqual(['BoženaBbb333', 'CyrilCcc (náhradník)444']);
            expect(rowTexts(screen.getByRole('region', {name: 'Zatím neusazeni'}))).toEqual(['DanaDdd555']);
            expect(screen.queryByRole('region', {name: 'Náhradníci'})).not.toBeInTheDocument();
        });

        it('renders one section per distinct driver', () => {
            setup({count: 2, rows: [
                {firstName: 'A', lastName: 'A', substitute: false, group: 'CAR', driverName: 'Karel Kos'},
                {firstName: 'B', lastName: 'B', substitute: false, group: 'CAR', driverName: 'Lída Lis'},
            ]}, carEvent);
            renderPage();
            expect(screen.getByRole('region', {name: 'Auto: Karel Kos'})).toBeInTheDocument();
            expect(screen.getByRole('region', {name: 'Auto: Lída Lis'})).toBeInTheDocument();
            expect(screen.queryByRole('region', {name: 'Autobus'})).not.toBeInTheDocument();
        });
    });

    it('requests text/csv on Stáhnout CSV', async () => {
        const mockFetch = authorizedFetch as ReturnType<typeof vi.fn>;
        mockFetch.mockResolvedValue(new Response('csv', {status: 200}));
        vi.stubGlobal('URL', {createObjectURL: vi.fn().mockReturnValue('blob:x'), revokeObjectURL: vi.fn()});
        const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
        setup({count: 0, rows: []});
        renderPage();

        fireEvent.click(screen.getByRole('button', {name: /stáhnout csv/i}));

        await waitFor(() => expect(click).toHaveBeenCalled());
        expect(mockFetch).toHaveBeenCalledWith(
            LIST_URL,
            expect.objectContaining({headers: expect.objectContaining({'Accept': 'text/csv'})}),
            true
        );
        click.mockRestore();
        vi.unstubAllGlobals();
    });
});
