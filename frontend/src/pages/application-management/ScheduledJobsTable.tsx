import {type ReactElement} from 'react';
import {Hourglass, Play, RefreshCw} from 'lucide-react';
import type {ListScheduledJobsItemResource} from '../../api';
import {halResource} from '../../api/halResource';
import {KlabisTable, TableCell} from '../../components/KlabisTable';
import {Badge, Button} from '../../components/UI';
import {labels} from '../../localization';
import {formatDateTime, formatDateTimeSeconds} from '../../utils/dateUtils';
import {formatElapsed, formatInterval} from '../../utils/duration';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type Job = ListScheduledJobsItemResource;

const texts = labels.scheduledJobs;

const JobName = ({job}: {job: Job}): ReactElement => {
    const jobTexts = texts.jobs[job.id ?? ''];
    return (
        <span className="flex flex-col">
            <span className="font-semibold">{jobTexts?.name ?? job.id}</span>
            {jobTexts && <span className="text-xs text-text-secondary">{jobTexts.description}</span>}
        </span>
    );
};

const Schedule = ({job}: {job: Job}): ReactElement => {
    if (job.cron) {
        return <span className="font-mono whitespace-nowrap">{job.cron}</span>;
    }
    return <span>{job.interval ? formatInterval(job.interval) : texts.noSchedule}</span>;
};

const CurrentState = ({state}: {state: Job['state']}): ReactElement | null => {
    if (state !== 'RUNNING' && state !== 'WAITING') {
        return null;
    }
    const Icon = state === 'RUNNING' ? RefreshCw : Hourglass;
    return (
        <Badge variant={state === 'RUNNING' ? 'info' : 'warning'} size="sm">
            <span className="inline-flex items-center gap-1">
                <Icon className="w-3 h-3" aria-hidden="true"/>
                {texts.states[state]}
            </span>
        </Badge>
    );
};

const PreviousRun = ({run}: {run: Job['lastRun']}): ReactElement => {
    if (!run) {
        return <span className="text-text-secondary">{texts.notRunYet}</span>;
    }
    return (
        <span className="flex flex-col items-end sm:items-start gap-0.5">
            <Badge variant={run.result === 'SUCCESS' ? 'success' : 'error'} size="sm">{texts.results[run.result]}</Badge>
            <span className="whitespace-nowrap">{formatDateTimeSeconds(run.startedAt)}</span>
            <span className="text-xs text-text-secondary">{texts.duration(formatElapsed(run.duration))}</span>
            {run.errorMessage && <span className="text-xs text-error [overflow-wrap:anywhere] max-w-xs">{run.errorMessage}</span>}
        </span>
    );
};

interface RunActionProps {
    job: Job;
    startingHrefs: ReadonlySet<string>;
    onRun: (href: string) => void;
}

const RunAction = ({job, startingHrefs, onRun}: RunActionProps): ReactElement => {
    const action = halResource(job).template('runScheduledJob');
    const href = action?.href;
    if (!action || !href) {
        return (
            <>
                <span aria-hidden="true" className="text-text-secondary">—</span>
                <span className="sr-only">{texts.actionUnavailable}</span>
            </>
        );
    }
    return (
        <Button variant="secondary" size="sm" className="whitespace-nowrap"
                startIcon={<Play className="w-4 h-4" aria-hidden="true"/>}
                disabled={startingHrefs.has(href)}
                onClick={() => onRun(href)}>
            {action.label}
        </Button>
    );
};

interface ScheduledJobsTableProps {
    jobs: Job[];
    startingHrefs: ReadonlySet<string>;
    onRun: (href: string) => void;
}

export const ScheduledJobsTable = ({jobs, startingHrefs, onRun}: ScheduledJobsTableProps): ReactElement => {
    usePageTitle(labels.nav['application-management']);

    return (
        <KlabisTable<Job> data={jobs} emptyMessage={texts.empty}>
            <TableCell<Job> column="job" dataRender={({item}) => <JobName job={item}/>}>
                {texts.columns.job}
            </TableCell>
            <TableCell<Job> column="schedule" dataRender={({item}) => <Schedule job={item}/>}>
                {texts.columns.schedule}
            </TableCell>
            <TableCell<Job> column="lastRun" dataRender={({item}) => (
                <span className="flex flex-col items-end sm:items-start gap-1">
                    <CurrentState state={item.state}/>
                    <PreviousRun run={item.lastRun}/>
                </span>
            )}>
                {texts.columns.lastRun}
            </TableCell>
            <TableCell<Job> column="nextRunAt" dataRender={({item}) => (
                <span className="whitespace-nowrap">{item.nextRunAt ? formatDateTime(item.nextRunAt) : texts.noNextRun}</span>
            )}>
                {texts.columns.nextRun}
            </TableCell>
            {/* Not "_actions": the mobile cards leave out such columns and the job could not be run there. */}
            <TableCell<Job> column="run" dataRender={({item}) => (
                <RunAction job={item} startingHrefs={startingHrefs} onRun={onRun}/>
            )}>
                {texts.columns.actions}
            </TableCell>
        </KlabisTable>
    );
};
