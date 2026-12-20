import {type ReactElement, type ReactNode, useState} from 'react';
import {Link, useLocation, useSearchParams} from 'react-router-dom';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {Badge, Button, Card, DetailRow, TabButton} from '../../components/UI';
import {EventTransportTab} from '../../components/events/EventTransportTab.tsx';
import {EventRegistrationDialog} from '../../components/events/EventRegistrationDialog.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {type FormRenderHelpers} from '../../components/HalNavigator2/halforms';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {HalRouteProvider, HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalRoute} from '../../contexts/halRouteContext.ts';
import {TableCell} from '../../components/KlabisTable';
import {useTodayIso} from '../../hooks/useNow.ts';
import {formatDate, formatDateTime, getRelevantDeadlineIndex} from '../../utils/dateUtils.ts';
import type {GetEventItemResource, GetEventResource, HalResourceLinks, Link as HalLink} from '../../api';
import type {components} from '../../api/klabisApi';
import type {HalFormsTemplate} from '../../api';
import {asLinkArray, toHref} from '../../api/hateoas.ts';
import {halResource} from '../../api/halResource.ts';
import {toRoutePath} from '../../api/apiPath';
import {renderYesNo} from '../../utils/formatters.ts';
import {TransportChoiceValue} from '../../components/events/TransportChoiceValue.tsx';
import {accommodationStatusLabel, wantsAccommodation} from '../../utils/accommodationChoice';
import {getActionVariant} from '../../utils/actionVariants.ts';
import {useInlineEditing} from '../../hooks/useInlineEditing.ts';
import {labels, getEnumLabel} from '../../localization';
import {EventAccommodationCapacityFields} from '../../components/events/EventAccommodationCapacityFields.tsx';
import {EventBusCapacityFields} from '../../components/events/EventBusCapacityFields.tsx';
import {EventSiPolicyFields} from '../../components/events/EventSiPolicyFields.tsx';
import {AssignedTagsRow} from '../../components/tags/AssignedTagsRow.tsx';
import {EventTypeBadge} from '../../components/events/EventTypeBadge.tsx';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import {useEventTypes} from '../../hooks/useEventTypes.ts';
import {Banknote, Bus, Check, ClipboardCheck, Download, FileX, Undo2, ExternalLink, Eye, Globe, List, Pencil, Tags, UserPen, UserPlus, Users, XCircle} from 'lucide-react';
import {MemberName} from '../../components/members/MemberName.tsx';
import {eventFormFieldsFactory} from '../../components/events/eventFormFieldsFactory.tsx';
import {transportModeHasBus} from '../../utils/transportMode.ts';
import type {TableCellRenderProps} from '../../components/KlabisTable/types.ts';
import {FinanceTransactionDialog} from '../../components/finance/FinanceTransactionDialog.tsx';

type EventCategory = components['schemas']['EventCategoryDto'];

type EventDetail = GetEventResource;

type RegistrationData = GetEventItemResource;

const EVENT_TAB_PARAM = 'tab';
const TRANSPORT_TAB = 'transport';

const STATUS_VARIANT: Record<string, 'default' | 'primary' | 'success' | 'warning' | 'error' | 'info'> = {
    DRAFT: 'default',
    ACTIVE: 'success',
    FINISHED: 'info',
    CANCELLED: 'error',
};

const CoordinatorDisplay = (): ReactElement => {
    const {resourceData, navigateToResource} = useHalRoute();
    return (
        <span className="inline-flex items-center gap-1.5">
            <MemberName/>
            {resourceData && (
                <button
                    onClick={() => navigateToResource(resourceData)}
                    className="text-primary hover:text-primary-light"
                    title={labels.ui.showMemberDetails}
                >
                    <ExternalLink className="w-4 h-4"/>
                </button>
            )}
        </span>
    );
};

export const EventDetailPage = (): ReactElement => (
    <HalPageGate<EventDetail>>
        {(resourceData) => <EventDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);

interface RegistrationsTableProps {
    event: EventDetail;
    onOpenRegistrationDialog: (registrationLink: HalLink | null) => void;
    onOpenTransactionDialog: (accountLink: HalLink) => void;
}

const RegistrationsTable = ({event, onOpenRegistrationDialog, onOpenTransactionDialog}: RegistrationsTableProps): ReactElement => {
    const excuseDialog = useTemplateDialog({size: 'md'});

    const renderActionsCell = ({item: registration}: TableCellRenderProps<RegistrationData>) => {
        const actions = halResource(registration);
        const editAction = actions.template('editRegistration');
        const accountAction = actions.link('recordTransaction');
        const registrationAction = actions.link('self');
        const syncAction = actions.link('sync');
        const excuseAction = actions.template('excuseRegistration');
        const withdrawExcuseAction = actions.template('withdrawExcuse');

        const rowAction = editAction
            ? {label: labels.templates.editRegistration, Icon: Pencil}
            : {label: labels.templates.showRegistrationDetail, Icon: Eye};

        const hasAnyAction = registrationAction || accountAction || syncAction || excuseAction || withdrawExcuseAction;
        if (!hasAnyAction) return null;

        return (
            <div className="flex items-center gap-1">
                {accountAction && (
                    <Button
                        variant="ghost"
                        size="sm"
                        aria-label={labels.finance.openTransactionDialogAriaLabel}
                        className="text-primary"
                        onClick={(e) => {
                            e.stopPropagation();
                            onOpenTransactionDialog(accountAction.link);
                        }}
                    >
                        <Banknote className="w-4 h-4"/>
                    </Button>
                )}
                {registrationAction && (
                    <Button
                        variant="ghost"
                        size="sm"
                        aria-label={rowAction.label}
                        title={rowAction.label}
                        onClick={(e) => {
                            e.stopPropagation();
                            onOpenRegistrationDialog(registrationAction.link);
                        }}
                    >
                        <rowAction.Icon className="w-4 h-4"/>
                    </Button>
                )}
                {excuseAction && (
                    <Button
                        variant="ghost"
                        size="sm"
                        aria-label={labels.templates.excuseRegistration}
                        title={labels.templates.excuseRegistration}
                        onClick={(e) => {
                            e.stopPropagation();
                            excuseDialog.open(excuseAction);
                        }}
                    >
                        <FileX className="w-4 h-4"/>
                    </Button>
                )}
                {withdrawExcuseAction && (
                    <Button
                        variant="ghost"
                        size="sm"
                        aria-label={labels.templates.withdrawExcuse}
                        title={labels.templates.withdrawExcuse}
                        onClick={(e) => {
                            e.stopPropagation();
                            excuseDialog.open(withdrawExcuseAction);
                        }}
                    >
                        <Undo2 className="w-4 h-4"/>
                    </Button>
                )}
                {syncAction && <SyncStatusIndicator syncLink={syncAction.link} mode="icon"/>}
            </div>
        );
    };

    return (
        <>
            <HalEmbeddedTable<RegistrationData> hideEmptyColumns defaultOrderBy="registrationTime">
                <TableCell column="firstName" sortable>{labels.fields.firstName}</TableCell>
                <TableCell<RegistrationData>
                    column="lastName"
                    sortable
                    dataRender={({value, item}) => (
                        <span className="inline-flex flex-wrap items-center gap-2">
                            {value as string}
                            {item.missingInOris === true && (
                                <Badge variant="warning">{labels.events.missingInOris}</Badge>
                            )}
                            {item.excused === true && (
                                <Badge variant="default">{labels.events.excused}</Badge>
                            )}
                            {item.excused === true && item.excuseReason && (
                                <span className="text-sm text-text-secondary">{item.excuseReason}</span>
                            )}
                        </span>
                    )}
                >{labels.fields.lastName}</TableCell>
                {event.categories && event.categories.length > 0 && (
                    <TableCell
                        column="category"
                        sortable
                        dataRender={({value}) => {
                            const category = value as EventCategory | null | undefined;
                            return category?.name ?? labels.ui.notProvided;
                        }}
                    >{labels.fields.categories}</TableCell>
                )}
                <TableCell
                    column="transportChoice"
                    dataRender={({value, item}) => (
                        <TransportChoiceValue
                            choice={value as string | undefined}
                            status={item.transportStatus as string | undefined}
                            mode={event.transportMode}
                            driverLink={asLinkArray((item._links as Record<string, HalResourceLinks> | undefined)?.transportDriver)[0]}
                        />
                    )}
                >{labels.fields.transportMode}</TableCell>
                {event.sharedAccommodationEnabled && (
                    <TableCell
                        column="accommodationChoice"
                        dataRender={({value, item}) => {
                            const wants = wantsAccommodation(value as string | undefined);
                            const status = wants ? accommodationStatusLabel(item.accommodationStatus as string | undefined) : undefined;
                            return <span>{renderYesNo(wants)}{status && <> (<span data-testid="accommodation-status">{status}</span>)</>}</span>;
                        }}
                    >{labels.fields.sharedAccommodationEnabled}</TableCell>
                )}
                <TableCell column="registrationTime" sortable dataRender={({value}) => formatDateTime(value as string)}>{labels.tables.registeredAt}</TableCell>
                <TableCell column="_actions" dataRender={renderActionsCell} alwaysVisible>{labels.tables.actions}</TableCell>
            </HalEmbeddedTable>
            {excuseDialog.dialog}
        </>
    );
};

interface EventDetailContentProps {
    resourceData: EventDetail;
}

const EventDetailContent = ({resourceData}: EventDetailContentProps): ReactElement => {
    const todayIso = useTodayIso();
    const {refetch} = useHalPageData<EventDetail>();
    const {getById: getEventTypeById} = useEventTypes();
    const location = useLocation();
    const [searchParams, setSearchParams] = useSearchParams();
    const initialEditing = !!(location.state as { editing?: boolean })?.editing;
    const [registrationDialogTarget, setRegistrationDialogTarget] = useState<HalLink | null>(null);
    const [transactionDialogAccount, setTransactionDialogAccount] = useState<HalLink | null>(null);
    const [newRegistrationTarget, setNewRegistrationTarget] = useState<HalLink | null>(null);

    const event = resourceData;
    const statusVariant = event.status ? (STATUS_VARIANT[event.status] ?? 'default') : 'default';
    const isCancelled = event.status === 'CANCELLED';

    const transportLink = asLinkArray(resourceData._links?.transport)[0];
    const showTransportTab = !!transportLink && searchParams.get(EVENT_TAB_PARAM) === TRANSPORT_TAB;
    const selectTab = (tab: string) => setSearchParams(
        tab === TRANSPORT_TAB ? {[EVENT_TAB_PARAM]: tab} : {},
        {replace: true},
    );

    const tagsLink = resourceData._links?.tags;
    const accommodationListLink = resourceData._links?.['accommodation-list'];
    const rollCallLink = resourceData._links?.rollCall;
    const registeredListLink = resourceData._links?.registeredList;
    const transportListLink = resourceData._links?.transportList;
    const registrationManagementLink = resourceData._links?.registrationManagement;
    const newRegistrationLink = asLinkArray(resourceData._links?.newRegistration)[0];
    const editRegistrationTarget = halResource(resourceData).template('editRegistration')?.template.target;
    const editRegistrationLink = editRegistrationTarget ? {href: editRegistrationTarget} : undefined;

    const template: HalFormsTemplate | null = resourceData?._templates?.updateEvent ?? null;
    const hasEditTemplate = template !== null;

    const {isEditing, enrichedTemplate, enrichedFieldNames, startEditing, cancelEditing, postprocessPayload} =
        useInlineEditing(template, resourceData as Record<string, unknown>, {initialEditing});

    const renderContent = (helpers?: FormRenderHelpers) => {
        const ri = (name: string): ReactNode =>
            isEditing && enrichedFieldNames.has(name) && helpers
                ? helpers.renderInput(name)
                : null;

        return (
            <div className="flex flex-col gap-8">
                <div>
                    <Link to="/events" className="text-sm text-primary hover:text-primary-light">
                        {labels.ui.backToList}
                    </Link>
                </div>

                <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                    <div className="flex flex-col gap-1">
                        <div className="flex items-center gap-4 flex-wrap">
                            <h1 className={`text-3xl font-bold text-text-primary ${isCancelled ? 'line-through opacity-60' : ''}`}>{event.name}</h1>
                            {!isEditing && (
                                <Badge variant={statusVariant} size="sm">
                                    {event.status ? getEnumLabel('eventStatus', event.status) : event.status}
                                </Badge>
                            )}
                            {!isEditing && (
                                <SyncStatusIndicator syncLink={resourceData._links?.sync} mode="icon+date"/>
                            )}
                            {!isEditing && event.eventTypeId && (() => {
                                const eventType = getEventTypeById(event.eventTypeId);
                                return eventType ? <EventTypeBadge eventType={eventType}/> : null;
                            })()}
                        </div>
                        {isCancelled && event.cancellationReason && (
                            <p className="text-sm text-error">{event.cancellationReason}</p>
                        )}
                    </div>

                    {!isEditing && (
                        <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
                            {hasEditTemplate && (
                                <Button
                                    variant="primary"
                                    onClick={startEditing}
                                    startIcon={<Pencil className="w-4 h-4"/>}
                                >
                                    {labels.templates.updateEvent}
                                </Button>
                            )}
                            <HalFormButton name="publishEvent" modal={true} icon={<Globe className="w-4 h-4"/>}/>
                            <HalFormButton name="cancelEvent" modal={true} icon={<XCircle className="w-4 h-4"/>}/>
                            {newRegistrationLink && (
                                <Button
                                    variant={getActionVariant('registerForEvent')}
                                    onClick={() => setNewRegistrationTarget(newRegistrationLink)}
                                    startIcon={<UserPlus className="w-4 h-4"/>}
                                >
                                    {labels.templates.registerForEvent}
                                </Button>
                            )}
                            {editRegistrationLink && (
                                <Button
                                    variant={getActionVariant('editRegistration')}
                                    onClick={() => setRegistrationDialogTarget(editRegistrationLink)}
                                    startIcon={<UserPen className="w-4 h-4"/>}
                                >
                                    {labels.templates.editRegistration}
                                </Button>
                            )}
                            <HalFormButton name="changeEventTags" modal={true} variant="secondary" icon={<Tags className="w-4 h-4"/>}/>
                            <HalFormButton name="discoverOrisRegistrations" modal={true} variant="secondary" icon={<Download className="w-4 h-4"/>}/>
                            {registrationManagementLink && (
                                <Link
                                    to={toRoutePath(toHref(registrationManagementLink))}
                                    className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-bg-secondary"
                                >
                                    <Users className="w-4 h-4"/>
                                    {labels.buttons.registrationManagement}
                                </Link>
                            )}
                            {accommodationListLink && (
                                <Link
                                    to={toRoutePath(toHref(accommodationListLink))}
                                    className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-bg-secondary"
                                >
                                    <List className="w-4 h-4"/>
                                    {labels.buttons.accommodationList}
                                </Link>
                            )}
                            {rollCallLink && (
                                <Link
                                    to={toRoutePath(toHref(rollCallLink))}
                                    className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-bg-secondary"
                                >
                                    <ClipboardCheck className="w-4 h-4"/>
                                    {labels.buttons.rollCall}
                                </Link>
                            )}
                            {registeredListLink && (
                                <Link
                                    to={toRoutePath(toHref(registeredListLink))}
                                    className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-bg-secondary"
                                >
                                    <List className="w-4 h-4"/>
                                    {labels.buttons.registeredList}
                                </Link>
                            )}
                            {transportListLink && (
                                <Link
                                    to={toRoutePath(toHref(transportListLink))}
                                    className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-bg-secondary"
                                >
                                    <Bus className="w-4 h-4"/>
                                    {labels.buttons.transportList}
                                </Link>
                            )}
                        </div>
                    )}
                </div>

                <hr className="border-border"/>

                {!isEditing && transportLink && (
                    <div role="tablist" className="flex border-b border-border">
                        <TabButton active={!showTransportTab} onClick={() => selectTab('detail')} label={labels.events.transportTab.detail}/>
                        <TabButton active={showTransportTab} onClick={() => selectTab(TRANSPORT_TAB)} label={labels.events.transportTab.transport}/>
                    </div>
                )}

                {!isEditing && showTransportTab && <EventTransportTab transportLink={transportLink}/>}

                {!(showTransportTab && !isEditing) && (<>
                <Card className="p-6">
                    <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.eventInfo}</h3>
                    <dl>
                        <DetailRow label={labels.fields.eventDate}>{ri('eventDate') ?? formatDate(event.eventDate)}</DetailRow>
                        {(isEditing || event.location) && (
                            <DetailRow label={labels.fields.location}>{ri('location') ?? event.location}</DetailRow>
                        )}
                        {(isEditing || event.organizer) && (
                            <DetailRow label={labels.fields.organizer}>{ri('organizer') ?? event.organizer}</DetailRow>
                        )}
                        {(isEditing || event.websiteUrl) && (
                            <DetailRow label={labels.fields.websiteUrl}>
                                {ri('websiteUrl') ?? (event.websiteUrl ? (
                                    <a
                                        href={event.websiteUrl}
                                        target="_blank"
                                        rel="noopener noreferrer"
                                        className="text-primary hover:text-primary-light underline"
                                    >
                                        {event.websiteUrl}
                                    </a>
                                ) : null)}
                            </DetailRow>
                        )}
                        {!isEditing && event.ranking && (
                            <DetailRow label={labels.fields.ranking}>
                                <span className="inline-flex items-center gap-2">
                                    <Badge variant="default" size="sm">{event.ranking.shortName}</Badge>
                                    <span>{event.ranking.name}</span>
                                </span>
                            </DetailRow>
                        )}
                        {isEditing && enrichedFieldNames.has('ranking') && (
                            <DetailRow label={labels.fields.ranking}>
                                {ri('ranking')}
                            </DetailRow>
                        )}
                        {!isEditing && event.baseEntryFee && (
                            <DetailRow label={labels.fields.baseEntryFee}>
                                {`${event.baseEntryFee.amount} ${event.baseEntryFee.currency}`}
                            </DetailRow>
                        )}
                        {isEditing && enrichedFieldNames.has('baseEntryFee') && (
                            <DetailRow label={labels.fields.baseEntryFee}>
                                {ri('baseEntryFee')}
                            </DetailRow>
                        )}
                        {isEditing && (
                            <DetailRow label={labels.fields.deadlines}>
                                {ri('deadlines')}
                            </DetailRow>
                        )}
                        {isEditing && enrichedFieldNames.has('transportMode') && (
                            <DetailRow label={labels.fields.transportMode}>
                                {ri('transportMode')}
                            </DetailRow>
                        )}
                        {isEditing && helpers && (
                            <EventBusCapacityFields
                                renderInput={helpers.renderInput}
                                hasField={(name) => enrichedFieldNames.has(name)}
                            />
                        )}
                        {isEditing && enrichedFieldNames.has('sharedAccommodationEnabled') && (
                            <DetailRow label={labels.fields.sharedAccommodationEnabled}>
                                {ri('sharedAccommodationEnabled')}
                            </DetailRow>
                        )}
                        {isEditing && helpers && (
                            <EventAccommodationCapacityFields
                                renderInput={helpers.renderInput}
                                hasField={(name) => enrichedFieldNames.has(name)}
                            />
                        )}
                        {!isEditing && event.transportMode != null && (
                            <DetailRow label={labels.fields.transportMode}>
                                {labels.enums.transportMode[event.transportMode]}
                            </DetailRow>
                        )}
                        {!isEditing && transportModeHasBus(event.transportMode) && (
                            <DetailRow label={labels.fields.busCapacity}>
                                {event.busCapacity != null
                                    ? labels.ui.busCapacitySummary(event.busCapacity)
                                    : labels.ui.unlimited}
                            </DetailRow>
                        )}
                        {!isEditing && transportModeHasBus(event.transportMode) && event.busCapacity != null && (
                            <DetailRow label={labels.fields.busSubstitutes}>
                                {event.busSubstitutes != null
                                    ? labels.ui.busSubstitutesSummary(event.busSubstitutes)
                                    : labels.ui.unlimited}
                            </DetailRow>
                        )}
                        {!isEditing && event.sharedAccommodationEnabled != null && (
                            <DetailRow label={labels.fields.sharedAccommodationEnabled}>
                                {renderYesNo(event.sharedAccommodationEnabled)}
                            </DetailRow>
                        )}
                        {!isEditing && event.sharedAccommodationEnabled && (
                            <DetailRow label={labels.fields.accommodationCapacity}>
                                {event.accommodationCapacity != null
                                    ? labels.ui.accommodationCapacitySummary(event.accommodationCapacity)
                                    : labels.ui.unlimited}
                            </DetailRow>
                        )}
                        {!isEditing && event.sharedAccommodationEnabled && event.accommodationCapacity != null && (
                            <DetailRow label={labels.fields.accommodationSubstitutes}>
                                {event.accommodationSubstitutes != null
                                    ? labels.ui.accommodationSubstitutesSummary(event.accommodationSubstitutes)
                                    : labels.ui.unlimited}
                            </DetailRow>
                        )}
                        {isEditing && helpers && (
                            <EventSiPolicyFields
                                renderInput={helpers.renderInput}
                                hasField={(name) => enrichedFieldNames.has(name)}
                            />
                        )}
                        {!isEditing && event.siUsage && (
                            <DetailRow label={labels.fields.siUsage}>
                                {getEnumLabel('siUsage', event.siUsage)}
                            </DetailRow>
                        )}
                        {!isEditing && event.siUsage && event.siUsage !== 'NOT_USED' && (
                            <DetailRow label={labels.fields.siRentalAllowed}>
                                {renderYesNo(event.siRentalAllowed ?? false)}
                            </DetailRow>
                        )}
                        {(isEditing || (event.categories && event.categories.length > 0)) && (
                            <DetailRow label={labels.fields.categories}>
                                {ri('categories') ?? (
                                    <div className="flex flex-wrap gap-1.5">
                                        {event.categories?.map(category => (
                                            <Badge key={category.id} variant="info" size="sm">{category.name}</Badge>
                                        ))}
                                    </div>
                                )}
                            </DetailRow>
                        )}
                        {isEditing && (
                            <DetailRow label={labels.fields.eventTypeId}>
                                {ri('eventTypeId')}
                            </DetailRow>
                        )}
                        {isEditing && (
                            <DetailRow label={labels.fields.coordinators}>
                                {ri('coordinators')}
                            </DetailRow>
                        )}
                        {!isEditing && tagsLink && <AssignedTagsRow tagsLink={tagsLink}/>}
                        {!isEditing && resourceData._links?.coordinator && (
                            <DetailRow label={labels.fields.coordinators}>
                                <div className="flex flex-col gap-1">
                                    {asLinkArray(resourceData._links.coordinator).map((link) => (
                                        <HalRouteProvider key={toHref(link)} routeLink={link}>
                                            <CoordinatorDisplay/>
                                        </HalRouteProvider>
                                    ))}
                                </div>
                            </DetailRow>
                        )}
                    </dl>
                </Card>

                {(isEditing ? enrichedFieldNames.has('memberInfo') : !!event.memberInfo) && (
                    <Card className="p-6">
                        <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.memberInfo}</h3>
                        {isEditing
                            ? <DetailRow label={labels.fields.memberInfo}>{ri('memberInfo')}</DetailRow>
                            : <p className="whitespace-pre-line text-text-primary">{event.memberInfo}</p>}
                    </Card>
                )}

                {isEditing && (
                    <div className="flex justify-end gap-3 pt-4 border-t border-border">
                        <Button variant="secondary" onClick={cancelEditing}>
                            {labels.buttons.cancel}
                        </Button>
                        {helpers?.renderField('submit')}
                    </div>
                )}

                {!isEditing && event.deadlines && event.deadlines.length > 0 && (
                    <Card className="p-6">
                        <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.deadlines}</h3>
                        <ul className="space-y-1">
                            {(() => {
                                const relevantIndex = getRelevantDeadlineIndex(event.deadlines!, todayIso);
                                return event.deadlines!.map((deadline, index) => {
                                    const isRelevant = index === relevantIndex;
                                    return (
                                        <li key={deadline} className="flex items-center gap-2 text-text-primary">
                                            <span className="text-text-secondary">{labels.ui.deadlineOrdinal(index + 1)}</span>
                                            <span className={isRelevant ? 'font-bold text-primary' : undefined}>{formatDate(deadline)}</span>
                                            {isRelevant && (
                                                <span className="text-xs font-medium text-primary">{labels.ui.currentDeadline}</span>
                                            )}
                                        </li>
                                    );
                                });
                            })()}
                        </ul>
                    </Card>
                )}

                {!isEditing && event.sharedServicesSummary && (
                    <Card className="p-6">
                        <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.sharedServices}</h3>
                        <ul className="space-y-1">
                            {event.sharedServicesSummary.sharedTransport && (
                                <li className="text-text-primary">
                                    {labels.ui.sharedTransportCount(
                                        event.sharedServicesSummary.sharedTransport.count ?? 0,
                                        event.sharedServicesSummary.sharedTransport.capacity,
                                        event.sharedServicesSummary.sharedTransport.substitutesWaiting)}
                                </li>
                            )}
                            {event.sharedServicesSummary.sharedAccommodation && (
                                <li className="text-text-primary">
                                    {labels.ui.sharedAccommodationCount(
                                        event.sharedServicesSummary.sharedAccommodation.count ?? 0,
                                        event.sharedServicesSummary.sharedAccommodation.capacity,
                                        event.sharedServicesSummary.sharedAccommodation.substitutesWaiting)}
                                </li>
                            )}
                        </ul>
                    </Card>
                )}

                {!isEditing && resourceData._links?.registrations && (
                    <div className="flex flex-col gap-4">
                        <h2 className="text-xl font-bold text-text-primary">{labels.sections.registrations}</h2>
                        <HalSubresourceProvider subresourceLinkName="registrations">
                            <RegistrationsTable
                                event={event}
                                onOpenRegistrationDialog={setRegistrationDialogTarget}
                                onOpenTransactionDialog={setTransactionDialogAccount}
                            />
                        </HalSubresourceProvider>
                    </div>
                )}
                </>)}
            </div>
        );
    };

    const handleRegistrationDialogClose = () => setRegistrationDialogTarget(null);

    const financeTransactionDialogJsx = transactionDialogAccount && (
        <FinanceTransactionDialog
            accountLink={transactionDialogAccount}
            isOpen={true}
            onClose={() => setTransactionDialogAccount(null)}
            defaultNote={event.name}
        />
    );

    const registrationEditDialogJsx = (
        <EventRegistrationDialog
            registration={registrationDialogTarget}
            onClose={handleRegistrationDialogClose}
            onChanged={refetch}
        />
    );

    const newRegistrationDialogJsx = (
        <EventRegistrationDialog
            registration={newRegistrationTarget}
            onClose={() => setNewRegistrationTarget(null)}
            onChanged={refetch}
        />
    );

    if (isEditing && enrichedTemplate) {
        return (
            <>
                <HalFormDisplay
                    template={enrichedTemplate}
                    templateName="updateEvent"
                    resourceData={resourceData as Record<string, unknown>}
                    onClose={cancelEditing}
                    postprocessPayload={postprocessPayload}
                    successMessage={labels.ui.savedSuccessfully}
                    submitButtonLabel={labels.buttons.saveChanges}
                    submitIcon={<Check className="w-4 h-4"/>}
                    customLayout={renderContent}
                    fieldsFactory={eventFormFieldsFactory}
                />
                {registrationEditDialogJsx}
                {newRegistrationDialogJsx}
                {financeTransactionDialogJsx}
            </>
        );
    }

    return (
        <>
            {renderContent() as ReactElement}
            {registrationEditDialogJsx}
            {newRegistrationDialogJsx}
            {financeTransactionDialogJsx}
        </>
    );
};
