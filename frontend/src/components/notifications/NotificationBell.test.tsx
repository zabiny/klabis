import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {Link, MemoryRouter} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';
import {NotificationBell} from './NotificationBell';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn()}));

const refetch = vi.fn();

const mockCount = (unreadCount: number | undefined) =>
    vi.mocked(useAuthorizedQuery).mockReturnValue({
        data: unreadCount === undefined ? undefined : {unreadCount},
        refetch,
    } as unknown as ReturnType<typeof useAuthorizedQuery>);

const renderBell = (unreadCountHref: string | null = '/notifications/feed/unread-count') =>
    render(
        <MemoryRouter initialEntries={['/']}>
            <NotificationBell unreadCountHref={unreadCountHref ?? undefined}/>
            <Link to="/events">go</Link>
        </MemoryRouter>,
    );

describe('NotificationBell', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('links to the notification feed page', () => {
        mockCount(0);
        renderBell();

        expect(screen.getByRole('link', {name: labels.notifications.pageTitle})).toHaveAttribute('href', '/notifications');
    });

    it('includes the unread count in the accessible name', () => {
        mockCount(3);
        renderBell();

        expect(screen.getByRole('link', {name: `${labels.notifications.pageTitle}, ${labels.notifications.unreadCount}: 3`})).toBeInTheDocument();
    });

    it('reads the count from the given link', () => {
        mockCount(3);
        renderBell();

        expect(vi.mocked(useAuthorizedQuery).mock.calls[0][0]).toBe('/notifications/feed/unread-count');
    });

    it('does not fetch the count without the link', () => {
        mockCount(undefined);
        renderBell(null);

        expect(vi.mocked(useAuthorizedQuery).mock.calls[0][0]).toBeUndefined();
    });

    it.each([
        [3, '3'],
        [99, '99'],
        [100, '99+'],
        [250, '99+'],
    ])('shows %i unread as "%s"', (count, expected) => {
        mockCount(count);
        renderBell();

        expect(screen.getByText(expected)).toBeInTheDocument();
    });

    it.each([[0], [undefined]])('shows no number for %s unread', (count) => {
        mockCount(count);
        renderBell();

        expect(screen.getByRole('link', {name: labels.notifications.pageTitle})).toHaveTextContent('');
    });

    it('refetches the count after a route change', async () => {
        mockCount(1);
        const {getByText} = renderBell();
        refetch.mockClear();

        getByText('go').click();

        await vi.waitFor(() => expect(refetch).toHaveBeenCalledTimes(1));
    });
});
