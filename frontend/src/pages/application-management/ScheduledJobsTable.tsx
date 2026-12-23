import {type ReactElement} from 'react';
import {Hourglass, RefreshCw} from 'lucide-react';
import type {ListScheduledJobsItemResource} from '../../api';
import {KlabisTable, TableCell} from '../../components/KlabisTable';
import {Badge} from '../../components/UI';
import {labels} from '../../localization';
import {formatDateTime, formatDateTimeSeconds} from '../../utils/dateUtils';
import {formatElapsed, formatInterval} from '../../utils/duration';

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
            {run.errorMessage && <span className="text-xs text-error break-words max-w-xs">{run.errorMessage}</span>}
        </span>
    );
};

export const ScheduledJobsTable = ({jobs, error}: {jobs: Job[]; error: Error | null}): ReactElement => (
    <KlabisTable<Job> data={jobs} error={error} emptyMessage={texts.empty}>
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
    </KlabisTable>
);
