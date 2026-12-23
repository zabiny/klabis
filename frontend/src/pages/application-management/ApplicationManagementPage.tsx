import {type ReactElement, useRef, useState} from 'react';
import {useQueryClient} from '@tanstack/react-query';
import {useSearchParams} from 'react-router-dom';
import type {ListScheduledJobsItemResource} from '../../api';
import {Skeleton, TabButton} from '../../components/UI';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {useToast} from '../../contexts/toastContext';
import {invalidateAuthorizedQueries, useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {useHalCollection} from '../../hooks/useHalCollection';
import {useRootLinkHref} from '../../hooks/useRootNavigation';
import {describeError, labels} from '../../localization';
import {ErrorPage} from '../ErrorPage';
import ForbiddenPage from '../ForbiddenPage';
import {HalPageGate} from '../HalPageGate';
import {ScheduledJobsTable} from './ScheduledJobsTable';

type TabId = 'scheduled-jobs';

const BUSY_JOBS_REFRESH_MS = 2000;

const useRunJob = () => {
    const queryClient = useQueryClient();
    const {addToast} = useToast();
    const {mutateAsync} = useAuthorizedMutation({method: 'POST'});
    // A ref, because a double click comes faster than the re-render which disables the button.
    const inFlight = useRef(new Set<string>());
    const [startingHrefs, setStartingHrefs] = useState<ReadonlySet<string>>(new Set());

    const run = async (href: string) => {
        if (inFlight.current.has(href)) return;
        inFlight.current.add(href);
        setStartingHrefs(new Set(inFlight.current));

        try {
            await mutateAsync({url: href});
            addToast(labels.scheduledJobs.started, 'success');
        } catch (error) {
            addToast(describeError(error), 'error');
        }
        // Until the jobs are loaded again, the row still offers the run which was just requested.
        await invalidateAuthorizedQueries(queryClient);

        inFlight.current.delete(href);
        setStartingHrefs(new Set(inFlight.current));
    };

    return {run, startingHrefs};
};

// Loaded here and not taken from the route resource, which HalRouteProvider keeps for 5 minutes.
const ScheduledJobsTab = ({href}: {href: string}): ReactElement => {
    const [polling, setPolling] = useState(false);
    const {items, isLoading, error} = useHalCollection<ListScheduledJobsItemResource>(
        href, {refetchInterval: polling ? BUSY_JOBS_REFRESH_MS : undefined});
    const {run, startingHrefs} = useRunJob();

    const anyJobBusy = items.some(job => job.state === 'WAITING' || job.state === 'RUNNING');
    if (anyJobBusy !== polling) {
        setPolling(anyJobBusy);
    }

    return isLoading
        ? <Skeleton/>
        : <ScheduledJobsTable jobs={items} error={error} startingHrefs={startingHrefs} onRun={run}/>;
};

const ApplicationManagementContent = ({scheduledJobsHref}: {scheduledJobsHref: string}): ReactElement => {
    const [searchParams] = useSearchParams();
    const tabs: {id: TabId; label: string}[] = [
        {id: 'scheduled-jobs', label: labels.applicationManagement.tabScheduledJobs},
    ];
    const activeTab = tabs.find(tab => tab.id === searchParams.get('tab'))?.id ?? tabs[0].id;

    return (
        <div className="flex flex-col gap-8">
            <h1 className="text-3xl font-bold text-text-primary">{labels.nav['application-management']}</h1>

            <div className="flex flex-col gap-4">
                <div role="tablist" className="flex border-b border-border">
                    {tabs.map(tab => (
                        <TabButton key={tab.id} active={activeTab === tab.id} onClick={() => undefined}
                                   id={`application-management-tab-${tab.id}`}
                                   controls={`application-management-tabpanel-${tab.id}`}
                                   label={tab.label}/>
                    ))}
                </div>
                <div role="tabpanel" id={`application-management-tabpanel-${activeTab}`}
                     aria-labelledby={`application-management-tab-${activeTab}`}>
                    {activeTab === 'scheduled-jobs' && <ScheduledJobsTab href={scheduledJobsHref}/>}
                </div>
            </div>
        </div>
    );
};

export const ApplicationManagementPage = (): ReactElement => {
    const {data: scheduledJobsHref, isPending, error} = useRootLinkHref('scheduledJobs');

    if (error) {
        return <ErrorPage error={error}/>;
    }
    if (isPending) {
        return <Skeleton/>;
    }
    // The root offers the link to system administrators only.
    if (!scheduledJobsHref) {
        return <ForbiddenPage/>;
    }

    return (
        <HalRouteProvider routeLink={{href: scheduledJobsHref}}>
            <HalPageGate>
                {() => <ApplicationManagementContent scheduledJobsHref={scheduledJobsHref}/>}
            </HalPageGate>
        </HalRouteProvider>
    );
};
