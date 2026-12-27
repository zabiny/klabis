import {type ReactElement, useState} from "react";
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
import {Button, Tooltip, RowActionButton} from "../../components/UI";
import {HalFormButton} from "../../components/HalNavigator2/HalFormButton.tsx";
import type {HalFormPanelRenderHelpers} from "../../components/HalNavigator2/HalFormPanel.tsx";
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
            {extraCount > 0 && (
                <span className="inline-flex items-center justify-center px-1.5 h-5 rounded-full bg-primary text-white text-xs font-medium whitespace-nowrap">
                    +{extraCount}
                </span>
            )}
        </span>
    );
};

const EventsPageContent = ({resourceData}: {resourceData: HalResponse}): ReactElement => {
    usePageTitle(labels.sections.events);
    const today = useTodayIso();
    const {navigateToResource, refetch} = useHalPageData();
    const {getUser} = useAuth();
    const {getById: getEventTypeById, eventTypes} = useEventTypes();
    const [isBulkSyncDialogOpen, setIsBulkSyncDialogOpen] = useState(false);
    const bulkSync = useAuthorizedMutation({method: 'POST'});
    const actionDialog = useTemplateDialog({size: '2xl'});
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
        const url = bulkSyncTemplate?.target;
        if (url) {
            bulkSync.mutate({url}, {onSuccess: () => refetch()});
        }
    };

    const renderActionsCell = ({item: event}: TableCellRenderProps<EventListData>) => {
        const actions = halResource(event);
        const newRegistrationAction = actions.link('newRegistration');
        const editRegistrationTarget = actions.template('editRegistration')?.template.target;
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

    return <div className="flex flex-col gap-8">
        <h1 className="text-3xl font-bold text-text-primary">{labels.sections.events}</h1>

        <div className="flex flex-col gap-4">
            <div className="flex items-center justify-between">
                <h2 className="text-xl font-bold text-text-primary">{labels.sections.eventsList}</h2>
                <div className="flex items-center gap-2">
                    {bulkSyncTemplate && (
                        <Button variant="secondary" onClick={startBulkSync}>
                            {labels.templates.syncAllUpcomingFromOris}
                        </Button>
                    )}
                    <ImportOrisEventsButton resource={resourceData}/>
                    <HalFormButton name="createEvent" modal={false} fieldsFactory={eventFormFieldsFactory}
                                   submitButtonLabel={labels.eventForm.createSubmit}>
                        {(helpers: HalFormPanelRenderHelpers) => (
                            <EventFormLayout {...helpers} intro={labels.eventForm.draftNotice}/>
                        )}
                    </HalFormButton>
                </div>
            </div>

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
            >
                <TableCell sortable column={"eventDate"}
                           dataRender={({value}) => typeof value === 'string' ? formatDate(value) : ''}>{labels.tables.date}</TableCell>
                <TableCell<EventListData> sortable column={"name"}
                           dataRender={({value, item: event}) => {
                               if (event.status !== 'CANCELLED') return value as string;
                               // Non-managers see no status column, so the state is repeated for screen readers.
                               return (
                                   <span className="line-through opacity-60">
                                       {value as string}
                                       <span className="sr-only"> — {getEnumLabel('eventStatus', 'CANCELLED')}</span>
                                   </span>
                               );
                           }}>{labels.fields.name}</TableCell>
                <TableCell sortable column={"location"}
                           dataRender={({value}) => (value as string | null) ?? null}>{labels.fields.location}</TableCell>
                <TableCell sortable column={"organizer"}>{labels.fields.organizer}</TableCell>
                <TableCell column={"websiteUrl"}
                           dataRender={({value}) => value ? (
                               <a
                                   href={value as string}
                                   target="_blank"
                                   rel="noopener noreferrer"
                                   onClick={(e) => e.stopPropagation()}
                                   className="inline-flex text-primary hover:text-primary-hover"
                                   title={value as string}
                               >
                                   <ExternalLink className="w-4 h-4"/>
                               </a>
                           ) : null}>{labels.tables.web}</TableCell>
                <TableCell<EventListData> alwaysVisible column={"deadlines"}
                           dataRender={({item: event}) => {
                               const deadlines = event.deadlines;
                               if (!deadlines || deadlines.length === 0) return null;
                               const relevantIndex = getRelevantDeadlineIndex(deadlines, today);
                               const primary = deadlines[relevantIndex];
                               const activeOrdinal = relevantIndex + 1;

                               const badge = deadlines.length > 1 && (
                                   <span className="inline-flex items-center justify-center px-1.5 h-5 rounded-full bg-primary text-white text-xs font-medium whitespace-nowrap">
                                       {labels.ui.deadlineOrdinalShort(activeOrdinal)}
                                   </span>
                               );

                               const futureDeadlines = getFutureDeadlines(deadlines, today)
                                   .filter(({ordinal}) => ordinal > activeOrdinal);

                               return (
                                   <span className="inline-flex items-center gap-1.5">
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
                           }}>{labels.tables.registrationDeadline}</TableCell>
                <TableCell<EventListData> column={"_links"}
                           dataRender={({item}) => {
                               const coordinatorLinks = asLinkArray(item._links?.coordinator);
                               if (coordinatorLinks.length === 0) return null;
                               return <CoordinatorCellContent coordinatorLinks={coordinatorLinks}/>;
                           }}>{labels.tables.coordinator}</TableCell>
                <TableCell sortable column={"status"}
                           hidden={!canManageEvents}
                           dataRender={({value}) => typeof value === 'string' ? getEnumLabel('eventStatus', value) : ''}>{labels.tables.status}</TableCell>
                <TableCell<EventListData> column={"eventTypeId"}
                           dataRender={({item: event}) => {
                               const eventType = getEventTypeById(event.eventTypeId);
                               if (!eventType) return null;
                               return <EventTypeBadge eventType={eventType}/>;
                           }}>{labels.tables.eventType}</TableCell>
                <TableCell column={"_actions"} dataRender={renderActionsCell}>{labels.tables.actions}</TableCell>
            </HalEmbeddedTable>
        </div>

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
