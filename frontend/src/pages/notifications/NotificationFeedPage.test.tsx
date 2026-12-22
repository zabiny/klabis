import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, Route, Routes, useLocation} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import type {GetNotificationFeedItemResource, GetNotificationFeedResource} from '../../api';
import {labels} from '../../localization';
import {useRootLinkHref} from '../../hooks/useRootNavigation';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {useHalCollection} from '../../hooks/useHalCollection';
import {NotificationFeedPage, NotificationFeedView} from './NotificationFeedPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useRootNavigation', () => ({useRootLinkHref: vi.fn()}));
vi.mock('../../contexts/HalRouteContext', () => ({HalRouteProvider: vi.fn(({children}) => <>{children}</>)}));
vi.mock('../../hooks/useHalCollection', async importOriginal => ({
    ...(await importOriginal<typeof import('../../hooks/useHalCollection')>()),
    useHalCollection: vi.fn(),
}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedMutation: vi.fn()}));

const mutate = vi.fn();

const CATEGORIES = [
    {category: 'FINANCE', label: 'Finance'},
    {category: 'TRAINING_GROUPS', label: 'Tréninkové skupiny'},
    {category: 'GROUPS', label: 'Skupiny'},
    {category: 'REGISTRATIONS', label: 'Přihlášky'},
    {category: 'EVENT_COORDINATION', label: 'Vedoucí akce'},
];

const READ_TARGET = '/api/notifications/feed/n1/read';
const READ_ALL_TARGET = '/api/notifications/feed/read-all';

const item = (overrides: Partial<GetNotificationFeedItemResource> = {}): GetNotificationFeedItemResource => ({
    id: 'n1',
    type: 'negative-balance',
    title: 'Záporný zůstatek: Jan Novák',
    text: 'Zůstatek na účtu Jana Nováka je -100 Kč.',
    createdAt: '2026-11-20T10:00:00Z',
    read: false,
    targetPath: '/members/m1/account',
    _templates: {markNotificationRead: {method: 'POST', target: READ_TARGET, properties: []}},
    ...overrides,
});

const feed = (
    items: GetNotificationFeedItemResource[],
    withReadAll = true,
    page = {size: 20, totalElements: items.length, totalPages: 1, number: 0},
): GetNotificationFeedResource => ({
    _embedded: {notifications: items},
    _links: {notificationCategories: {href: '/api/notifications/categories'}},
    page,
    _templates: withReadAll
        ? {markAllNotificationsRead: {method: 'POST', target: READ_ALL_TARGET, properties: []}}
        : {},
} as unknown as GetNotificationFeedResource);

const Location = () => {
    const location = useLocation();
    return <div data-testid="location">{location.pathname}<span data-testid="search">{location.search}</span></div>;
};

const renderFeed = (resourceData: GetNotificationFeedResource, url = '/notifications') => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: resourceData as never}));
    return render(
        <MemoryRouter initialEntries={[url]}>
            <Routes>
                <Route path="*" element={<><NotificationFeedView/><Location/></>}/>
            </Routes>
        </MemoryRouter>,
    );
};

const renderPage = (url: string, feedHref = '/api/notifications/feed{?category,unread}') => {
    vi.mocked(useRootLinkHref).mockReturnValue({data: feedHref} as never);
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: feed([item()]) as never}));
    render(<MemoryRouter initialEntries={[url]}><NotificationFeedPage/></MemoryRouter>);
};
const requestedHref = () => vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].routeLink;
const searchParams = () => new URLSearchParams(screen.getByTestId('search').textContent ?? '');

const settle = () =>
    mutate.mockImplementation((_vars, options) => options?.onSettled?.({data: null, location: null}, null));

describe('NotificationFeedPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate, isPending: false} as never);
        vi.mocked(useHalCollection).mockReturnValue({items: CATEGORIES} as never);
        settle();
    });

    it('shows title, text and time of each notification in server order', () => {
        renderFeed(feed([
            item({id: 'a', title: 'First', text: 'First text'}),
            item({id: 'b', title: 'Second', text: 'Second text', read: true, _templates: {}}),
        ]));

        const titles = screen.getAllByText(/^(First|Second)$/).map(e => e.textContent);
        expect(titles).toEqual(['First', 'Second']);
        expect(screen.getByText('First text')).toBeInTheDocument();
        expect(screen.getAllByText(/20\. 11\. 2026/)).toHaveLength(2);
    });

    it('renders a capacity-reached notification with its event detail target', async () => {
        renderFeed(feed([item({
            id: 'cap',
            type: 'capacity-reached',
            title: 'Naplněná kapacita akce: Jarní závod',
            text: 'Byla naplněna kapacita ubytování.',
            targetPath: '/events/e1',
        })]));

        expect(screen.getByText('Naplněná kapacita akce: Jarní závod')).toBeInTheDocument();
        expect(screen.getByText('Byla naplněna kapacita ubytování.')).toBeInTheDocument();
    });

    it('opens the notification settings from the toolbar button', async () => {
        renderFeed({
            ...feed([]),
            _links: {notificationSettings: {href: '/api/notifications'}},
        } as unknown as GetNotificationFeedResource);

        await userEvent.click(screen.getByRole('button', {name: labels.notifications.settingsLink}));

        expect(screen.getByTestId('location')).toHaveTextContent('/settings/notifications');
    });

    it('has no settings button without the notificationSettings link', () => {
        renderFeed(feed([]));

        expect(screen.queryByRole('button', {name: labels.notifications.settingsLink})).not.toBeInTheDocument();
    });

    describe('load more', () => {
        const items = (n: number) => Array.from({length: n}, (_, i) => item({id: `n${i}`, title: `Title ${i}`}));
        const pageOf = (shown: number, total: number) =>
            ({...feed(items(shown)), page: {totalElements: total}}) as unknown as GetNotificationFeedResource;
        const loadMore = () => screen.queryByRole('button', {name: labels.notifications.loadMore});

        it('shows the count of shown and total notifications', () => {
            renderFeed(pageOf(20, 45));

            expect(screen.getByText('Zobrazeno 20 z 45')).toBeInTheDocument();
        });

        it('raises count by 20 in the URL and requests that size', async () => {
            renderFeed(pageOf(20, 45));

            await userEvent.click(loadMore()!);

            expect(searchParams().get('count')).toBe('40');
        });

        it('requests size from the count in the URL, keeping category', () => {
            renderPage('/notifications?count=40&category=GROUPS&unread=false', '/api/notifications/feed{?page,size,category}');

            expect(requestedHref())
                .toEqual({href: '/api/notifications/feed?page=0&size=40&category=GROUPS'});
        });

        it('raises count from the URL value, not from the number of shown items', async () => {
            renderFeed(pageOf(25, 45), '/notifications?count=40');

            await userEvent.click(loadMore()!);

            expect(searchParams().get('count')).toBe('60');
        });

        it('hides count and button on an empty list', () => {
            renderFeed(feed([], false, {size: 20, totalElements: 0, totalPages: 0, number: 0}), '/notifications?unread=false');

            expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
            expect(screen.queryByText(/^Zobrazeno/)).not.toBeInTheDocument();
            expect(loadMore()).not.toBeInTheDocument();
        });

        it.each([
            ['/notifications', 20],
            ['/notifications?page=2&size=50', 20],
            ['/notifications?count=abc', 20],
            ['/notifications?count=0', 20],
            ['/notifications?count=-5', 20],
            ['/notifications?count=30', 40],
            ['/notifications?count=9999', 500],
        ])('requests the size for %s as %i', (url, expected) => {
            renderPage(url, '/api/notifications/feed{?page,size}');

            expect(requestedHref()).toEqual({href: `/api/notifications/feed?page=0&size=${expected}&unread=true`});
        });

        it.each([
            ['/notifications?count=60', 45, 45],
            ['/notifications', 5, 5],
            ['/notifications?count=500', 500, 600],
        ])('hides the button for %s showing %i of %i', (url, shown, total) => {
            renderFeed(pageOf(shown, total), url);

            expect(screen.getByText(`Zobrazeno ${shown} z ${total}`)).toBeInTheDocument();
            expect(loadMore()).not.toBeInTheDocument();
        });
    });

    describe('category filter', () => {
        const select = () => screen.getByLabelText(labels.notifications.categoryFilter);

        it('is labelled "Kategorie" and offers "Vše" and then every category in server order', () => {
            renderFeed(feed([item()]));

            const filter = screen.getByLabelText('Kategorie');
            const options = within(filter).getAllByRole('option').map(o => o.textContent);
            expect(options).toEqual(['Vše', 'Finance', 'Tréninkové skupiny', 'Skupiny', 'Přihlášky', 'Vedoucí akce']);
            expect(filter).toHaveValue('');
        });

        it('requests the categories through the notificationCategories link', () => {
            renderFeed(feed([item()]));

            expect(vi.mocked(useHalCollection).mock.calls.at(-1)?.[0]).toBe('/api/notifications/categories');
        });

        it('ignores the old type parameter', () => {
            renderPage('/notifications?type=event-created');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20&unread=true'});
        });

        it('shows "Vše" with the old type parameter', () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');

            expect(select()).toHaveValue('');
        });

        it('hides the select when the feed has no notificationCategories link', () => {
            renderFeed({...feed([item()]), _links: {}} as unknown as GetNotificationFeedResource);

            expect(screen.queryByLabelText(labels.notifications.categoryFilter)).not.toBeInTheDocument();
        });

        it('keeps the previous feed on screen while a changed filter loads', () => {
            renderPage('/notifications?category=GROUPS');

            expect(vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].keepPreviousData).toBe(true);
        });

        it('marks all read through the unchanged template while a category filter is active', async () => {
            renderFeed(feed([item()]), '/notifications?category=GROUPS');

            await userEvent.click(screen.getByRole('button', {name: labels.notifications.markAllRead}));

            expect(mutate).toHaveBeenCalledWith({url: READ_ALL_TARGET});
        });

        it('requests the feed with the category from the URL', () => {
            renderPage('/notifications?category=GROUPS&unread=false');

            expect(requestedHref())
                .toEqual({href: '/api/notifications/feed?page=0&size=20&category=GROUPS'});
        });

        it('puts the chosen category into the URL and resets count', async () => {
            renderFeed(feed([item()]), '/notifications?count=60');

            await userEvent.selectOptions(select(), 'GROUPS');

            expect(searchParams().get('category')).toBe('GROUPS');
            expect(searchParams().has('count')).toBe(false);
        });

        it('removes the category from the URL when "Vše" is chosen', async () => {
            renderFeed(feed([item()]), '/notifications?category=GROUPS');
            expect(select()).toHaveValue('GROUPS');

            await userEvent.selectOptions(select(), '');

            expect(searchParams().has('category')).toBe(false);
        });

        it('shows "Vše" when the URL category is not offered', () => {
            renderFeed(feed([]), '/notifications?category=bogus');

            expect(select()).toHaveValue('');
        });

        it('explains an empty filtered feed', () => {
            renderFeed(feed([]), '/notifications?category=GROUPS&unread=false');

            expect(screen.getByText(labels.notifications.feedEmptyForCategory)).toBeInTheDocument();
            expect(screen.queryByText(labels.notifications.feedEmpty)).not.toBeInTheDocument();
        });

        it('keeps the generic empty text without a filter', () => {
            renderFeed(feed([]), '/notifications?unread=false');

            expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
        });
    });

    describe('unread filter', () => {
        const checkbox = () => screen.getByRole('checkbox', {name: labels.notifications.unreadOnly});

        it('is on by default and requests only unread', () => {
            renderPage('/notifications');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20&unread=true'});
        });

        it('is checked without a URL parameter', () => {
            renderFeed(feed([item()]));

            expect(checkbox()).toBeChecked();
        });

        it('lists all when switched off in the URL (reload, back)', () => {
            renderPage('/notifications?unread=false');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20'});
        });

        it('shows the checkbox unchecked when restored from the URL', () => {
            renderFeed(feed([item()]), '/notifications?unread=false');

            expect(checkbox()).not.toBeChecked();
        });

        it('combines with the category', () => {
            renderPage('/notifications?category=GROUPS');

            expect(requestedHref())
                .toEqual({href: '/api/notifications/feed?page=0&size=20&category=GROUPS&unread=true'});
        });

        it('puts unread=false into the URL when switched off and resets count', async () => {
            renderFeed(feed([item()]), '/notifications?count=60');

            await userEvent.click(checkbox());

            expect(searchParams().get('unread')).toBe('false');
            expect(searchParams().has('count')).toBe(false);
            expect(checkbox()).not.toBeChecked();
        });

        it('removes unread from the URL when switched back on', async () => {
            renderFeed(feed([item()]), '/notifications?unread=false&count=40');

            await userEvent.click(checkbox());

            expect(searchParams().has('unread')).toBe(false);
            expect(searchParams().has('count')).toBe(false);
        });

        it('keeps the selected category when toggled', async () => {
            renderFeed(feed([item()]), '/notifications?category=GROUPS');

            await userEvent.click(checkbox());

            expect(searchParams().get('category')).toBe('GROUPS');
            expect(searchParams().get('unread')).toBe('false');
        });

        it('counts the matching notifications reported by the server', () => {
            renderFeed(feed([item()], true, {size: 20, totalElements: 45, totalPages: 3, number: 0}));

            expect(screen.getByText('Zobrazeno 1 z 45')).toBeInTheDocument();
        });

        it.each([
            ['/notifications', 'Nemáte žádné nepřečtené notifikace.'],
            ['/notifications?unread=false&category=GROUPS', 'Nemáte žádné notifikace této kategorie.'],
            ['/notifications?category=GROUPS', 'Nemáte žádné nepřečtené notifikace této kategorie.'],
            ['/notifications?unread=false', 'Nemáte žádné notifikace.'],
        ])('states which filters emptied the feed for %s', (url, text) => {
            renderFeed(feed([]), url);

            expect(screen.getByText(text)).toBeInTheDocument();
        });
    });

    it('marks only unread notifications', () => {
        renderFeed(feed([
            item({id: 'a'}),
            item({id: 'b', read: true, _templates: {}}),
        ]));

        expect(screen.getAllByText(labels.notifications.unread)).toHaveLength(1);
    });

    it('marks an unread notification read and then opens its target', async () => {
        renderFeed(feed([item()]));

        await userEvent.click(screen.getByRole('button', {name: /Záporný zůstatek: Jan Novák/}));

        expect(mutate).toHaveBeenCalledWith({url: READ_TARGET}, expect.anything());
        expect(screen.getByTestId('location')).toHaveTextContent('/members/m1/account');
    });

    it('only marks read a notification without target', async () => {
        renderFeed(feed([item({targetPath: undefined})]));

        await userEvent.click(screen.getByRole('button', {name: /Záporný zůstatek/}));

        expect(mutate).toHaveBeenCalledTimes(1);
        expect(screen.getByTestId('location')).toHaveTextContent('/notifications');
    });

    it('opens the target of a read notification without calling the server', async () => {
        renderFeed(feed([item({read: true, _templates: {}})]));

        await userEvent.click(screen.getByRole('button', {name: /Záporný zůstatek/}));

        expect(mutate).not.toHaveBeenCalled();
        expect(screen.getByTestId('location')).toHaveTextContent('/members/m1/account');
    });

    it('marks everything read through the template', async () => {
        renderFeed(feed([item()]));

        await userEvent.click(screen.getByRole('button', {name: labels.notifications.markAllRead}));

        expect(mutate).toHaveBeenCalledWith({url: READ_ALL_TARGET});
    });

    it('hides "mark all read" when the template is absent', () => {
        renderFeed(feed([item({read: true, _templates: {}})], false));

        expect(screen.queryByRole('button', {name: labels.notifications.markAllRead})).not.toBeInTheDocument();
    });

    it('renders a notification with nothing to do as non-interactive', () => {
        renderFeed(feed([item({read: true, targetPath: undefined, _templates: {}})], false));

        expect(screen.getByText('Záporný zůstatek: Jan Novák')).toBeInTheDocument();
        expect(within(screen.getByRole('listitem')).queryByRole('button')).not.toBeInTheDocument();
    });

    it('shows an empty state without notifications', () => {
        renderFeed(feed([], false), '/notifications?unread=false');

        expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
    });
});
