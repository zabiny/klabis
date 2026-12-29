import {type ReactElement, useEffect} from 'react';
import {Link, useLocation} from 'react-router-dom';
import {Bell} from 'lucide-react';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {useRootLinkHref} from '../../hooks/useRootNavigation';
import {labels} from '../../localization';

const MAX_SHOWN = 99;

export const NotificationBell = (): ReactElement => {
    const {data: unreadCountHref} = useRootLinkHref('unreadNotificationCount');
    const {data, refetch} = useAuthorizedQuery<{unreadCount?: number}>(unreadCountHref);
    const {pathname} = useLocation();

    useEffect(() => {
        if (unreadCountHref) {
            void refetch({cancelRefetch: false});
        }
    }, [pathname, unreadCountHref, refetch]);

    const unreadCount = data?.unreadCount ?? 0;

    return (
        <Link
            to="/notifications"
            aria-label={unreadCount > 0
                ? `${labels.notifications.pageTitle}, ${labels.notifications.unreadCount}: ${unreadCount}`
                : labels.notifications.pageTitle}
            className="relative inline-flex flex-shrink-0 items-center justify-center w-9 h-9 rounded-md text-text-muted hover:text-text hover:bg-surface-hover"
        >
            <Bell className="w-4 h-4"/>
            {unreadCount > 0 && (
                <span className="absolute -top-1.5 -right-1.5 min-w-[1.25rem] h-5 px-1 rounded-full bg-primary text-on-primary text-[11px] font-semibold flex items-center justify-center">
                    {unreadCount > MAX_SHOWN ? `${MAX_SHOWN}+` : unreadCount}
                </span>
            )}
        </Link>
    );
};
