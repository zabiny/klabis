import '@testing-library/jest-dom';
import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {RollCallPage} from './RollCallPage';
import {authorizedFetch} from '../../api/authorizedFetch';
import {ApiError} from '../../api/apiError';
import {ToastProvider} from '../../contexts/ToastContext';
import {useToast} from '../../contexts/toastContext';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';

vi.mock('react-router-dom', async () => {
    const actual = await vi.importActual('react-router-dom');
    return {...actual, useParams: () => ({id: '42'})};
});

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 't', token_type: 'Bearer'})},
}));

vi.mock('../../api/authorizedFetch', async () => {
    const actual = await vi.importActual('../../api/authorizedFetch');
    return {...actual, authorizedFetch: vi.fn()};
});

vi.mock('../../hooks/useAuthorizedFetch', async () => {
    const actual = await vi.importActual<typeof import('../../hooks/useAuthorizedFetch')>('../../hooks/useAuthorizedFetch');
    return {...actual, useAuthorizedQuery: vi.fn()};
});

const ROLL_CALL_URL = '/api/events/42/roll-call';

const buildItem = (memberId: string, overrides?: Record<string, unknown>) => ({
    memberId,
    firstName: 'Jana',
    lastName: 'Nováková',
    telephone: '+420777111222',
    present: false,
    _links: {self: {href: `${ROLL_CALL_URL}/${memberId}`}},
    _templates: {
        markPresence: {method: 'PUT', target: `${ROLL_CALL_URL}/${memberId}`, properties: [{name: 'present', type: 'checkbox'}]},
    },
    ...overrides,
});

/** Where a loaded resource carries its ETag, see `api/etag.ts`. */
const taggedFrom = (path: string) => ({_etag: {value: '"v1"', path}});

const setupQueries = (
    items: unknown[],
    eventLinks: Record<string, unknown> = {rollCall: {href: ROLL_CALL_URL}},
    rollCallExtras: Record<string, unknown> = {},
) => {
    vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined) => ({
        data: url === ROLL_CALL_URL
            ? {_embedded: {rollCallItems: items}, _links: {self: {href: ROLL_CALL_URL}}, ...rollCallExtras}
            : url === '/api/events/42'
                ? {name: 'Jarní závod', _links: {self: {href: '/api/events/42'}, ...eventLinks}}
                : undefined,
        isLoading: false,
        error: null,
    })) as unknown as typeof useAuthorizedQuery);
};

const ToastProbe = () => {
    const {toasts} = useToast();
    return <div data-testid="toasts">{toasts.map(t => <span key={t.id}>{t.message}</span>)}</div>;
};

const renderPage = () => render(
    <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
        <ToastProvider>
            <MemoryRouter>
                <RollCallPage/>
                <ToastProbe/>
            </MemoryRouter>
        </ToastProvider>
    </QueryClientProvider>
);

describe('RollCallPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('lists name, telephone and a checkbox per member', () => {
        setupQueries([buildItem('m1'), buildItem('m2', {firstName: 'Petr', lastName: 'Novák', telephone: undefined, present: true})]);
        renderPage();

        expect(screen.getByText('+420777111222')).toBeInTheDocument();
        expect(screen.getByText('Petr')).toBeInTheDocument();
        expect(screen.getByLabelText(labels.ui.rollCallPresence('Jana Nováková'))).not.toBeChecked();
        expect(screen.getByLabelText(labels.ui.rollCallPresence('Petr Novák'))).toBeChecked();
    });

    it('shows a list with the telephone under the name below the md breakpoint', () => {
        const matchMedia = vi.spyOn(window, 'matchMedia').mockImplementation((query) => (
            {matches: query === '(max-width: 767px)', addEventListener: vi.fn(), removeEventListener: vi.fn()} as unknown as MediaQueryList));
        setupQueries([buildItem('m1')]);
        renderPage();

        expect(screen.queryByRole('table')).not.toBeInTheDocument();
        expect(screen.getByRole('listitem')).toHaveTextContent('Jana Nováková+420777111222');
        expect(screen.getByRole('checkbox', {name: labels.ui.rollCallPresence('Jana Nováková')})).not.toBeChecked();
        matchMedia.mockRestore();
    });

    it('says that there is nothing to list below the md breakpoint', () => {
        const matchMedia = vi.spyOn(window, 'matchMedia').mockImplementation((query) => (
            {matches: query === '(max-width: 767px)', addEventListener: vi.fn(), removeEventListener: vi.fn()} as unknown as MediaQueryList));
        setupQueries([]);
        renderPage();

        expect(screen.getByText(labels.tables.empty)).toBeInTheDocument();
        expect(screen.queryByRole('list')).not.toBeInTheDocument();
        matchMedia.mockRestore();
    });

    it('saves immediately via the markPresence template without confirmation', async () => {
        setupQueries([buildItem('m1')]);
        vi.mocked(authorizedFetch).mockResolvedValue(new Response(null, {status: 204}));
        renderPage();

        fireEvent.click(screen.getByRole('checkbox'));

        expect(screen.getByRole('checkbox')).toBeChecked();
        await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
        const [url, options] = vi.mocked(authorizedFetch).mock.calls[0];
        expect(url).toBe(`${ROLL_CALL_URL}/m1`);
        expect(options).toMatchObject({method: 'PUT', body: JSON.stringify({present: true})});
    });

    it('saves several ticks, none of them compared by If-Match', async () => {
        setupQueries([
            buildItem('m1', taggedFrom(`${ROLL_CALL_URL}/m1`)),
            buildItem('m2', {firstName: 'Petr', lastName: 'Novák', ...taggedFrom(`${ROLL_CALL_URL}/m2`)}),
        ], undefined, taggedFrom(ROLL_CALL_URL));
        vi.mocked(authorizedFetch).mockResolvedValue(new Response(null, {status: 204}));
        renderPage();

        screen.getAllByRole('checkbox').forEach(checkbox => fireEvent.click(checkbox));

        await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(2));
        for (const [, options] of vi.mocked(authorizedFetch).mock.calls) {
            expect(options?.headers).not.toHaveProperty('If-Match');
        }
    });

    it('shows the server value again after a successful save once the data changes', async () => {
        let items = [buildItem('m1')];
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined) => ({
            data: url === ROLL_CALL_URL
                ? {_embedded: {rollCallItems: items}, _links: {self: {href: ROLL_CALL_URL}}}
                : url === '/api/events/42'
                    ? {name: 'Jarní závod', _links: {self: {href: '/api/events/42'}, rollCall: {href: ROLL_CALL_URL}}}
                    : undefined,
            isLoading: false,
            error: null,
        })) as unknown as typeof useAuthorizedQuery);
        vi.mocked(authorizedFetch).mockResolvedValue(new Response(null, {status: 204}));
        const {rerender} = renderPage();

        fireEvent.click(screen.getByRole('checkbox'));
        await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));

        items = [buildItem('m1', {present: false})];
        rerender(
            <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
                <ToastProvider>
                    <MemoryRouter>
                        <RollCallPage/>
                        <ToastProbe/>
                    </MemoryRouter>
                </ToastProvider>
            </QueryClientProvider>
        );

        await waitFor(() => expect(screen.getByRole('checkbox')).not.toBeChecked());
    });

    it('reverts the checkbox and shows an error when the save fails', async () => {
        setupQueries([buildItem('m1')]);
        vi.mocked(authorizedFetch).mockRejectedValue(
            new ApiError(409, {type: '/errors/presence-excused-registration'}));
        renderPage();

        fireEvent.click(screen.getByRole('checkbox'));

        await waitFor(() => expect(screen.getByRole('checkbox')).not.toBeChecked());
        expect(screen.getByTestId('toasts')).toHaveTextContent(
            labels.errorTypes['/errors/presence-excused-registration']({}));
    });

    it('disables the checkbox when the row offers no markPresence template', () => {
        setupQueries([buildItem('m1', {_templates: undefined})]);
        renderPage();

        expect(screen.getByRole('checkbox')).toBeDisabled();
    });

    it('shows forbidden page when the event offers no rollCall link', () => {
        setupQueries([], {});
        renderPage();

        expect(screen.getByRole('heading', {name: 'Přístup odepřen'})).toBeInTheDocument();
    });
});
