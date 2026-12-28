import '@testing-library/jest-dom';
import {render, screen, fireEvent, waitFor} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {RegisteredListPage} from './RegisteredListPage';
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
const LIST_URL = '/api/events/42/registered-list';

const eventData = {
    name: 'Jarní závod 2025',
    _links: {self: {href: EVENT_URL}, registeredList: {href: LIST_URL}},
};

const buildItem = (overrides?: Record<string, unknown>) => ({
    firstName: 'Jana',
    lastName: 'Nováková',
    registrationNumber: 'ZBM9500',
    category: 'D21',
    siCardNumber: '123456',
    participationState: 'ABSENT',
    internalNote: 'doveze auto',
    ...overrides,
});

const setup = (items: unknown[], event: unknown = eventData) => {
    vi.mocked(useAuthorizedQuery).mockImplementation((url: string | undefined) => ({
        data: url?.includes('registered-list')
            ? {_embedded: {registeredList: items}, _links: {self: {href: LIST_URL}}}
            : event,
        isLoading: false,
        error: null,
    }) as unknown as ReturnType<typeof useAuthorizedQuery>);
};

const renderPage = () => {
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/events/42/registered-list']}>
                <RegisteredListPage/>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('RegisteredListPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('renders heading, event name, back link and Tisknout', () => {
        setup([]);
        renderPage();
        expect(screen.getByRole('heading', {name: 'Seznam přihlášených'})).toBeInTheDocument();
        expect(screen.getByText('Jarní závod 2025')).toBeInTheDocument();
        expect(screen.getByRole('link', {name: '← Jarní závod 2025'})).toHaveAttribute('href', '/events/42');
        expect(screen.getByRole('button', {name: /tisknout/i})).toBeInTheDocument();
    });

    it('renders all column headers', () => {
        setup([]);
        renderPage();
        for (const name of ['Jméno', 'Příjmení', 'Registrační číslo', 'Kategorie', 'SI čip', 'Stav účasti', 'Poznámka']) {
            expect(screen.getByRole('columnheader', {name})).toBeInTheDocument();
        }
    });

    it('renders a registration row', () => {
        setup([buildItem()]);
        renderPage();
        for (const text of ['Jana', 'Nováková', 'ZBM9500', 'D21', '123456', 'nepřítomen', 'doveze auto']) {
            expect(screen.getByRole('cell', {name: text})).toBeInTheDocument();
        }
    });

    it('shows "půjčit" instead of SI card number when member wants to rent', () => {
        setup([buildItem({siCardNumber: undefined, wantsToRentSi: true})]);
        renderPage();
        expect(screen.getByRole('cell', {name: 'půjčit'})).toBeInTheDocument();
    });

    it('shows excused state with reason', () => {
        setup([buildItem({participationState: 'EXCUSED', excuseReason: 'Nemoc'})]);
        renderPage();
        expect(screen.getByRole('cell', {name: 'omluven (Nemoc)'})).toBeInTheDocument();
    });

    it.each([
        ['PRESENT', 'přítomen'],
        ['ATTENDED_UNRECORDED', 'zúčastnil se'],
    ])('labels state %s as %s', (state, label) => {
        setup([buildItem({participationState: state})]);
        renderPage();
        expect(screen.getByRole('cell', {name: label})).toBeInTheDocument();
    });

    it('shows forbidden page when event offers no registeredList link', () => {
        setup([], {name: 'X', _links: {self: {href: EVENT_URL}}});
        renderPage();
        expect(screen.getByTestId('forbidden-page')).toBeInTheDocument();
    });

    it('lists every column of a registration in one list item on a small screen, keeping the table for print', () => {
        const matchMedia = vi.spyOn(window, 'matchMedia').mockReturnValue(
            {matches: true, addEventListener: vi.fn(), removeEventListener: vi.fn()} as unknown as MediaQueryList);
        setup([buildItem()]);
        renderPage();

        expect(screen.getByRole('listitem')).toHaveTextContent('Jana NovákováZBM9500 · D21 · SI čip: 123456nepřítomen · doveze auto');
        expect(screen.getByRole('table', {hidden: true})).toBeInTheDocument();
        matchMedia.mockRestore();
    });

    describe('Stáhnout CSV', () => {
        const mockFetch = authorizedFetch as ReturnType<typeof vi.fn>;

        beforeEach(() => {
            setup([]);
            vi.stubGlobal('URL', {createObjectURL: vi.fn().mockReturnValue('blob:x'), revokeObjectURL: vi.fn()});
        });

        afterEach(() => {
            vi.unstubAllGlobals();
        });

        it('requests text/csv and downloads under the server filename', async () => {
            mockFetch.mockResolvedValue(new Response('csv', {
                status: 200,
                headers: {'Content-Disposition': 'attachment; filename="prihlaseni-jarni.csv"'},
            }));
            const anchors: HTMLAnchorElement[] = [];
            const create = document.createElement.bind(document);
            vi.spyOn(document, 'createElement').mockImplementation((tag: string) => {
                const el = create(tag);
                if (tag === 'a') {
                    vi.spyOn(el as HTMLAnchorElement, 'click').mockImplementation(() => {});
                    anchors.push(el as HTMLAnchorElement);
                }
                return el;
            });

            renderPage();
            fireEvent.click(screen.getByRole('button', {name: /stáhnout csv/i}));

            await waitFor(() => expect(anchors[anchors.length - 1]?.download).toBe('prihlaseni-jarni.csv'));
            expect(mockFetch).toHaveBeenCalledWith(
                LIST_URL,
                expect.objectContaining({headers: expect.objectContaining({'Accept': 'text/csv'})}),
                true
            );
        });
    });
});
