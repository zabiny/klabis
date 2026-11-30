import type {ReactElement} from 'react';
import {Settings} from 'lucide-react';
import {useNavigate} from 'react-router-dom';
import type {GetNotificationFeedItemResource, GetNotificationFeedResource, GetNotificationTypesResource} from '../../api';
import {toHref} from '../../api/hateoas';
import {halResource} from '../../api/halResource';
import {Pagination} from '../../components/KlabisTable/Pagination';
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

const PAGE_SIZES = [10, 20, 50];
const DEFAULT_PAGE_SIZE = 20;

const feedFilterSchema = {
    page: {type: 'string', default: '0'},
    size: {type: 'string', default: String(DEFAULT_PAGE_SIZE)},
    type: {type: 'string'},
    unread: {type: 'boolean'},
} as const;

const toNonNegativeInt = (value: string, fallback: number): number => {
    const parsed = parseInt(value, 10);
    return Number.isNaN(parsed) || parsed < 0 ? fallback : parsed;
};

const useFeedPaging = () => {
    const {values, setValues} = useUrlFilters(feedFilterSchema);
    const page = toNonNegativeInt(values.page, 0);
    const requestedSize = toNonNegativeInt(values.size, DEFAULT_PAGE_SIZE);
    const size = PAGE_SIZES.includes(requestedSize) ? requestedSize : DEFAULT_PAGE_SIZE;
    return {page, size, type: values.type, unread: values.unread, setValues};
};

const buildFeedHref = (href: string, params: Record<string, string | number | boolean>): string => {
    const url = new URL(href.replace(/\{[^}]*\}/g, ''), 'http://placeholder');
    Object.entries(params).forEach(([key, value]) => url.searchParams.set(key, String(value)));
    return `${url.pathname}${url.search}`;
};

type NotificationTypeOption = NonNullable<NonNullable<GetNotificationTypesResource['_embedded']>['notificationTypes']>[number];

const NotificationTypeFilter = ({typesHref, value, onChange}: {
    typesHref: string;
    value: string;
    onChange: (type: string) => void;
}): ReactElement => {
    const {items: options} = useHalCollection<NotificationTypeOption>(typesHref);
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
    const {page, size, type, unread, setValues} = useFeedPaging();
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

    let emptyText: string = labels.notifications.feedEmpty;
    if (unread) {
        emptyText = labels.notifications.feedEmptyUnread;
    } else if (type) {
        emptyText = labels.notifications.feedEmptyForType;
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
                                            onChange={newType => setValues({type: newType, page: '0'})}/>
                )}
                <FilterCheckbox label={labels.notifications.unreadOnly} checked={unread}
                                onChange={checked => setValues({unread: checked, page: '0'})}/>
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

            {(notifications.length > 0 || page > 0) && (
                <Pagination
                    count={feed.page?.totalElements ?? notifications.length}
                    page={feed.page?.number ?? page}
                    rowsPerPage={feed.page?.size ?? size}
                    rowsPerPageOptions={PAGE_SIZES}
                    onPageChange={newPage => setValues({page: String(newPage)})}
                    onRowsPerPageChange={newSize => setValues({size: String(newSize), page: '0'})}
                    labelRowsPerPage={labels.notifications.rowsPerPage}
                />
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
    const {page, size, type, unread} = useFeedPaging();

    if (!feedHref) {
        return null;
    }

    const pagedHref = buildFeedHref(feedHref, {page, size, ...(type && {type}), ...(unread && {unread: true})});

    return (
        <HalRouteProvider routeLink={{href: pagedHref}} keepPreviousData>
            <NotificationFeedView/>
        </HalRouteProvider>
    );
};
