import type {ReactElement} from 'react';
import {Link, Navigate, Outlet, useLocation} from 'react-router-dom';
import {PageHeader, Skeleton} from '../../components/UI';
import {tabClassName} from '../../components/UI/tabClassName';
import {EVENT_SETTINGS_TAB_RELS, useEventSettingsTabs} from '../../hooks/useRootNavigation';
import {labels} from '../../localization';
import ForbiddenPage from '../ForbiddenPage';
import {EVENT_SETTINGS_BASE} from './eventSettingsBase';

export const EventSettingsPage = (): ReactElement => {
    const {data: items, isLoading} = useEventSettingsTabs();
    const {pathname} = useLocation();

    if (isLoading || !items) {
        return <Skeleton/>;
    }

    const availableRels = EVENT_SETTINGS_TAB_RELS.filter(rel => items.some(i => i.rel === rel));
    if (availableRels.length === 0) {
        return <ForbiddenPage/>;
    }

    const activeRel = availableRels.find(rel => pathname === `${EVENT_SETTINGS_BASE}/${rel}`);
    if (!activeRel) {
        return <Navigate to={`${EVENT_SETTINGS_BASE}/${availableRels[0]}`} replace/>;
    }

    return (
        <div className="flex flex-col gap-4">
            <PageHeader title={labels.nav['event-settings']}/>
            <nav aria-label={labels.nav['event-settings']} className="flex overflow-x-auto overflow-y-hidden border-b border-border">
                {availableRels.map(rel => (
                    <Link key={rel} to={`${EVENT_SETTINGS_BASE}/${rel}`}
                          aria-current={rel === activeRel ? 'page' : undefined}
                          className={`${tabClassName(rel === activeRel)} hover:text-text hover:no-underline`}>
                        {labels.nav[rel]}
                    </Link>
                ))}
            </nav>
            <Outlet/>
        </div>
    );
};
