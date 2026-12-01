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

const TYPES = [
    {type: 'negative-balance', label: 'Záporný zůstatek'},
    {type: 'event-created', label: 'Nová akce'},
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
    _links: {notificationTypes: {href: '/api/notifications/types'}},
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

const renderPage = (url: string, feedHref = '/api/notifications/feed{?type,unread}') => {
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
        vi.mocked(useHalCollection).mockReturnValue({items: TYPES} as never);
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
            feed(items(shown), true, {size: shown, totalElements: total, totalPages: 1, number: 0});
        const loadMore = () => screen.queryByRole('button', {name: labels.notifications.loadMore});

        it('requests the first page of 20 by default', () => {
            renderPage('/notifications', '/api/notifications/feed{?page,size}');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20'});
        });

        it('shows the count of shown and total notifications', () => {
            renderFeed(pageOf(20, 45));

            expect(screen.getByText('Zobrazeno 20 z 45')).toBeInTheDocument();
        });

        it('raises count by 20 in the URL and requests that size', async () => {
            renderFeed(pageOf(20, 45));

            await userEvent.click(loadMore()!);

            expect(searchParams().get('count')).toBe('40');
        });

        it('requests size from the count in the URL, keeping type', () => {
            renderPage('/notifications?count=40&type=event-created', '/api/notifications/feed{?page,size,type}');

            expect(requestedHref())
                .toEqual({href: '/api/notifications/feed?page=0&size=40&type=event-created'});
        });

        it('raises count from the URL value, not from the number of shown items', async () => {
            renderFeed(pageOf(25, 45), '/notifications?count=40');

            await userEvent.click(loadMore()!);

            expect(searchParams().get('count')).toBe('60');
        });

        it('hides the button when everything is shown', () => {
            renderFeed(pageOf(45, 45), '/notifications?count=60');

            expect(screen.getByText('Zobrazeno 45 z 45')).toBeInTheDocument();
            expect(loadMore()).not.toBeInTheDocument();
        });

        it('hides the button for few notifications', () => {
            renderFeed(pageOf(5, 5));

            expect(screen.getAllByRole('listitem')).toHaveLength(5);
            expect(loadMore()).not.toBeInTheDocument();
        });

        it('hides count and button on an empty list', () => {
            renderFeed(feed([], false, {size: 20, totalElements: 0, totalPages: 0, number: 0}));

            expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
            expect(screen.queryByText(/^Zobrazeno/)).not.toBeInTheDocument();
            expect(loadMore()).not.toBeInTheDocument();
        });

        it('does not offer more at the cap of 500', () => {
            renderFeed(pageOf(500, 600), '/notifications?count=500');

            expect(screen.getByText('Zobrazeno 500 z 600')).toBeInTheDocument();
            expect(loadMore()).not.toBeInTheDocument();
        });

        it.each([
            ['abc', 20],
            ['0', 20],
            ['-5', 20],
            ['30', 40],
            ['9999', 500],
        ])('falls back from count=%s to %i', (value, expected) => {
            renderPage(`/notifications?count=${value}`, '/api/notifications/feed{?page,size}');

            expect(requestedHref()).toEqual({href: `/api/notifications/feed?page=0&size=${expected}`});
        });

        it('ignores the old page and size parameters', () => {
            renderPage('/notifications?page=2&size=50', '/api/notifications/feed{?page,size}');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20'});
        });
    });

    describe('type filter', () => {
        const select = () => screen.getByLabelText(labels.notifications.typeFilter);

        it('offers "Vše" first, then the types in server order', () => {
            renderFeed(feed([item()]));

            const options = within(select()).getAllByRole('option').map(o => o.textContent);
            expect(options).toEqual(['Vše', 'Záporný zůstatek', 'Nová akce']);
            expect(select()).toHaveValue('');
        });

        it('requests the types through the notificationTypes link', () => {
            renderFeed(feed([item()]));

            expect(vi.mocked(useHalCollection).mock.calls.at(-1)?.[0]).toBe('/api/notifications/types');
        });

        it('hides the select when the feed has no notificationTypes link', () => {
            renderFeed({...feed([item()]), _links: {}} as unknown as GetNotificationFeedResource);

            expect(screen.queryByLabelText(labels.notifications.typeFilter)).not.toBeInTheDocument();
        });

        it('keeps the previous feed on screen while a changed filter loads', () => {
            renderPage('/notifications?type=event-created');

            expect(vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].keepPreviousData).toBe(true);
        });

        it('marks all read through the unchanged template while a type filter is active', async () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');

            await userEvent.click(screen.getByRole('button', {name: labels.notifications.markAllRead}));

            expect(mutate).toHaveBeenCalledWith({url: READ_ALL_TARGET});
        });

        it('requests the feed with the type from the URL', () => {
            renderPage('/notifications?type=event-created');

            expect(requestedHref())
                .toEqual({href: '/api/notifications/feed?page=0&size=20&type=event-created'});
        });

        it('puts the chosen type into the URL and resets count', async () => {
            renderFeed(feed([item()]), '/notifications?count=60');

            await userEvent.selectOptions(select(), 'event-created');

            expect(searchParams().get('type')).toBe('event-created');
            expect(searchParams().has('count')).toBe(false);
        });

        it('removes the type from the URL when "Vše" is chosen', async () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');
            expect(select()).toHaveValue('event-created');

            await userEvent.selectOptions(select(), '');

            expect(searchParams().has('type')).toBe(false);
        });

        it('shows "Vše" when the URL type is not offered', () => {
            renderFeed(feed([]), '/notifications?type=bogus');

            expect(select()).toHaveValue('');
        });

        it('explains an empty filtered feed', () => {
            renderFeed(feed([]), '/notifications?type=event-created');

            expect(screen.getByText(labels.notifications.feedEmptyForType)).toBeInTheDocument();
            expect(screen.queryByText(labels.notifications.feedEmpty)).not.toBeInTheDocument();
        });

        it('keeps the generic empty text without a filter', () => {
            renderFeed(feed([]));

            expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
        });
    });

    describe('unread filter', () => {
        const checkbox = () => screen.getByRole('checkbox', {name: labels.notifications.unreadOnly});

        it('is off by default and not sent to the request', () => {
            renderPage('/notifications');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20'});
        });

        it('requests unread=true when restored from the URL', () => {
            renderPage('/notifications?unread=true');

            expect(requestedHref()).toEqual({href: '/api/notifications/feed?page=0&size=20&unread=true'});
        });

        it('combines with the type', () => {
            renderPage('/notifications?unread=true&type=event-created');

            expect(requestedHref())
                .toEqual({href: '/api/notifications/feed?page=0&size=20&type=event-created&unread=true'});
        });

        it('shows the checkbox checked when restored from the URL', () => {
            renderFeed(feed([item()]), '/notifications?unread=true');

            expect(checkbox()).toBeChecked();
        });

        it('puts unread into the URL and resets count', async () => {
            renderFeed(feed([item()]), '/notifications?count=60');

            await userEvent.click(checkbox());

            expect(searchParams().get('unread')).toBe('true');
            expect(searchParams().has('count')).toBe(false);
        });

        it('removes unread from the URL when switched off', async () => {
            renderFeed(feed([item()]), '/notifications?unread=true');

            await userEvent.click(checkbox());

            expect(searchParams().has('unread')).toBe(false);
        });

        it('keeps the selected type when toggled', async () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');

            await userEvent.click(checkbox());

            expect(searchParams().get('type')).toBe('event-created');
            expect(searchParams().get('unread')).toBe('true');
        });

        it('explains an empty unread feed', () => {
            renderFeed(feed([]), '/notifications?unread=true');

            expect(screen.getByText(labels.notifications.feedEmptyUnread)).toBeInTheDocument();
        });

        it('shows the unread text when both filters are on', () => {
            renderFeed(feed([]), '/notifications?unread=true&type=event-created');

            expect(screen.getByText(labels.notifications.feedEmptyUnread)).toBeInTheDocument();
            expect(screen.queryByText(labels.notifications.feedEmptyForType)).not.toBeInTheDocument();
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
        renderFeed(feed([], false));

        expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
    });
});
