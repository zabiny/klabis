import type {ReactElement} from 'react';
import {Link, useNavigate} from 'react-router-dom';
import type {GetNotificationFeedItemResource, GetNotificationFeedResource} from '../../api';
import {halResource} from '../../api/halResource';
import {Button, Card} from '../../components/UI';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {embeddedItems} from '../../hooks/useHalCollection';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useRootNavigation} from '../../hooks/useRootNavigation';
import {labels} from '../../localization';
import {formatDateTime} from '../../utils/dateUtils';
import {HalPageGate} from '../HalPageGate';
import {NOTIFICATION_SETTINGS_ROUTE} from './settingsRoutes';

const NotificationRow = ({notification, onOpen}: {
    notification: GetNotificationFeedItemResource;
    onOpen: (notification: GetNotificationFeedItemResource) => void;
}): ReactElement => {
    const interactive = !!notification.targetPath || !!halResource(notification).template('markNotificationRead');
    const card = (
        <Card className={notification.read ? 'p-4' : 'p-4 border-l-4 border-l-primary bg-primary-subtle'}>
            <div className="flex items-start justify-between gap-4">
                <div className="flex flex-col gap-1">
                    <span className={notification.read
                        ? 'font-medium text-text-primary'
                        : 'font-bold text-text-primary'}>
                        {notification.title}
                    </span>
                    <span className="text-sm text-text-secondary">{notification.text}</span>
                </div>
                <div className="flex flex-col items-end gap-1 shrink-0">
                    {!notification.read && (
                        <span className="text-xs font-semibold text-primary">
                            {labels.notifications.unread}
                        </span>
                    )}
                    <span className="text-xs text-text-tertiary">
                        {formatDateTime(notification.createdAt ?? '')}
                    </span>
                </div>
            </div>
        </Card>
    );

    return interactive
        ? <button type="button" className="w-full text-left" onClick={() => onOpen(notification)}>{card}</button>
        : card;
};

const NotificationFeedContent = ({feed}: {feed: GetNotificationFeedResource}): ReactElement => {
    const navigate = useNavigate();
    const {mutate} = useAuthorizedMutation({method: 'POST'});
    const notifications = embeddedItems<GetNotificationFeedItemResource>(feed);
    const markAllReadTarget = halResource(feed).template('markAllNotificationsRead')?.href;

    const open = (notification: GetNotificationFeedItemResource) => {
        const goToTarget = () => {
            if (notification.targetPath) {
                navigate(notification.targetPath);
            }
        };
        const markReadTarget = halResource(notification).template('markNotificationRead')?.href;
        if (markReadTarget) {
            mutate({url: markReadTarget}, {onSettled: goToTarget});
        } else {
            goToTarget();
        }
    };

    return (
        <div className="flex flex-col gap-6">
            <div className="flex items-center justify-between gap-4">
                <h1 className="text-3xl font-bold text-text-primary">{labels.notifications.pageTitle}</h1>
                <div className="flex items-center gap-4">
                    {feed._links?.notificationSettings && (
                        <Link to={NOTIFICATION_SETTINGS_ROUTE} className="text-sm text-primary hover:underline">
                            {labels.notifications.settingsLink}
                        </Link>
                    )}
                    {markAllReadTarget && (
                        <Button variant="secondary" size="sm" onClick={() => mutate({url: markAllReadTarget})}>
                            {labels.notifications.markAllRead}
                        </Button>
                    )}
                </div>
            </div>

            {notifications.length === 0 ? (
                <p className="text-sm text-text-secondary">{labels.notifications.feedEmpty}</p>
            ) : (
                <ul className="flex flex-col gap-3">
                    {notifications.map(notification => (
                        <li key={notification.id}>
                            <NotificationRow notification={notification} onOpen={open}/>
                        </li>
                    ))}
                </ul>
            )}
        </div>
    );
};

export const NotificationFeedView = (): ReactElement => (
    <HalPageGate<GetNotificationFeedResource>>
        {feed => <NotificationFeedContent feed={feed}/>}
    </HalPageGate>
);

export const NotificationFeedPage = (): ReactElement | null => {
    const {data: menuItems} = useRootNavigation();
    const feedHref = menuItems?.find(item => item.rel === 'notificationFeed')?.href;

    if (!feedHref) {
        return null;
    }

    return (
        <HalRouteProvider routeLink={{href: feedHref}}>
            <NotificationFeedView/>
        </HalRouteProvider>
    );
};
