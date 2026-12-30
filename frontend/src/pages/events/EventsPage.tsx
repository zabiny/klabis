import {type ReactElement, type ReactNode, useState} from "react";
import type {HalResponse, Link, ListEventsItemResource} from "../../api";
import type {components} from "../../api/klabisApi";
import {TableCell} from "../../components/KlabisTable";
import type {TableCellRenderProps} from "../../components/KlabisTable/types.ts";
import {HalEmbeddedTable} from "../../components/HalNavigator2/HalEmbeddedTable.tsx";
import {useTemplateDialog} from "../../components/HalNavigator2/useTemplateDialog.tsx";
import {halResource} from "../../api/halResource";
import {asLinkArray, toHref} from "../../api/hateoas.ts";
import {useAuthorizedMutation, useAuthorizedQuery} from "../../hooks/useAuthorizedFetch.ts";
import {formatDate, getFutureDeadlines, getRelevantDeadlineIndex} from "../../utils/dateUtils.ts";
import {getActionVariant} from "../../utils/actionVariants.ts";
import {EventRegistrationDialog} from "../../components/events/EventRegistrationDialog.tsx";
import {useHalPageData} from "../../hooks/useHalPageData.ts";
import {getEnumLabel, labels} from "../../localization";
import {ImportOrisEventsButton} from "../../components/events/ImportOrisEventsButton.tsx";
import {BulkSyncResultSummary} from "../../components/events/BulkSyncResultSummary.tsx";
import {OrisSyncDialog} from "../../components/sync/OrisSyncDialog.tsx";
import {eventFormFieldsFactory} from "../../components/events/eventFormFieldsFactory.tsx";
import {Badge, Button, PageHeader, Tooltip, RowActionButton} from "../../components/UI";
import {EVENT_STATUS_VARIANT} from "./eventStatusVariant.ts";
import {HalFormTemplateButton} from "../../components/HalNavigator2/HalFormTemplateButton.tsx";
import {useInlineCreate} from "../../hooks/useInlineCreate.tsx";
import type {InlineFormLayout} from "../../hooks/inlineForm.tsx";
import {MemberDisplay} from "../../components/members/MemberDisplay.tsx";
import {ExternalLink, Globe, Pencil, UserMinus, UserPen, UserPlus, XCircle} from "lucide-react";
import {type CoordinatorOption, EventsFilterBar, type TagOption} from "../../components/events/EventsFilterBar.tsx";
import {EventFormLayout} from "../../components/events/EventFormLayout.tsx";
import {EventTypeBadge} from "../../components/events/EventTypeBadge.tsx";
import {SyncStatusIndicator} from "../../components/sync/SyncStatusIndicator.tsx";
import {useAuth} from "../../contexts/authContext";
import {useEventTypes} from "../../hooks/useEventTypes.ts";
import {useTodayIso} from "../../hooks/useNow.ts";
import {useEventsFilterState} from "./useEventsFilterState.ts";
import {HalPageGate} from "../HalPageGate.tsx";
import {usePageTitle} from "../../hooks/usePageTitle.ts";

type EventListData = ListEventsItemResource;

const ROW_ACTION_BUTTONS = [
    {name: 'updateEvent', icon: Pencil, label: labels.templates.updateEvent},
    {name: 'publishEvent', icon: Globe, label: labels.templates.publishEvent},
    {name: 'cancelEvent', icon: XCircle, label: labels.templates.cancelEvent},
    {name: 'registerForEvent', icon: UserPlus, label: labels.templates.registerForEvent},
    {name: 'unregisterFromEvent', icon: UserMinus, label: labels.templates.unregisterFromEvent},
];

interface CoordinatorCellProps {
    coordinatorLinks: Link[];
}

const CoordinatorCellContent = ({coordinatorLinks}: CoordinatorCellProps): ReactElement => {
    const firstLink = coordinatorLinks[0];
    const extraCount = coordinatorLinks.length - 1;

    return (
        <span className="inline-flex items-center gap-1.5">
            <MemberDisplay link={firstLink} linkToDetail/>
            {extraCount > 0 && <Badge size="sm">+{extraCount}</Badge>}
        </span>
    );
};

const renderEventForm: InlineFormLayout = (helpers) => (
    <div className="max-w-[720px]">
        <EventFormLayout {...helpers} intro={labels.eventForm.draftNotice}/>
    </div>
);

const EventsPageContent = ({resourceData}: {resourceData: HalResponse}): ReactElement => {
    usePageTitle(labels.sections.events);
    const today = useTodayIso();
    const {navigateToResource, refetch} = useHalPageData();
    const {getUser} = useAuth();
    const {getById: getEventTypeById, eventTypes} = useEventTypes();
    const [isBulkSyncDialogOpen, setIsBulkSyncDialogOpen] = useState(false);
    const bulkSync = useAuthorizedMutation({method: 'POST'});
    const actionDialog = useTemplateDialog({size: '2xl'});
    const create = useInlineCreate(resourceData, 'createEvent', {
        layout: renderEventForm,
        fieldsFactory: eventFormFieldsFactory,
        submitButtonLabel: labels.eventForm.createSubmit,
    });
    const [registrationTarget, setRegistrationTarget] = useState<Link | null>(null);
    const {filterValue, extraParams, defaultSort, handleFilterChange} = useEventsFilterState();
    const coordinatorOptionsLink = resourceData._links?.coordinatorOptions;
    const {data: coordinatorOptions} = useAuthorizedQuery<CoordinatorOption[]>(
        coordinatorOptionsLink ? toHref(coordinatorOptionsLink) : undefined,
        {staleTime: 5 * 60 * 1000},
    );

    const tagOptionsLink = resourceData._links?.tagOptions;
    const {data: tagOptions} = useAuthorizedQuery<TagOption[]>(
        tagOptionsLink ? toHref(tagOptionsLink) : undefined,
        {staleTime: 5 * 60 * 1000},
    );

    const bulkSyncTemplate = resourceData._templates?.syncAllUpcomingFromOris;
    // `status` is returned to everyone; `_templates.createEvent` is present exactly for EVENTS:MANAGE.
    const canManageEvents = Boolean(resourceData._templates?.createEvent);
    const showRegisteredByMeToggle = Boolean(getUser()?.memberId);

    const startBulkSync = () => {
        setIsBulkSyncDialogOpen(true);
        const url = halResource(resourceData).template('syncAllUpcomingFromOris')?.href;
        if (url) {
            bulkSync.mutate({url}, {onSuccess: () => refetch()});
        }
    };

    const renderActions = (event: EventListData) => {
        const actions = halResource(event);
        const newRegistrationAction = actions.link('newRegistration');
        const editRegistrationTarget = actions.template('editRegistration')?.href;
        const syncAction = actions.link('sync');

        return (
            <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                {newRegistrationAction && (
                    <RowActionButton
                        icon={UserPlus}
                        label={newRegistrationAction.label}
                        variant={getActionVariant('newRegistration')}
                        onClick={() => setRegistrationTarget(newRegistrationAction.link)}
                    />
                )}
                {editRegistrationTarget && (
                    <RowActionButton
                        icon={UserPen}
                        label={labels.templates.editRegistration}
                        variant={getActionVariant('editRegistration')}
                        onClick={() => setRegistrationTarget({href: editRegistrationTarget})}
                    />
                )}
                {ROW_ACTION_BUTTONS.filter(({name}) => name !== 'registerForEvent' || !newRegistrationAction).map(({name, icon, label}) => {
                    const action = actions.template(name);
                    return action && (
                        <RowActionButton
                            key={name}
                            icon={icon}
                            label={label}
                            variant={getActionVariant(name)}
                            onClick={() => {
                                if (name === 'updateEvent') {
                                    navigateToResource(event, {state: {editing: true}});
                                } else {
                                    actionDialog.open(action);
                                }
                            }}
                        />
                    );
                })}
                {syncAction && <SyncStatusIndicator syncLink={syncAction.link} mode="icon"/>}
            </div>
        );
    };

    const renderActionsCell = ({item}: TableCellRenderProps<EventListData>) => renderActions(item);

    const renderName = (event: EventListData): ReactNode => {
        if (event.status !== 'CANCELLED') return event.name;
        // Non-managers see no status column, so the state is repeated for screen readers.
        return (
            <span className="line-through text-text-muted">
                {event.name}
                <span className="sr-only"> — {getEnumLabel('eventStatus', 'CANCELLED')}</span>
            </span>
        );
    };

    const renderStatus = (status: string | undefined): ReactNode => status
        ? <Badge variant={EVENT_STATUS_VARIANT[status] ?? 'default'} size="sm">{getEnumLabel('eventStatus', status)}</Badge>
        : null;

    const renderWebsite = (url: string | undefined, label?: string): ReactNode => url ? (
        <a
            href={url}
            target="_blank"
            rel="noopener noreferrer"
            onClick={(e) => e.stopPropagation()}
            className="inline-flex items-center gap-1 text-link"
            title={url}
        >
            {label}
            <ExternalLink className="w-4 h-4"/>
        </a>
    ) : null;

    const renderDeadline = (event: EventListData): ReactNode => {
        const deadlines = event.deadlines;
        if (!deadlines || deadlines.length === 0) return null;
        const relevantIndex = getRelevantDeadlineIndex(deadlines, today);
        const primary = deadlines[relevantIndex];
        const activeOrdinal = relevantIndex + 1;

        const badge = deadlines.length > 1 && (
            <Badge variant="warning" size="sm">{labels.ui.deadlineOrdinalShort(activeOrdinal)}</Badge>
        );

        const futureDeadlines = getFutureDeadlines(deadlines, today)
            .filter(({ordinal}) => ordinal > activeOrdinal);

        return (
            <span className="num inline-flex items-center gap-1.5">
                <span>{formatDate(primary)}</span>
                {badge && (futureDeadlines.length > 0 ? (
                    <Tooltip
                        content={futureDeadlines
                            .map(({date, ordinal}) => `${labels.ui.deadlineOrdinal(ordinal)} ${formatDate(date)}`)
                            .join('\n')}
                    >
                        <span className="cursor-help">{badge}</span>
                    </Tooltip>
                ) : badge)}
            </span>
        );
    };

    const renderCoordinator = (event: EventListData): ReactNode => {
        const coordinatorLinks = asLinkArray(event._links?.coordinator);
        if (coordinatorLinks.length === 0) return null;
        return <CoordinatorCellContent coordinatorLinks={coordinatorLinks}/>;
    };

    const renderEventType = (event: EventListData): ReactNode => {
        const eventType = getEventTypeById(event.eventTypeId);
        return eventType ? <EventTypeBadge eventType={eventType}/> : null;
    };

    const renderMobileItem = (event: EventListData): ReactNode => {
        const coordinator = renderCoordinator(event);
        const deadline = renderDeadline(event);
        return (
            <div className="flex flex-col gap-1">
                <div className="flex flex-wrap items-center gap-2 text-[15px] font-medium text-text">
                    {renderName(event)}
                    {canManageEvents && renderStatus(event.status)}
                </div>
                <div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-[13px] text-text-muted">
                    <span className="num">{formatDate(event.eventDate ?? '')}</span>
                    {event.location && <span>{event.location}</span>}
                    {event.organizer && <span>{event.organizer}</span>}
                    {deadline && <span>{labels.tables.registrationDeadline}: {deadline}</span>}
                </div>
                <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-[13px] text-text-muted">
                    {renderEventType(event)}
                    {coordinator && <span>{labels.tables.coordinator}: {coordinator}</span>}
                    {renderWebsite(event.websiteUrl as string | undefined, labels.tables.web)}
                </div>
                {renderActions(event)}
            </div>
        );
    };

    if (create.isOpen) {
        return <div className="space-y-6">{create.form()}</div>;
    }

    return <div className="flex flex-col gap-4">
        <PageHeader
                title={labels.sections.events}
                actions={
                    <>
                        {bulkSyncTemplate && (
                            <Button variant="secondary" size="sm" onClick={startBulkSync}>
                                {labels.templates.syncAllUpcomingFromOris}
                            </Button>
                        )}
                        <ImportOrisEventsButton resource={resourceData}/>
                        {create.action && (
                            <HalFormTemplateButton
                                template={create.action.template}
                                templateName={create.action.name}
                                onClick={() => create.open()}
                            />
                        )}
                    </>
                }
            />

            <EventsFilterBar
                value={filterValue}
                onChange={handleFilterChange}
                showRegisteredByMeToggle={showRegisteredByMeToggle}
                eventTypes={eventTypes}
                coordinatorOptions={Array.isArray(coordinatorOptions) ? coordinatorOptions : undefined}
                tagOptions={Array.isArray(tagOptions) ? tagOptions : undefined}
            />

            <HalEmbeddedTable<EventListData>
                tableId={`events.${filterValue.timeWindow}`}
                defaultOrderBy={defaultSort.by}
                defaultOrderDirection={defaultSort.direction}
                extraParams={extraParams}
                onRowClick={navigateToResource}
                hideEmptyColumns={true}
                emptyMessage={labels.eventsFilter.emptyState}
                renderMobileItem={renderMobileItem}
            >
                <TableCell sortable column={"eventDate"}
                           dataRender={({value}) => typeof value === 'string' ? formatDate(value) : ''}>{labels.tables.date}</TableCell>
                <TableCell<EventListData> sortable column={"name"}
                           dataRender={({item}) => renderName(item)}>{labels.fields.name}</TableCell>
                <TableCell sortable column={"location"}
                           dataRender={({value}) => (value as string | null) ?? null}>{labels.fields.location}</TableCell>
                <TableCell sortable column={"organizer"}>{labels.fields.organizer}</TableCell>
                <TableCell<EventListData> column={"websiteUrl"}
                           dataRender={({item}) => renderWebsite(item.websiteUrl as string | undefined)}>{labels.tables.web}</TableCell>
                <TableCell<EventListData> alwaysVisible column={"deadlines"}
                           dataRender={({item}) => renderDeadline(item)}>{labels.tables.registrationDeadline}</TableCell>
                <TableCell<EventListData> column={"_links"}
                           dataRender={({item}) => renderCoordinator(item)}>{labels.tables.coordinator}</TableCell>
                <TableCell<EventListData> sortable column={"status"}
                           hidden={!canManageEvents}
                           dataRender={({item}) => renderStatus(item.status)}>{labels.tables.status}</TableCell>
                <TableCell<EventListData> column={"eventTypeId"}
                           dataRender={({item}) => renderEventType(item)}>{labels.tables.eventType}</TableCell>
                <TableCell column={"_actions"} dataRender={renderActionsCell}>{labels.tables.actions}</TableCell>
            </HalEmbeddedTable>

        {isBulkSyncDialogOpen && (
            <OrisSyncDialog
                title={labels.dialogTitles.syncAllUpcomingFromOris}
                sync={bulkSync}
                onClose={() => setIsBulkSyncDialogOpen(false)}
            >
                {(result) => <BulkSyncResultSummary result={result as components['schemas']['BulkSyncResult'] | null}/>}
            </OrisSyncDialog>
        )}

        {actionDialog.dialog}

        {registrationTarget && (
            <EventRegistrationDialog
                key={registrationTarget.href}
                registration={registrationTarget}
                onClose={() => setRegistrationTarget(null)}
                onChanged={refetch}
            />
        )}
    </div>;
}

export const EventsPage = (): ReactElement => (
    <HalPageGate>
        {(resourceData) => <EventsPageContent resourceData={resourceData}/>}
    </HalPageGate>
);
