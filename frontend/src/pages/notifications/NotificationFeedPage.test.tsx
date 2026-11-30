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

    describe('paging', () => {
        const pagedFeed = (number: number) =>
            feed([item()], true, {size: 20, totalElements: 45, totalPages: 3, number});

        it('shows no paging control for an empty feed on the first page', () => {
            renderFeed(feed([], false, {size: 20, totalElements: 0, totalPages: 0, number: 0}));

            expect(screen.queryByText(/z 0$/)).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: /Další/})).not.toBeInTheDocument();
        });

        it('falls back to the default size when the URL size is not offered', () => {
            vi.mocked(useRootLinkHref).mockReturnValue({data: '/api/notifications/feed'} as never);
            vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: feed([item()]) as never}));
            render(<MemoryRouter initialEntries={['/notifications?size=7']}><NotificationFeedPage/></MemoryRouter>);

            expect(vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].routeLink)
                .toEqual({href: '/api/notifications/feed?page=0&size=20'});
        });

        it('requests the feed with page and size from the URL, keeping an existing query', () => {
            vi.mocked(useRootLinkHref).mockReturnValue({data: '/api/notifications/feed?a=b{&page,size}'} as never);
            vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: feed([item()]) as never}));
            render(<MemoryRouter initialEntries={['/notifications?page=2&size=10']}><NotificationFeedPage/></MemoryRouter>);

            expect(vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].routeLink)
                .toEqual({href: '/api/notifications/feed?a=b&page=2&size=10'});
        });

        it('shows the range of the current page', () => {
            renderFeed(pagedFeed(0));

            expect(screen.getByText('1–20 z 45')).toBeInTheDocument();
        });

        it('moves to the next page through the URL', async () => {
            renderFeed(pagedFeed(0));

            await userEvent.click(screen.getByRole('button', {name: /Další/}));

            expect(screen.getByTestId('search')).toHaveTextContent('page=1');
        });

        it('moves to the previous page through the URL', async () => {
            renderFeed(pagedFeed(1), '/notifications?page=1');

            await userEvent.click(screen.getByRole('button', {name: /Předchozí/}));

            expect(screen.getByTestId('search')).toHaveTextContent('page=0');
        });

        it('changes the page size and returns to the first page', async () => {
            renderFeed(pagedFeed(1), '/notifications?page=1');

            await userEvent.selectOptions(screen.getByLabelText(labels.notifications.rowsPerPage), '50');

            const search = screen.getByTestId('search').textContent ?? '';
            expect(search).toContain('size=50');
            expect(search).toContain('page=0');
        });

        it('restores page and size from the URL', () => {
            renderFeed(feed([item()], true, {size: 10, totalElements: 45, totalPages: 5, number: 2}),
                '/notifications?page=2&size=10');

            expect(screen.getByText('21–30 z 45')).toBeInTheDocument();
            expect(screen.getByLabelText(labels.notifications.rowsPerPage)).toHaveValue('10');
        });

        it('lists all notifications and disables both paging controls when everything fits on one page', () => {
            const items = ['a', 'b', 'c', 'd', 'e'].map(id => item({id, title: `Title ${id}`}));
            renderFeed(feed(items, true, {size: 20, totalElements: 5, totalPages: 1, number: 0}));

            expect(screen.getAllByRole('listitem')).toHaveLength(5);
            expect(screen.getByRole('button', {name: /Předchozí/})).toBeDisabled();
            expect(screen.getByRole('button', {name: /Další/})).toBeDisabled();
        });

        it('keeps the paging control on an empty page beyond the last one', async () => {
            renderFeed(feed([], false, {size: 20, totalElements: 45, totalPages: 3, number: 5}),
                '/notifications?page=5');

            expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
            await userEvent.click(screen.getByRole('button', {name: /Předchozí/}));
            expect(screen.getByTestId('search')).toHaveTextContent('page=4');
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
            vi.mocked(useRootLinkHref).mockReturnValue({data: '/api/notifications/feed{?type}'} as never);
            vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: feed([item()]) as never}));
            render(<MemoryRouter initialEntries={['/notifications?type=event-created']}><NotificationFeedPage/></MemoryRouter>);

            expect(vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].keepPreviousData).toBe(true);
        });

        it('marks all read through the unchanged template while a type filter is active', async () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');

            await userEvent.click(screen.getByRole('button', {name: labels.notifications.markAllRead}));

            expect(mutate).toHaveBeenCalledWith({url: READ_ALL_TARGET});
        });

        it('requests the feed with the type from the URL', () => {
            vi.mocked(useRootLinkHref).mockReturnValue({data: '/api/notifications/feed{?type}'} as never);
            vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: feed([item()]) as never}));
            render(<MemoryRouter initialEntries={['/notifications?type=event-created']}><NotificationFeedPage/></MemoryRouter>);

            expect(vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].routeLink)
                .toEqual({href: '/api/notifications/feed?page=0&size=20&type=event-created'});
        });

        it('puts the chosen type into the URL and returns to the first page', async () => {
            renderFeed(feed([item()], true, {size: 20, totalElements: 45, totalPages: 3, number: 2}),
                '/notifications?page=2');

            await userEvent.selectOptions(select(), 'event-created');

            const search = screen.getByTestId('search').textContent ?? '';
            expect(search).toContain('type=event-created');
            expect(search).toContain('page=0');
        });

        it('removes the type from the URL when "Vše" is chosen', async () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');
            expect(select()).toHaveValue('event-created');

            await userEvent.selectOptions(select(), '');

            expect(screen.getByTestId('search').textContent).not.toContain('type=');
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
        const renderPage = (url: string) => {
            vi.mocked(useRootLinkHref).mockReturnValue({data: '/api/notifications/feed{?type,unread}'} as never);
            vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: feed([item()]) as never}));
            render(<MemoryRouter initialEntries={[url]}><NotificationFeedPage/></MemoryRouter>);
        };
        const requestedHref = () => vi.mocked(HalRouteProvider).mock.calls.at(-1)?.[0].routeLink;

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

        it('puts unread into the URL and returns to the first page', async () => {
            renderFeed(feed([item()], true, {size: 20, totalElements: 45, totalPages: 3, number: 2}),
                '/notifications?page=2');

            await userEvent.click(checkbox());

            const search = screen.getByTestId('search').textContent ?? '';
            expect(search).toContain('unread=true');
            expect(search).toContain('page=0');
        });

        it('removes unread from the URL when switched off', async () => {
            renderFeed(feed([item()]), '/notifications?unread=true');

            await userEvent.click(checkbox());

            expect(screen.getByTestId('search').textContent).not.toContain('unread');
        });

        it('keeps the selected type when toggled', async () => {
            renderFeed(feed([item()]), '/notifications?type=event-created');

            await userEvent.click(checkbox());

            const search = screen.getByTestId('search').textContent ?? '';
            expect(search).toContain('type=event-created');
            expect(search).toContain('unread=true');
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
