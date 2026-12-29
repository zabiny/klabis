import {type ReactElement, useState} from 'react';
import {Link as RouterLink} from 'react-router-dom';
import {UserPlus} from 'lucide-react';
import {Button} from '../UI';
import {DashboardList, DashboardListItem} from './DashboardList';
import {EventRegistrationDialog} from '../events/EventRegistrationDialog';
import {useUpcomingDeadlines} from '../../hooks/useUpcomingDeadlines';
import {formatDate} from '../../utils/dateUtils';
import {toRoutePath} from '../../api/apiPath';
import {labels} from '../../localization/labels';
import type {Link} from '../../api';

const SHOW_ALL_DEADLINES_PATH = '/events?status=ACTIVE&deadlineWithin=P7D&notRegisteredBy=me';

export interface UpcomingDeadlinesWidgetProps {
    upcomingDeadlinesHref: string | undefined;
}

export const UpcomingDeadlinesWidget = ({upcomingDeadlinesHref}: UpcomingDeadlinesWidgetProps): ReactElement | null => {
    const [registrationTarget, setRegistrationTarget] = useState<Link | null>(null);
    const {items, totalElements, refetch} = useUpcomingDeadlines(upcomingDeadlinesHref);

    const hasMore = totalElements > items.length;

    if (!upcomingDeadlinesHref || items.length === 0) {
        return null;
    }

    return (
        <>
            <DashboardList
                title={labels.dashboard.upcomingDeadlinesTitle}
                footer={hasMore && (
                    <RouterLink to={SHOW_ALL_DEADLINES_PATH} className="text-sm font-medium text-link hover:underline">
                        {labels.dashboard.showAllDeadlines}
                    </RouterLink>
                )}
            >
                {items.map((item) => (
                    <DashboardListItem
                        key={item.selfHref}
                        to={toRoutePath(item.selfHref)}
                        date={item.eventDate}
                        name={item.name}
                        subtitle={<span className="num">
                            {formatDate(item.eventDate)}
                            {item.deadline && (
                                <span className="ml-2">
                                    · {labels.dashboard.deadlinePrefix} {formatDate(item.deadline)}
                                </span>
                            )}
                        </span>}
                        trailing={item.newRegistration && (
                            <Button
                                variant="secondary"
                                size="sm"
                                className="shrink-0 whitespace-nowrap"
                                startIcon={<UserPlus className="w-4 h-4"/>}
                                onClick={(e) => {
                                    e.preventDefault();
                                    setRegistrationTarget(item.newRegistration ?? null);
                                }}
                            >
                                {labels.dashboard.registerForEvent}
                            </Button>
                        )}
                    />
                ))}
            </DashboardList>

            {registrationTarget && (
                <EventRegistrationDialog
                    key={registrationTarget.href}
                    registration={registrationTarget}
                    onClose={() => setRegistrationTarget(null)}
                    onChanged={refetch}
                />
            )}
        </>
    );
};
