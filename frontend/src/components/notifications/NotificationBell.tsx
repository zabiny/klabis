import {type ReactElement, useEffect, useRef} from 'react';
import {Link, useLocation} from 'react-router-dom';
import {Bell} from 'lucide-react';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';

const MAX_SHOWN = 99;

interface NotificationBellProps {
    unreadCountHref?: string;
}

export const NotificationBell = ({unreadCountHref}: NotificationBellProps): ReactElement => {
    const {data, refetch} = useAuthorizedQuery<{unreadCount?: number}>(unreadCountHref);
    const {pathname} = useLocation();
    const previousPathname = useRef(pathname);

    useEffect(() => {
        if (previousPathname.current !== pathname) {
            previousPathname.current = pathname;
            void refetch();
        }
    }, [pathname, refetch]);

    const unreadCount = data?.unreadCount ?? 0;

    return (
        <Link
            to="/notifications"
            aria-label={unreadCount > 0
                ? `${labels.notifications.pageTitle}, ${labels.notifications.unreadCount}: ${unreadCount}`
                : labels.notifications.pageTitle}
            className="relative inline-flex items-center justify-center w-9 h-9 rounded-lg border border-zinc-200 dark:border-zinc-700 bg-slate-50 dark:bg-zinc-800 text-zinc-600 dark:text-zinc-300 hover:bg-zinc-100 dark:hover:bg-zinc-700"
        >
            <Bell className="w-4 h-4"/>
            {unreadCount > 0 && (
                <span className="absolute -top-1.5 -right-1.5 min-w-[1.25rem] h-5 px-1 rounded-full bg-red-600 text-white text-[11px] font-semibold flex items-center justify-center">
                    {unreadCount > MAX_SHOWN ? `${MAX_SHOWN}+` : unreadCount}
                </span>
            )}
        </Link>
    );
};
