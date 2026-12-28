import {type ReactElement, useState} from 'react';
import {labels} from '../../localization';
import {KlabisTableWithQuery} from '../KlabisTable';
import {FilterCheckbox} from '../UI';
import {parseHalHref, serializeHalHref} from '../../api/hateoas';
import {toApiHref} from '../../api/apiPath';
import type {components} from '../../api/klabisApi';
import {attemptColumns} from './syncAttemptColumns';

type SyncAttempt = components['schemas']['EntityModelSyncAttemptResponse'];

const HISTORY_SIZE = 10;

const buildHistoryHref = (href: string, includeUnchanged: boolean): string => {
    const target = parseHalHref(toApiHref(href));
    if (includeUnchanged) target.searchParams.set('includeUnchanged', 'true');
    return serializeHalHref(target);
};

export const SyncAttemptHistory = ({href}: {href: string}): ReactElement => {
    const [includeUnchanged, setIncludeUnchanged] = useState(false);

    return (
        <div className="flex flex-col gap-2" data-testid="sync-overlay-history">
            <p className="text-[13px] font-semibold uppercase tracking-wide text-text-muted">{labels.sync.historyHeading}</p>
            <FilterCheckbox label={labels.syncOverview.filters.includeUnchanged} checked={includeUnchanged}
                            onChange={setIncludeUnchanged}/>
            <div className="max-h-64 overflow-auto">
                <KlabisTableWithQuery<SyncAttempt>
                    key={String(includeUnchanged)}
                    link={{href: buildHistoryHref(href, includeUnchanged)}}
                    defaultRowsPerPage={HISTORY_SIZE}
                    emptyMessage={labels.sync.historyEmpty}
                >
                    {attemptColumns.startedAt}
                    {attemptColumns.trigger}
                    {attemptColumns.direction}
                    {attemptColumns.outcome}
                    {attemptColumns.failureReason}
                    {attemptColumns.performedBy}
                </KlabisTableWithQuery>
            </div>
        </div>
    );
};
