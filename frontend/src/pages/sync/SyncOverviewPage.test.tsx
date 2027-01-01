import '@testing-library/jest-dom';
import {fireEvent, render, screen, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {makePageData} from '../../__mocks__/pageData';
import type {HalResponse} from '../../api';
import {SyncOverviewPage} from './SyncOverviewPage';
import {getEnumLabel} from '../../localization';
import {formatDateTimeSeconds} from '../../utils/dateUtils';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn().mockReturnValue({data: undefined, error: null}),
    useAuthorizedMutation: vi.fn().mockReturnValue({mutate: vi.fn(), isPending: false, error: null}),
}));

const MEMBER_SYNC_HREF = 'http://localhost/api/members/1/sync';

// only the sync state behind MEMBER_SYNC_HREF is in sync since this time
const MEMBER_SYNC_STATE = {
    status: 'IN_SYNC',
    lastSuccessfulSyncAt: '2026-09-30T08:00:00Z',
    _links: {self: {href: MEMBER_SYNC_HREF}},
};
const MEMBER_SYNC_LABEL = `${getEnumLabel('syncStatus', 'IN_SYNC')} — ${formatDateTimeSeconds(MEMBER_SYNC_STATE.lastSuccessfulSyncAt)}`;

const isMemberSyncUrl = (url: string) => url.endsWith('/api/members/1/sync');

const attempt = (overrides?: Record<string, unknown>) => ({
    startedAt: '2026-10-01T10:15:30Z',
    trigger: 'SCHEDULED',
    outcome: 'SUCCESS',
    entityType: 'members',
    entityLabel: 'Jan Novák (ZBM9500)',
    externalId: '4711',
    direction: 'INWARD',
    _links: {syncState: {href: 'http://localhost/api/members/1/sync'}},
    ...overrides,
});

const SYNC_OVERVIEW_LINK = {syncOverview: {href: 'http://localhost/api/sync/attempts'}};

const pageData = (resourceData: HalResponse | null) =>
    makePageData({
        resourceData,
        getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost/api/sync/attempts'}),
    });

const renderPage = (items: unknown[], page = {size: 10, totalElements: items.length, totalPages: 1, number: 0}, initialEntry = '/sync/attempts') => {
    const resourceData: HalResponse = {
        _links: {self: {href: 'http://localhost/api/sync/attempts'}},
        _embedded: {syncAttempts: items},
        page,
    };
    vi.mocked(useAuthorizedQuery).mockImplementation(((url: string) => {
        if (isMemberSyncUrl(url)) return {data: MEMBER_SYNC_STATE, error: null};
        return {data: url === '/api' ? {_links: SYNC_OVERVIEW_LINK} : resourceData, error: null};
    }) as unknown as typeof useAuthorizedQuery);
    vi.mocked(useHalPageData).mockReturnValue(pageData(resourceData));
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={[initialEntry]}>
                <SyncOverviewPage/>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

const viewport = (mobile: boolean) => vi.mocked(window.matchMedia).mockImplementation((query: string) => ({
    matches: mobile && query === '(max-width: 639px)',
    media: query,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
}) as unknown as MediaQueryList);

// the list requests only: the rows' sync indicators query their own links
const lastListUrl = () => vi.mocked(useAuthorizedQuery).mock.calls
    .map(([url]) => String(url))
    .filter(url => url.includes('/sync/attempts') || url.includes('/sync/records'))
    .at(-1)!;

const lastUrl = () => new URL(lastListUrl(), 'http://localhost');

describe('SyncOverviewPage filters', () => {
    beforeEach(() => vi.clearAllMocks());

    const pagedPage = {size: 10, totalElements: 30, totalPages: 3, number: 0};

    it('sends no filter parameters by default and hides unchanged attempts', () => {
        renderPage([attempt()], pagedPage);

        const params = lastUrl().searchParams;
        ['entityType', 'outcome', 'from', 'to', 'includeUnchanged'].forEach(p => expect(params.has(p)).toBe(false));
    });

    it('sends entityType and resets to the first page', () => {
        renderPage([attempt()], pagedPage);
        fireEvent.click(screen.getByText('Další →'));
        expect(lastUrl().searchParams.get('page')).toBe('1');

        fireEvent.change(screen.getByLabelText('Druh entity'), {target: {value: 'members'}});

        expect(lastUrl().searchParams.get('entityType')).toBe('members');
        expect(lastUrl().searchParams.get('page')).toBe('0');
    });

    it('sends outcome and resets to the first page', () => {
        renderPage([attempt()], pagedPage);
        fireEvent.click(screen.getByText('Další →'));

        fireEvent.change(screen.getByLabelText('Výsledek'), {target: {value: 'CONFLICT'}});

        expect(lastUrl().searchParams.get('outcome')).toBe('CONFLICT');
        expect(lastUrl().searchParams.get('page')).toBe('0');
    });

    it('sends the local date range as instants with an inclusive end date', () => {
        renderPage([attempt()], pagedPage);
        fireEvent.click(screen.getByText('Další →'));

        fireEvent.change(screen.getByLabelText('Datum od'), {target: {value: '2026-01-10'}});
        fireEvent.change(screen.getByLabelText('Datum do'), {target: {value: '2026-01-31'}});

        const params = lastUrl().searchParams;
        expect(params.get('from')).toBe(new Date(2026, 0, 10).toISOString());
        expect(params.get('to')).toBe(new Date(2026, 1, 1).toISOString());
        expect(params.get('page')).toBe('0');
    });

    it('sends includeUnchanged when the toggle is checked and resets to the first page', () => {
        renderPage([attempt()], pagedPage);
        fireEvent.click(screen.getByText('Další →'));

        fireEvent.click(screen.getByLabelText('Zobrazit i pokusy bez změny'));

        expect(lastUrl().searchParams.get('includeUnchanged')).toBe('true');
        expect(lastUrl().searchParams.get('page')).toBe('0');
    });

    it('clears a filter parameter when the selection is reset', () => {
        renderPage([attempt()], pagedPage);
        fireEvent.change(screen.getByLabelText('Výsledek'), {target: {value: 'FAILED'}});

        fireEvent.change(screen.getByLabelText('Výsledek'), {target: {value: ''}});

        expect(lastUrl().searchParams.has('outcome')).toBe(false);
    });
});

describe('SyncOverviewPage', () => {
    beforeEach(() => vi.clearAllMocks());

    it('renders page title and column headers', () => {
        renderPage([attempt()]);

        expect(screen.getByRole('heading', {level: 1, name: 'Synchronizace'})).toBeInTheDocument();
        ['Kdy', 'Entita', 'Druh entity', 'Spouštěč', 'Směr', 'Výsledek', 'Důvod selhání', 'Provedl']
            .forEach(header => expect(screen.getByRole('columnheader', {name: header})).toBeInTheDocument());
    });

    it('renders attempt values with translated enums', () => {
        renderPage([attempt({outcome: 'CONFLICT', trigger: 'MANUAL', direction: 'OUTWARD', failureReason: 'Boom', performedBy: 'ZBM9000', entityType: 'event-registrations'})]);

        const row = screen.getByText('Jan Novák (ZBM9500)').closest('tr')!;
        expect(within(row).getByText('Konflikt')).toBeInTheDocument();
        expect(within(row).getByText('Ruční')).toBeInTheDocument();
        expect(within(row).getByText('Ven z Klabisu')).toBeInTheDocument();
        expect(within(row).getByText('Přihláška na akci')).toBeInTheDocument();
        expect(within(row).getByText('Boom')).toBeInTheDocument();
        expect(within(row).getByText('ZBM9000')).toBeInTheDocument();
    });

    it('passes the row syncState link to the sync status indicator', () => {
        renderPage([attempt(), attempt({entityLabel: 'Bez odkazu', _links: {}})]);

        expect(screen.getAllByLabelText(MEMBER_SYNC_LABEL)).toHaveLength(1);
        expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    });

    it('renders entity label as a link to the frontend route when entity link is present', () => {
        renderPage([attempt({_links: {entity: {href: 'http://localhost/api/members/abc'}}})]);

        const link = screen.getByRole('link', {name: 'Jan Novák (ZBM9500)'});
        expect(link).toHaveAttribute('href', '/members/abc');
    });

    it('renders entity label as plain text when entity link is absent', () => {
        renderPage([attempt({entityLabel: '4711', _links: {}})]);

        expect(screen.getByText('4711')).toBeInTheDocument();
        expect(screen.queryByRole('link', {name: '4711'})).not.toBeInTheDocument();
    });

    it('shows the attempt with its sync status indicator on a phone', () => {
        viewport(true);
        try {
            renderPage([attempt({outcome: 'FAILED', failureReason: 'ORIS neodpovídá', performedBy: 'ZBM9000'})]);

            expect(screen.queryByRole('table')).not.toBeInTheDocument();
            expect(screen.getByText('Jan Novák (ZBM9500)')).toBeInTheDocument();
            expect(screen.getByText(/Selhalo/, {selector: 'div'})).toBeInTheDocument();
            expect(screen.getByText(/ORIS neodpovídá/)).toBeInTheDocument();
            expect(screen.getByText(/ZBM9000/)).toBeInTheDocument();
            expect(screen.getByLabelText(MEMBER_SYNC_LABEL)).toBeInTheDocument();
        } finally {
            viewport(false);
        }
    });

    it('requests the next page when paging forward', () => {
        renderPage([attempt()], {size: 10, totalElements: 30, totalPages: 3, number: 0});

        fireEvent.click(screen.getByText('Další →'));

        expect(lastListUrl()).toContain('page=1');
    });

    it('shows empty message when there are no attempts', () => {
        renderPage([]);

        expect(screen.getByText('Zatím nebyl zaznamenán žádný pokus o synchronizaci.')).toBeInTheDocument();
    });

    it('shows filtered empty message when filters are active', () => {
        renderPage([], undefined, '/sync/attempts?outcome=FAILED');

        expect(screen.getByText('Žádný pokus neodpovídá zvoleným filtrům.')).toBeInTheDocument();
    });

    it('does not render "undefined" for missing optional values', () => {
        renderPage([attempt({direction: undefined})]);

        expect(screen.queryByText(/undefined/)).not.toBeInTheDocument();
    });
});

describe('SyncOverviewPage attention tab', () => {
    beforeEach(() => vi.clearAllMocks());

    const record = (overrides?: Record<string, unknown>) => ({
        entityType: 'members',
        status: 'CONFLICT',
        entityLabel: 'Jan Novák (ZBM9500)',
        externalId: '4711',
        lastSuccessfulSyncAt: '2026-10-01T10:15:30Z',
        failedAttemptsSinceLastSuccess: 3,
        _links: {syncState: {href: 'http://localhost/api/members/1/sync'}},
        ...overrides,
    });

    const renderWithAttention = (records: unknown[], initialEntry = '/sync/attempts') => {
        const attempts: HalResponse = {
            _links: {
                self: {href: 'http://localhost/api/sync/attempts'},
                recordsNeedingAttention: {href: 'http://localhost/api/sync/records?status=CONFLICT&status=FAILED'},
            },
            _embedded: {syncAttempts: [attempt()]},
            page: {size: 10, totalElements: 1, totalPages: 1, number: 0},
        };
        const recordsData: HalResponse = {
            _links: {self: {href: 'http://localhost/api/sync/records?status=CONFLICT&status=FAILED'}},
            _embedded: {syncRecords: records},
        };
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string) => {
            if (url === '/api') return {data: {_links: SYNC_OVERVIEW_LINK}, error: null};
            if (isMemberSyncUrl(url)) return {data: MEMBER_SYNC_STATE, error: null};
            const data = url.includes('/sync/records') ? recordsData : attempts;
            return {
                data,
                error: null,
            };
        }) as unknown as typeof useAuthorizedQuery);
        vi.mocked(useHalPageData).mockReturnValue(pageData(attempts));
        const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[initialEntry]}>
                    <SyncOverviewPage/>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    const openAttentionTab = () => fireEvent.click(screen.getByRole('tab', {name: 'Vyžaduje pozornost'}));

    it('opens on the attention tab by default and switches to attempts', () => {
        renderWithAttention([record()]);

        expect(screen.getByRole('tab', {name: 'Vyžaduje pozornost'})).toHaveAttribute('aria-selected', 'true');
        expect(screen.getByRole('columnheader', {name: 'Selhaných pokusů'})).toBeInTheDocument();

        fireEvent.click(screen.getByRole('tab', {name: 'Všechny pokusy'}));

        expect(screen.getByRole('tab', {name: 'Všechny pokusy'})).toHaveAttribute('aria-selected', 'true');
        expect(screen.queryByText('Selhaných pokusů')).not.toBeInTheDocument();
    });

    it('follows the recordsNeedingAttention link', () => {
        renderWithAttention([record()]);
        openAttentionTab();

        const params = lastUrl().searchParams;
        expect(lastUrl().pathname).toBe('/api/sync/records');
        expect(params.getAll('status')).toEqual(['CONFLICT', 'FAILED']);
    });

    it('renders record rows with status, kind, last sync, failed count, indicator and entity link', () => {
        renderWithAttention([record({status: 'FAILED', _links: {
            syncState: {href: 'http://localhost/api/members/1/sync'},
            entity: {href: 'http://localhost/api/members/abc'},
        }})]);
        openAttentionTab();

        const row = screen.getByRole('link', {name: 'Jan Novák (ZBM9500)'}).closest('tr')!;
        expect(screen.getByRole('link', {name: 'Jan Novák (ZBM9500)'})).toHaveAttribute('href', '/members/abc');
        expect(within(row).getByText('Selhalo')).toBeInTheDocument();
        expect(within(row).getByText('Člen')).toBeInTheDocument();
        expect(within(row).getByText('3')).toBeInTheDocument();
        expect(within(row).getByLabelText(MEMBER_SYNC_LABEL)).toBeInTheDocument();
    });

    it('shows the record with its sync status indicator on a phone', () => {
        viewport(true);
        try {
            renderWithAttention([record({_links: {
                syncState: {href: 'http://localhost/api/members/1/sync'},
                entity: {href: 'http://localhost/api/members/abc'},
            }})]);

            expect(screen.queryByRole('table')).not.toBeInTheDocument();
            expect(screen.getByRole('link', {name: 'Jan Novák (ZBM9500)'})).toHaveAttribute('href', '/members/abc');
            expect(screen.getByText('Selhaných pokusů: 3')).toBeInTheDocument();
            expect(screen.getByLabelText(MEMBER_SYNC_LABEL)).toBeInTheDocument();
        } finally {
            viewport(false);
        }
    });

    it('shows never-synchronised text when there was no successful sync', () => {
        renderWithAttention([record({lastSuccessfulSyncAt: undefined})]);
        openAttentionTab();

        expect(screen.getByText('Nikdy synchronizováno')).toBeInTheDocument();
    });

    it('shows empty message when nothing needs attention', () => {
        renderWithAttention([]);
        openAttentionTab();

        expect(screen.getByText('Nic nevyžaduje pozornost.')).toBeInTheDocument();
    });

    it('does not offer the attention tab when the link is missing', () => {
        renderPage([attempt()]);

        expect(screen.queryByRole('tab', {name: 'Vyžaduje pozornost'})).not.toBeInTheDocument();
    });

    it('links tab and panel for accessibility', () => {
        renderWithAttention([record()]);
        openAttentionTab();

        const tab = screen.getByRole('tab', {name: 'Vyžaduje pozornost'});
        const panel = screen.getByRole('tabpanel');
        expect(tab).toHaveAttribute('aria-controls', panel.id);
        expect(panel).toHaveAttribute('aria-labelledby', tab.id);
    });

    it('restores the attempts tab from the URL and keeps attempt filters', () => {
        renderWithAttention([record()], '/sync/attempts?tab=attempts&outcome=FAILED');

        expect(screen.getByRole('tab', {name: 'Všechny pokusy'})).toHaveAttribute('aria-selected', 'true');
        expect(screen.getByLabelText('Výsledek')).toHaveValue('FAILED');
    });

    it('falls back to the default tab for an unknown tab value', () => {
        renderWithAttention([record()], '/sync/attempts?tab=bogus');

        expect(screen.getByRole('tab', {name: 'Vyžaduje pozornost'})).toHaveAttribute('aria-selected', 'true');
    });

    it('shows no tab bar when only the attempts tab is available', () => {
        renderPage([attempt()]);

        expect(screen.queryByRole('tablist')).not.toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Kdy'})).toBeInTheDocument();
    });
});

describe('SyncOverviewPage settings tab', () => {
    beforeEach(() => vi.clearAllMocks());

    const clubKeyUrl = 'http://localhost/api/oris/club-key';

    const clubKeyState = (isSet: boolean, templates: string[] = ['setClubKey', 'clearClubKey']) => ({
        isSet,
        _links: {self: {href: clubKeyUrl}},
        _templates: Object.fromEntries(templates.map(name => [name, {
            method: 'PUT',
            target: clubKeyUrl,
            properties: [],
        }])),
    });

    const renderWithSettings = (
        {state = clubKeyState(false), attention = true, rootLinks = {...SYNC_OVERVIEW_LINK, orisClubKey: {href: clubKeyUrl}}, initialEntry = '/sync/attempts?tab=settings', pageError = null}:
            {state?: unknown; attention?: boolean; rootLinks?: Record<string, unknown>; initialEntry?: string; pageError?: Error | null} = {}) => {
        const attempts: HalResponse = {
            _links: {
                self: {href: 'http://localhost/api/sync/attempts'},
                ...(attention ? {recordsNeedingAttention: {href: 'http://localhost/api/sync/records'}} : {}),
            },
            _embedded: {syncAttempts: [attempt()]},
            page: {size: 10, totalElements: 1, totalPages: 1, number: 0},
        };
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string) => {
            if (url === '/api') return {data: {_links: rootLinks}, error: null};
            if (url.includes('/oris/club-key')) return {data: state, error: null};
            if (url.includes('/sync/records')) return {data: {_links: {}, _embedded: {syncRecords: []}}, error: null};
            return {data: attempts, error: null};
        }) as unknown as typeof useAuthorizedQuery);
        vi.mocked(useHalPageData).mockReturnValue(pageError
            ? makePageData({error: pageError})
            : pageData(attempts));
        const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[initialEntry]}>
                    <SyncOverviewPage/>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    it('offers the tabs in order attention, attempts, settings', () => {
        renderWithSettings();

        expect(screen.getAllByRole('tab').map(t => t.textContent))
            .toEqual(['Vyžaduje pozornost', 'Všechny pokusy', 'Nastavení synchronizace']);
    });

    it('selects the settings tab from tab=settings and switches to it on click', () => {
        renderWithSettings({initialEntry: '/sync/attempts'});
        expect(screen.queryByText('Klíč klubu ORIS')).not.toBeInTheDocument();

        fireEvent.click(screen.getByRole('tab', {name: 'Nastavení synchronizace'}));

        expect(screen.getByRole('tab', {name: 'Nastavení synchronizace'})).toHaveAttribute('aria-selected', 'true');
        expect(screen.getByText('Klíč klubu ORIS')).toBeInTheDocument();
    });

    it('does not offer the settings tab without the orisClubKey root link', () => {
        renderWithSettings({rootLinks: SYNC_OVERVIEW_LINK, initialEntry: '/sync/attempts'});

        expect(screen.queryByRole('tab', {name: 'Nastavení synchronizace'})).not.toBeInTheDocument();
    });

    it('omits the attention tab when its link is missing', () => {
        renderWithSettings({attention: false, initialEntry: '/sync/attempts'});

        expect(screen.getAllByRole('tab').map(t => t.textContent)).toEqual(['Všechny pokusy', 'Nastavení synchronizace']);
    });

    it('falls back to the default tab when settings is requested but unavailable', () => {
        renderWithSettings({rootLinks: SYNC_OVERVIEW_LINK, initialEntry: '/sync/attempts?tab=settings'});

        expect(screen.getByRole('tab', {name: 'Vyžaduje pozornost'})).toHaveAttribute('aria-selected', 'true');
    });

    it('reports that the club key is not held and offers to supply it', () => {
        renderWithSettings({state: clubKeyState(false, ['setClubKey'])});

        expect(screen.getByText('Klíč klubu není nastaven.')).toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Zadat klíč'})).toBeInTheDocument();
        expect(screen.queryByRole('button', {name: 'Nahradit klíč'})).not.toBeInTheDocument();
        expect(screen.queryByRole('button', {name: 'Zahodit klíč klubu'})).not.toBeInTheDocument();
    });

    it('reports that the club key is held and offers to replace and to discard it', () => {
        renderWithSettings({state: clubKeyState(true, ['setClubKey', 'clearClubKey'])});

        expect(screen.getByText('Klíč klubu je nastaven.')).toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Zahodit klíč klubu'})).toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Nahradit klíč'})).toBeInTheDocument();
        expect(screen.queryByRole('button', {name: 'Zadat klíč'})).not.toBeInTheDocument();
    });

    it('labels the actions in Czech instead of by template name, also in the dialog title', () => {
        renderWithSettings({state: clubKeyState(true)});

        expect(screen.queryByRole('button', {name: /setClubKey|clearClubKey/})).not.toBeInTheDocument();

        fireEvent.click(screen.getByRole('button', {name: 'Zahodit klíč klubu'}));

        expect(within(screen.getByRole('dialog')).getByText('Zahodit klíč klubu')).toBeInTheDocument();
    });

    it('offers no actions when the club key resource carries no templates', () => {
        renderWithSettings({state: clubKeyState(true, [])});

        expect(screen.getByText('Klíč klubu je nastaven.')).toBeInTheDocument();
        expect(screen.queryByRole('button', {name: /klíč/i})).not.toBeInTheDocument();
    });

    it.each([
        {isSet: false, action: 'Zadat klíč'},
        {isSet: true, action: 'Nahradit klíč'},
    ])('opens the $action form in a dialog of that name and stays on the settings tab', ({isSet, action}) => {
        renderWithSettings({state: clubKeyState(isSet)});

        fireEvent.click(screen.getByRole('button', {name: action}));

        const dialog = within(screen.getByRole('dialog'));
        expect(dialog.getByRole('heading', {name: action})).toBeInTheDocument();
        expect(dialog.getByRole('button', {name: 'Odeslat'})).toBeInTheDocument();
        expect(screen.getByRole('tab', {name: 'Nastavení synchronizace'})).toHaveAttribute('aria-selected', 'true');
    });

    it('shows only the settings tab to a system administrator without the sync permission', () => {
        renderWithSettings({rootLinks: {orisClubKey: {href: clubKeyUrl}}, initialEntry: '/sync/attempts'});

        expect(screen.queryByRole('tab')).not.toBeInTheDocument();
        expect(screen.queryByRole('columnheader', {name: 'Kdy'})).not.toBeInTheDocument();
        expect(screen.getByText('Klíč klubu ORIS')).toBeInTheDocument();
        const requested = vi.mocked(useAuthorizedQuery).mock.calls.map(c => String(c[0]));
        expect(requested.some(url => url.includes('/sync/'))).toBe(false);
    });

    it('shows the forbidden page to a user with neither the sync nor the system administrator link', () => {
        renderWithSettings({rootLinks: {}, initialEntry: '/sync/attempts', pageError: Object.assign(new Error('Forbidden'), {status: 403})});

        expect(screen.getByRole('heading', {level: 1, name: '403'})).toBeInTheDocument();
        expect(screen.queryByRole('tab')).not.toBeInTheDocument();
    });
});
