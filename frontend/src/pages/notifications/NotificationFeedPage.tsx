import type {ReactElement} from 'react';
import {Settings} from 'lucide-react';
import {useNavigate} from 'react-router-dom';
import type {GetNotificationFeedItemResource, GetNotificationFeedResource, GetNotificationTypesResource} from '../../api';
import {expandHref, toHref} from '../../api/hateoas';
import {halResource} from '../../api/halResource';
import {Button, Card, FilterCheckbox, FilterSelect} from '../../components/UI';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {embeddedItems, useHalCollection} from '../../hooks/useHalCollection';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useUrlFilters} from '../../hooks/useUrlFilters';
import {useRootLinkHref} from '../../hooks/useRootNavigation';
import {labels} from '../../localization';
import {formatDateTime} from '../../utils/dateUtils';
import {HalPageGate} from '../HalPageGate';
import {NOTIFICATION_SETTINGS_ROUTE} from './settingsRoutes';

const TYPES_STALE_TIME = Infinity;
const COUNT_STEP = 20;
const MAX_COUNT = 500;

const feedFilterSchema = {
    count: {type: 'string'},
    type: {type: 'string'},
    unread: {type: 'boolean', default: true},
} as const;

const toCount = (value: string): number => {
    const parsed = parseInt(value, 10);
    if (Number.isNaN(parsed)) {
        return COUNT_STEP;
    }
    return Math.min(MAX_COUNT, Math.max(COUNT_STEP, Math.round(parsed / COUNT_STEP) * COUNT_STEP));
};

const useFeedFilters = () => {
    const {values, setValues} = useUrlFilters(feedFilterSchema);
    const setFilter = (patch: {type?: string; unread?: boolean}) => setValues({...patch, count: ''});
    const loadMore = (count: number) => setValues({count: String(count + COUNT_STEP)});
    return {count: toCount(values.count), type: values.type, unread: values.unread, setFilter, loadMore};
};

type NotificationTypeOption = NonNullable<NonNullable<GetNotificationTypesResource['_embedded']>['notificationTypes']>[number];

const NotificationTypeFilter = ({typesHref, value, onChange}: {
    typesHref: string;
    value: string;
    onChange: (type: string) => void;
}): ReactElement => {
    const {items: options} = useHalCollection<NotificationTypeOption>(typesHref, {staleTime: TYPES_STALE_TIME});
    const selected = options.some(option => option.type === value) ? value : '';

    return (
        <FilterSelect id="notification-type-filter" label={labels.notifications.typeFilter}
                      value={selected} onChange={onChange}>
            <option value="">{labels.notifications.typeFilterAll}</option>
            {options.map(option => (
                <option key={option.type} value={option.type}>{option.label}</option>
            ))}
        </FilterSelect>
    );
};

const NotificationRow = ({notification, onOpen}: {
    notification: GetNotificationFeedItemResource;
    onOpen: (notification: GetNotificationFeedItemResource, markReadTarget: string | undefined) => void;
}): ReactElement => {
    const markReadTarget = halResource(notification).template('markNotificationRead')?.href;
    const interactive = !!notification.targetPath || !!markReadTarget;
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
        ? <button type="button" className="w-full text-left" onClick={() => onOpen(notification, markReadTarget)}>{card}</button>
        : card;
};

const NotificationFeedContent = ({feed}: {feed: GetNotificationFeedResource}): ReactElement => {
    const navigate = useNavigate();
    const {mutate} = useAuthorizedMutation({method: 'POST'});
    const notifications = embeddedItems<GetNotificationFeedItemResource>(feed);
    const {count, type, unread, setFilter, loadMore} = useFeedFilters();
    const totalElements = feed.page?.totalElements ?? notifications.length;
    const canLoadMore = notifications.length < totalElements && count < MAX_COUNT;
    const typesLink = feed._links?.notificationTypes;
    const markAllReadTarget = halResource(feed).template('markAllNotificationsRead')?.href;

    const open = (notification: GetNotificationFeedItemResource, markReadTarget: string | undefined) => {
        const goToTarget = () => {
            if (notification.targetPath) {
                navigate(notification.targetPath);
            }
        };
        if (markReadTarget) {
            mutate({url: markReadTarget}, {onSettled: goToTarget});
        } else {
            goToTarget();
        }
    };

    let emptyText: string;
    if (unread) {
        emptyText = type ? labels.notifications.feedEmptyUnreadForType : labels.notifications.feedEmptyUnread;
    } else {
        emptyText = type ? labels.notifications.feedEmptyForType : labels.notifications.feedEmpty;
    }

    return (
        <div className="flex flex-col gap-6">
            <h1 className="text-3xl font-bold text-text-primary">{labels.notifications.pageTitle}</h1>

            <div className="flex flex-wrap items-center gap-2">
                {feed._links?.notificationSettings && (
                    <Button variant="secondary" size="sm" startIcon={<Settings className="w-4 h-4"/>}
                            onClick={() => navigate(NOTIFICATION_SETTINGS_ROUTE)}>
                        {labels.notifications.settingsLink}
                    </Button>
                )}
                {markAllReadTarget && (
                    <Button variant="secondary" size="sm" onClick={() => mutate({url: markAllReadTarget})}>
                        {labels.notifications.markAllRead}
                    </Button>
                )}
            </div>

            <div className="flex flex-wrap items-center gap-4">
                {typesLink && (
                    <NotificationTypeFilter typesHref={toHref(typesLink)} value={type}
                                            onChange={newType => setFilter({type: newType})}/>
                )}
                <FilterCheckbox label={labels.notifications.unreadOnly} checked={unread}
                                onChange={checked => setFilter({unread: checked})}/>
            </div>

            {notifications.length === 0 ? (
                <p className="text-sm text-text-secondary">
                    {emptyText}
                </p>
            ) : (
                <ul className="flex flex-col gap-3">
                    {notifications.map(notification => (
                        <li key={notification.id}>
                            <NotificationRow notification={notification} onOpen={open}/>
                        </li>
                    ))}
                </ul>
            )}

            {notifications.length > 0 && (
                <div className="flex flex-col items-center gap-3">
                    <span className="text-sm text-text-secondary">
                        {labels.notifications.shownCount(notifications.length, totalElements)}
                    </span>
                    {canLoadMore && (
                        <Button variant="secondary" onClick={() => loadMore(count)}>
                            {labels.notifications.loadMore}
                        </Button>
                    )}
                </div>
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
    const {data: feedHref} = useRootLinkHref('notificationFeed');
    const {count, type, unread} = useFeedFilters();

    if (!feedHref) {
        return null;
    }

    const pagedHref = expandHref(feedHref, {page: 0, size: count, type, unread});

    return (
        <HalRouteProvider routeLink={{href: pagedHref}} keepPreviousData>
            <NotificationFeedView/>
        </HalRouteProvider>
    );
};
