import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, Route, Routes, useLocation} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import type {GetNotificationFeedItemResource, GetNotificationFeedResource} from '../../api';
import {labels} from '../../localization';
import {NotificationFeedView} from './NotificationFeedPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedMutation: vi.fn()}));

const mutate = vi.fn();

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
): GetNotificationFeedResource => ({
    _embedded: {notifications: items},
    _templates: withReadAll
        ? {markAllNotificationsRead: {method: 'POST', target: READ_ALL_TARGET, properties: []}}
        : {},
} as unknown as GetNotificationFeedResource);

const Location = () => <div data-testid="location">{useLocation().pathname}</div>;

const renderFeed = (resourceData: GetNotificationFeedResource) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: resourceData as never}));
    return render(
        <MemoryRouter initialEntries={['/notifications']}>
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

    it('links to the notification settings when the feed offers them', () => {
        renderFeed({
            ...feed([]),
            _links: {notificationSettings: {href: '/api/notifications'}},
        } as unknown as GetNotificationFeedResource);

        expect(screen.getByRole('link', {name: labels.notifications.settingsLink}))
            .toHaveAttribute('href', '/settings/notifications');
    });

    it('has no settings link without the notificationSettings link', () => {
        renderFeed(feed([]));

        expect(screen.queryByRole('link', {name: labels.notifications.settingsLink})).not.toBeInTheDocument();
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
        expect(screen.queryByRole('button')).not.toBeInTheDocument();
    });

    it('shows an empty state without notifications', () => {
        renderFeed(feed([], false));

        expect(screen.getByText(labels.notifications.feedEmpty)).toBeInTheDocument();
    });
});
