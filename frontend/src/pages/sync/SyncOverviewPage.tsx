import {type ReactElement, useMemo} from 'react';
import {Link, useSearchParams} from 'react-router-dom';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {KlabisTableWithQuery, TableCell} from '../../components/KlabisTable';
import {Button, ListItem, PageHeader, SectionCard, Skeleton, TabButton} from '../../components/UI';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {useRootResource} from '../../hooks/useRootNavigation.ts';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import type {components} from '../../api/klabisApi';
import type {HalResourceLinks, HalResponse} from '../../api';
import {asLinkArray, toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath';
import {formatDateTimeSeconds} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';
import {attemptColumns, enumCell} from '../../components/sync/syncAttemptColumns.tsx';
import {SyncAttemptFilterBar} from './SyncAttemptFilterBar.tsx';
import {toQuery, type SyncAttemptFilters} from './syncAttemptsQuery.ts';
import {enumLabelOrEmpty} from '../../components/sync/syncAttemptFormat.ts';
import {useUrlFilters} from '../../hooks/useUrlFilters.ts';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type SyncRecordItem = components['schemas']['SyncRecordSummaryResponse'] & {_links?: HalResponse['_links']};
type SyncAttemptItem = components['schemas']['EntityModelSyncAttemptResponse'];

const syncStateIndicator = (item: {_links?: unknown}) => {
    const links = item._links as Record<string, HalResourceLinks> | undefined;
    const syncLink = links?.syncState ? asLinkArray(links.syncState)[0] : undefined;
    return syncLink
        ? <span onClick={(e) => e.stopPropagation()}>
            <SyncStatusIndicator syncLink={syncLink} mode="icon"/>
        </span>
        : null;
};

const entityLabelCell = ({value, item}: {value: unknown; item: {_links?: unknown}}) => {
    const links = item._links as Record<string, HalResourceLinks> | undefined;
    const label = typeof value === 'string' ? value : '';
    return links?.entity
        ? <Link to={toRoutePath(toHref(links.entity))}
                onClick={(e) => e.stopPropagation()}
                className="text-link hover:underline">{label}</Link>
        : label;
};

const columnLabels = labels.syncOverview.columns;

const joined = (...parts: (string | null | undefined)[]) => parts.filter(Boolean).join(' · ');

const attemptListItem = (attempt: SyncAttemptItem): ReactElement => (
    <ListItem
        title={entityLabelCell({value: attempt.entityLabel, item: attempt})}
        meta={<>
            <div>{joined(formatDateTimeSeconds(attempt.startedAt), enumLabelOrEmpty('syncEntityType', attempt.entityType))}</div>
            <div>{joined(
                enumLabelOrEmpty('syncOutcome', attempt.outcome),
                enumLabelOrEmpty('syncTrigger', attempt.trigger),
                enumLabelOrEmpty('syncDirection', attempt.direction),
            )}</div>
            {attempt.failureReason && <div>{columnLabels.failureReason}: {attempt.failureReason}</div>}
            {attempt.performedBy && <div>{columnLabels.performedBy}: {attempt.performedBy}</div>}
        </>}
        trailing={syncStateIndicator(attempt)}
    />
);

const lastSuccessfulSync = (value: unknown): string =>
    typeof value === 'string' ? formatDateTimeSeconds(value) : labels.sync.neverSynced;

const recordListItem = (record: SyncRecordItem): ReactElement => (
    <ListItem
        title={entityLabelCell({value: record.entityLabel, item: record})}
        meta={<>
            <div>{joined(enumLabelOrEmpty('syncEntityType', record.entityType), enumLabelOrEmpty('syncStatus', record.status))}</div>
            <div>{columnLabels.lastSuccessfulSyncAt}: {lastSuccessfulSync(record.lastSuccessfulSyncAt)}</div>
            <div>{columnLabels.failedAttempts}: {record.failedAttemptsSinceLastSuccess}</div>
        </>}
        trailing={syncStateIndicator(record)}
    />
);

const AttemptsTab = (): ReactElement => {
    const {values, setValues} = useUrlFilters({
        entityType: {type: 'string'},
        outcome: {type: 'string'},
        dateFrom: {type: 'string'},
        dateTo: {type: 'string'},
        includeUnchanged: {type: 'boolean'},
    });
    const filters = values as SyncAttemptFilters;
    const extraParams = useMemo(() => toQuery(filters), [filters]);

    return (
        <div className="flex flex-col gap-4">
            <SyncAttemptFilterBar value={filters} onChange={setValues}/>
            <HalEmbeddedTable<SyncAttemptItem>
                tableId="sync.attempts"
                emptyMessage={Object.keys(extraParams).length > 0
                    ? labels.syncOverview.emptyFiltered
                    : labels.syncOverview.empty}
                extraParams={extraParams}
                renderMobileItem={attemptListItem}
            >
                {attemptColumns.startedAt}
                <TableCell column="entityLabel" dataRender={entityLabelCell}>
                    {labels.syncOverview.columns.entity}
                </TableCell>
                <TableCell column="entityType" dataRender={enumCell('syncEntityType')}>
                    {labels.syncOverview.columns.entityType}
                </TableCell>
                {attemptColumns.trigger}
                {attemptColumns.direction}
                {attemptColumns.outcome}
                {attemptColumns.failureReason}
                {attemptColumns.performedBy}
                <TableCell column="_links-syncState"
                           dataRender={({item}) => syncStateIndicator(item)}>
                    {labels.syncOverview.columns.status}
                </TableCell>
            </HalEmbeddedTable>
        </div>
    );
};

const AttentionTab = ({href}: {href: string}): ReactElement => (
    <KlabisTableWithQuery<SyncRecordItem>
        link={{href}}
        tableId="sync.attention"
        emptyMessage={labels.syncOverview.attentionEmpty}
        renderMobileItem={recordListItem}
    >
        <TableCell column="entityLabel" dataRender={entityLabelCell}>
            {labels.syncOverview.columns.entity}
        </TableCell>
        <TableCell column="entityType" dataRender={enumCell('syncEntityType')}>
            {labels.syncOverview.columns.entityType}
        </TableCell>
        <TableCell column="status" dataRender={enumCell('syncStatus')}>
            {labels.syncOverview.columns.currentStatus}
        </TableCell>
        <TableCell column="lastSuccessfulSyncAt"
                   dataRender={({value}) => lastSuccessfulSync(value)}>
            {labels.syncOverview.columns.lastSuccessfulSyncAt}
        </TableCell>
        <TableCell column="failedAttemptsSinceLastSuccess">
            {labels.syncOverview.columns.failedAttempts}
        </TableCell>
        <TableCell column="_links-syncState" dataRender={({item}) => syncStateIndicator(item)}>
            {labels.syncOverview.columns.status}
        </TableCell>
    </KlabisTableWithQuery>
);

const ClubKeySection = ({href}: {href: string}): ReactElement => {
    const {data} = useAuthorizedQuery(href);
    const state = data as (components['schemas']['ClubKeyStateResponse'] & HalResponse) | undefined;
    const resource = halResource(state);
    const setAction = resource.template('setClubKey');
    const setLabel = state?.isSet ? labels.syncOverview.clubKey.replace : setAction?.label;
    const clearAction = resource.template('clearClubKey');
    const dialog = useTemplateDialog({navigateOnSuccess: false});

    return (
        <SectionCard title={labels.syncOverview.clubKey.title} className="max-w-xl">
            {state && (
                <p className="mb-4 text-sm text-text">
                    {state.isSet ? labels.syncOverview.clubKey.held : labels.syncOverview.clubKey.notHeld}
                </p>
            )}
            <div className="flex flex-wrap gap-2">
                {setAction && <Button variant="secondary" onClick={() => dialog.open(setAction, {title: setLabel})}>{setLabel}</Button>}
                {clearAction && <Button variant="secondary" onClick={() => dialog.open(clearAction)}>{clearAction.label}</Button>}
            </div>
            {dialog.dialog}
        </SectionCard>
    );
};

type TabId = 'attention' | 'attempts' | 'settings';

const SyncOverviewContent = ({resourceData}: {resourceData?: HalResponse}): ReactElement => {
    usePageTitle(labels.syncOverview.title);
    const [searchParams, setSearchParams] = useSearchParams();
    const {data: root} = useRootResource();

    const attentionLink = resourceData?._links?.recordsNeedingAttention;
    const attentionHref = attentionLink ? toHref(attentionLink) : undefined;
    const clubKeyLink = root?._links?.orisClubKey;
    const clubKeyHref = clubKeyLink ? toHref(clubKeyLink) : undefined;

    const tabs: {id: TabId; label: string}[] = [
        ...(attentionHref ? [{id: 'attention' as const, label: labels.syncOverview.tabAttention}] : []),
        ...(resourceData ? [{id: 'attempts' as const, label: labels.syncOverview.tabAttempts}] : []),
        ...(clubKeyHref ? [{id: 'settings' as const, label: labels.syncOverview.tabSettings}] : []),
    ];

    const requested = searchParams.get('tab');
    const activeTab = tabs.find(tab => tab.id === requested)?.id ?? tabs[0].id;

    const setActiveTab = (tab: TabId) => setSearchParams((prev) => {
        const params = new URLSearchParams(prev);
        if (tab === tabs[0].id) params.delete('tab'); else params.set('tab', tab);
        return params;
    });

    return (
        <div className="flex flex-col gap-4">
            <PageHeader title={labels.syncOverview.title}/>

            <div className="flex flex-col gap-4">
                {tabs.length > 1 && (
                    <div role="tablist" className="flex overflow-x-auto overflow-y-hidden border-b border-border">
                        {tabs.map(tab => (
                            <TabButton key={tab.id} active={activeTab === tab.id} onClick={() => setActiveTab(tab.id)}
                                       id={`sync-tab-${tab.id}`} controls={`sync-tabpanel-${tab.id}`}
                                       label={tab.label}/>
                        ))}
                    </div>
                )}
                <div role="tabpanel" id={`sync-tabpanel-${activeTab}`} aria-labelledby={`sync-tab-${activeTab}`}>
                    {activeTab === 'attention' && attentionHref && <AttentionTab href={attentionHref}/>}
                    {activeTab === 'attempts' && <AttemptsTab/>}
                    {activeTab === 'settings' && clubKeyHref && <ClubKeySection href={clubKeyHref}/>}
                </div>
            </div>
        </div>
    );
};

export const SyncOverviewPage = (): ReactElement => {
    const {data: root} = useRootResource();

    if (!root) {
        return <Skeleton/>;
    }

    if (!root._links?.syncOverview && root._links?.orisClubKey) {
        return <SyncOverviewContent/>;
    }

    return (
        <HalPageGate>
            {(resourceData) => <SyncOverviewContent resourceData={resourceData}/>}
        </HalPageGate>
    );
};
