import type {ReactElement} from 'react';
import {Settings} from 'lucide-react';
import {useNavigate} from 'react-router-dom';
import clsx from 'clsx';
import type {GetNotificationCategoriesResource, GetNotificationFeedItemResource, GetNotificationFeedResource} from '../../api';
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
import {usePageTitle} from '../../hooks/usePageTitle.ts';

const CATEGORIES_STALE_TIME = Infinity;
const COUNT_STEP = 20;
const MAX_COUNT = 500;

const feedFilterSchema = {
    count: {type: 'string'},
    category: {type: 'string'},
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
    const setFilter = (patch: {category?: string; unread?: boolean}) => setValues({...patch, count: ''});
    const loadMore = (count: number) => setValues({count: String(count + COUNT_STEP)});
    return {count: toCount(values.count), category: values.category, unread: values.unread, setFilter, loadMore};
};

type NotificationCategoryOption = NonNullable<NonNullable<GetNotificationCategoriesResource['_embedded']>['notificationCategories']>[number];

const NotificationCategoryFilter = ({categoriesHref, value, onChange}: {
    categoriesHref: string;
    value: string;
    onChange: (category: string) => void;
}): ReactElement => {
    const {items: options} = useHalCollection<NotificationCategoryOption>(categoriesHref, {staleTime: CATEGORIES_STALE_TIME});
    const selected = options.some(option => option.category === value) ? value : '';

    return (
        <FilterSelect id="notification-category-filter" label={labels.notifications.categoryFilter}
                      value={selected} onChange={onChange}>
            <option value="">{labels.notifications.categoryFilterAll}</option>
            {options.map(option => (
                <option key={option.category} value={option.category}>{option.label}</option>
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
        <Card className={clsx(
            'p-4',
            !notification.read && 'border-l-4 border-l-primary bg-primary-subtle',
            // Only the border reacts: a stronger tint would make the grey date even harder to read
            interactive && 'group-hover:border-primary',
        )}>
            <div className="flex items-start justify-between gap-4">
                <div className="flex flex-col gap-1">
                    <span className={notification.read
                        ? 'font-medium text-text-primary'
                        : 'font-bold text-text-primary'}>
                        {notification.title}
                    </span>
                    <span className={clsx('text-sm', notification.read ? 'text-text-secondary' : 'text-text-primary')}>
                        {notification.text}
                    </span>
                </div>
                <div className="flex flex-col items-end gap-1 shrink-0">
                    {!notification.read && (
                        <span className="text-xs font-semibold text-primary-on-subtle">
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
        ? <button type="button" className="group w-full text-left" onClick={() => onOpen(notification, markReadTarget)}>{card}</button>
        : card;
};

const NotificationFeedContent = ({feed}: {feed: GetNotificationFeedResource}): ReactElement => {
    usePageTitle(labels.notifications.pageTitle);
    const navigate = useNavigate();
    const {mutate} = useAuthorizedMutation({method: 'POST'});
    const notifications = embeddedItems<GetNotificationFeedItemResource>(feed);
    const {count, category, unread, setFilter, loadMore} = useFeedFilters();
    const totalElements = feed.page?.totalElements ?? notifications.length;
    const canLoadMore = notifications.length < totalElements && count < MAX_COUNT;
    const categoriesLink = feed._links?.notificationCategories;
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
        emptyText = category ? labels.notifications.feedEmptyUnreadForCategory : labels.notifications.feedEmptyUnread;
    } else {
        emptyText = category ? labels.notifications.feedEmptyForCategory : labels.notifications.feedEmpty;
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
                {categoriesLink && (
                    <NotificationCategoryFilter categoriesHref={toHref(categoriesLink)} value={category}
                                                onChange={newCategory => setFilter({category: newCategory})}/>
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
    const {count, category, unread} = useFeedFilters();

    if (!feedHref) {
        return null;
    }

    const pagedHref = expandHref(feedHref, {page: 0, size: count, category, unread});

    return (
        <HalRouteProvider routeLink={{href: pagedHref}}>
            <NotificationFeedView/>
        </HalRouteProvider>
    );
};
