import {type ReactElement, type ReactNode, useMemo, useState} from 'react';
import {Link, useLocation, useSearchParams} from 'react-router-dom';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {Badge, Button, Card, DetailRow, TabButton} from '../../components/UI';
import {EventAccommodationTab} from '../../components/events/EventAccommodationTab.tsx';
import {EventTransportTab} from '../../components/events/EventTransportTab.tsx';
import {OwnRegistrationColumn} from '../../components/events/OwnRegistrationColumn.tsx';
import {EventRegistrationDialog} from '../../components/events/EventRegistrationDialog.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {type FormRenderHelpers} from '../../components/HalNavigator2/halforms';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {TableCell} from '../../components/KlabisTable';
import {useTodayIso} from '../../hooks/useNow.ts';
import {formatDate, formatDateTime, getRelevantDeadlineIndex} from '../../utils/dateUtils.ts';
import type {GetEventItemResource, GetEventResource, HalResourceLinks, Link as HalLink} from '../../api';
import type {components} from '../../api/klabisApi';
import type {HalFormsTemplate} from '../../api';
import {asLinkArray, toHref} from '../../api/hateoas.ts';
import {halResource} from '../../api/halResource.ts';
import {toRoutePath} from '../../api/apiPath';
import {getActionVariant} from '../../utils/actionVariants.ts';
import {useInlineEditing} from '../../hooks/useInlineEditing.ts';
import {labels, getEnumLabel} from '../../localization';
import {EventFormLayout} from '../../components/events/EventFormLayout.tsx';
import {formatMoney} from '../../utils/money.ts';
import {EventCategoryRemovalWarning} from '../../components/events/EventCategoryRemovalWarning.tsx';
import {AssignedTagsRow} from '../../components/tags/AssignedTagsRow.tsx';
import {EventTypeBadge} from '../../components/events/EventTypeBadge.tsx';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import {useEventTypes} from '../../hooks/useEventTypes.ts';
import {Banknote, Bus, Check, ClipboardCheck, Download, FileX, Undo2, Eye, Globe, List, Pencil, Tags, UserPlus, Users, XCircle} from 'lucide-react';
import {MemberDisplay} from '../../components/members/MemberDisplay.tsx';
import {eventFormFieldsFactory} from '../../components/events/eventFormFieldsFactory.tsx';
import type {TableCellRenderProps} from '../../components/KlabisTable/types.ts';
import {FinanceTransactionDialog} from '../../components/finance/FinanceTransactionDialog.tsx';

type EventCategory = components['schemas']['EventCategoryDto'];

type EventDetail = GetEventResource;

type RegistrationData = GetEventItemResource;

const EVENT_TAB_PARAM = 'tab';

type EventTab = 'registrations' | 'transport' | 'accommodation';

const ActionLink = ({link, label, icon}: {link: HalResourceLinks | undefined; label: string; icon: ReactNode}): ReactElement | null => (
    link ? (
        <Link
            to={toRoutePath(toHref(link))}
            className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-bg-secondary"
        >
            {icon}
            {label}
        </Link>
    ) : null
);

const STATUS_VARIANT: Record<string, 'default' | 'primary' | 'success' | 'warning' | 'error' | 'info'> = {
    DRAFT: 'default',
    ACTIVE: 'success',
    FINISHED: 'info',
    CANCELLED: 'error',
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
                <TableCell column="registrationTime" sortable dataRender={({value}) => formatDateTime(value as string)}>{labels.tables.registeredAt}</TableCell>
                <TableCell column="_actions" dataRender={renderActionsCell} alwaysVisible>{labels.tables.actions}</TableCell>
            </HalEmbeddedTable>
            {excuseDialog.dialog}
        </>
    );
};

// The update is a PATCH, so its template marks nothing required, but the event cannot be saved without these.
const REQUIRED_EDIT_FIELDS = new Set(['name', 'eventDate', 'organizer', 'siUsage']);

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
    const [unregisterDialogTarget, setUnregisterDialogTarget] = useState<HalLink | null>(null);
    const [newRegistrationTarget, setNewRegistrationTarget] = useState<HalLink | null>(null);

    const event = resourceData;
    const statusVariant = event.status ? (STATUS_VARIANT[event.status] ?? 'default') : 'default';
    const isCancelled = event.status === 'CANCELLED';
    // Present for every event paired with ORIS and visible to every signed-in user.
    const orisImported = !!resourceData._links?.sync;

    const transportLink = asLinkArray(resourceData._links?.transport)[0];
    const accommodationLink = asLinkArray(resourceData._links?.accommodation)[0];
    const availableTabs: EventTab[] = [
        resourceData._links?.registrations && 'registrations',
        transportLink && 'transport',
        accommodationLink && 'accommodation',
    ].filter((tab): tab is EventTab => !!tab);
    const requestedTab = searchParams.get(EVENT_TAB_PARAM);
    const activeTab = availableTabs.find((tab) => tab === requestedTab) ?? availableTabs[0];
    const selectTab = (tab: EventTab) => setSearchParams(
        tab === 'registrations' ? {} : {[EVENT_TAB_PARAM]: tab},
        {replace: true},
    );

    const tagsLink = resourceData._links?.tags;
    const accommodationListLink = resourceData._links?.['accommodation-list'];
    const rollCallLink = resourceData._links?.rollCall;
    const registeredListLink = resourceData._links?.registeredList;
    const transportListLink = resourceData._links?.transportList;
    const registrationManagementLink = resourceData._links?.registrationManagement;
    const newRegistrationLink = asLinkArray(resourceData._links?.newRegistration)[0];
    const ownRegistrationLink = resourceData._links?.ownRegistration;

    const template: HalFormsTemplate | null = resourceData?._templates?.updateEvent ?? null;
    const hasEditTemplate = template !== null;

    const {isEditing, enrichedTemplate, enrichedFieldNames, startEditing, cancelEditing, postprocessPayload} =
        useInlineEditing(template, resourceData as Record<string, unknown>, {initialEditing});

    const editTemplate = useMemo(() => enrichedTemplate && {
        ...enrichedTemplate,
        properties: enrichedTemplate.properties.map(
            (property) => REQUIRED_EDIT_FIELDS.has(property.name) ? {...property, required: true} : property),
    }, [enrichedTemplate]);

    const renderEditForm = (helpers: FormRenderHelpers): ReactElement => (
        <div className="flex flex-col gap-4">
            <div>
                <Link to="/events" className="text-sm text-primary hover:text-primary-light">
                    {labels.ui.backToList}
                </Link>
            </div>
            <div className="flex flex-col gap-2 sm:flex-row sm:items-start sm:justify-between">
                <div className="flex flex-col gap-1">
                    <h1 className="text-3xl font-bold text-text-primary">{event.name}</h1>
                    <p className="text-sm text-text-secondary">
                        {labels.eventForm.editSubtitle(event.status ? getEnumLabel('eventStatus', event.status) : '')}
                    </p>
                </div>
                {orisImported && (
                    <Badge variant="info" size="sm" className="self-start !rounded-full border border-info !bg-info-bg">
                        {labels.eventForm.orisBadge}
                    </Badge>
                )}
            </div>
            <EventFormLayout
                {...helpers}
                hasField={(name) => enrichedFieldNames.has(name)}
                orisImported={orisImported}
                categoriesWarning={
                    <EventCategoryRemovalWarning
                        originalCategories={event.categories ?? []}
                        registrations={event._embedded?.registrationDtoList ?? []}
                    />
                }
            />
        </div>
    );

    const renderContent = () => {
        const showOwnRegistration = ownRegistrationLink !== undefined;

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
                            <Badge variant={statusVariant} size="sm">
                                {event.status ? getEnumLabel('eventStatus', event.status) : event.status}
                            </Badge>
                            <SyncStatusIndicator syncLink={resourceData._links?.sync} mode="icon+date"/>
                            {event.eventTypeId && (() => {
                                const eventType = getEventTypeById(event.eventTypeId);
                                return eventType ? <EventTypeBadge eventType={eventType}/> : null;
                            })()}
                        </div>
                        {isCancelled && event.cancellationReason && (
                            <p className="text-sm text-error">{event.cancellationReason}</p>
                        )}
                    </div>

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
                        <HalFormButton name="changeEventTags" modal={true} variant="secondary" icon={<Tags className="w-4 h-4"/>}/>
                        <ActionLink link={rollCallLink} label={labels.buttons.rollCall} icon={<ClipboardCheck className="w-4 h-4"/>}/>
                    </div>
                </div>

                <hr className="border-border"/>

                <div className={`grid gap-8 ${showOwnRegistration ? 'lg:grid-cols-2' : ''}`}>
                    <div className="flex flex-col gap-8">
                        <Card className="p-6">
                            <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.eventInfo}</h3>
                            <dl>
                                <DetailRow label={labels.fields.eventDate}>{formatDate(event.eventDate)}</DetailRow>
                                {event.location && (
                                    <DetailRow label={labels.fields.location}>{event.location}</DetailRow>
                                )}
                                {event.organizer && (
                                    <DetailRow label={labels.fields.organizer}>{event.organizer}</DetailRow>
                                )}
                                {event.websiteUrl && (
                                    <DetailRow label={labels.fields.websiteUrl}>
                                        <a
                                            href={event.websiteUrl}
                                            target="_blank"
                                            rel="noopener noreferrer"
                                            className="text-primary hover:text-primary-light underline"
                                        >
                                            {event.websiteUrl}
                                        </a>
                                    </DetailRow>
                                )}
                                {event.ranking && (
                                    <DetailRow label={labels.fields.ranking}>
                                        <span className="inline-flex items-center gap-2">
                                            <Badge variant="default" size="sm">{event.ranking.shortName}</Badge>
                                            <span>{event.ranking.name}</span>
                                        </span>
                                    </DetailRow>
                                )}
                                {event.baseEntryFee && (
                                    <DetailRow label={labels.fields.baseEntryFee}>
                                        {formatMoney(event.baseEntryFee)}
                                    </DetailRow>
                                )}
                                {event.categories && event.categories.length > 0 && (
                                    <DetailRow label={labels.fields.categories}>
                                        <div className="flex flex-wrap gap-1.5">
                                            {event.categories.map(category => (
                                                <Badge key={category.id} variant="info" size="sm">{category.name}</Badge>
                                            ))}
                                        </div>
                                    </DetailRow>
                                )}
                                {tagsLink && <AssignedTagsRow tagsLink={tagsLink}/>}
                                {resourceData._links?.coordinator && (
                                    <DetailRow label={labels.fields.coordinators}>
                                        <div className="flex flex-col gap-1">
                                            {asLinkArray(resourceData._links.coordinator).map((link) => (
                                                <span key={toHref(link)}>
                                                    <MemberDisplay link={link} linkToDetail/>
                                                </span>
                                            ))}
                                        </div>
                                    </DetailRow>
                                )}
                            </dl>
                        </Card>

                        {event.memberInfo && (
                            <Card className="p-6">
                                <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.memberInfo}</h3>
                                <p className="whitespace-pre-line text-text-primary">{event.memberInfo}</p>
                            </Card>
                        )}

                        {event.deadlines && event.deadlines.length > 0 && (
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

                        {event.sharedServicesSummary && (
                            <Card className="p-6">
                                <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.sharedServices}</h3>
                                <ul className="space-y-1">
                                    {event.sharedServicesSummary.sharedTransport && (
                                        <li className="text-text-primary">
                                            {labels.ui.sharedTransportStatus(event.sharedServicesSummary.sharedTransport)}
                                        </li>
                                    )}
                                    {event.sharedServicesSummary.sharedAccommodation && (
                                        <li className="text-text-primary">
                                            {labels.ui.sharedAccommodationStatus(event.sharedServicesSummary.sharedAccommodation)}
                                        </li>
                                    )}
                                </ul>
                            </Card>
                        )}
                    </div>
                    {showOwnRegistration && ownRegistrationLink && (
                        <OwnRegistrationColumn
                            ownRegistrationLink={ownRegistrationLink}
                            transportMode={event.transportMode}
                            onEdit={setRegistrationDialogTarget}
                            onUnregister={setUnregisterDialogTarget}
                        />
                    )}
                </div>

                {availableTabs.length >= 2 && (
                    <div role="tablist" className="flex border-b border-border">
                        {availableTabs.map((tab) => (
                            <TabButton
                                key={tab}
                                active={tab === activeTab}
                                onClick={() => selectTab(tab)}
                                label={labels.events.tabs[tab]}
                            />
                        ))}
                    </div>
                )}

                {activeTab === 'registrations' && (
                    <div className="flex flex-col gap-4">
                        {availableTabs.length < 2 && (
                            <h2 className="text-xl font-bold text-text-primary">{labels.sections.registrations}</h2>
                        )}
                        <div className="flex flex-wrap gap-3">
                            <HalFormButton name="discoverOrisRegistrations" modal={true} variant="secondary" icon={<Download className="w-4 h-4"/>}/>
                            <ActionLink link={registrationManagementLink} label={labels.buttons.registrationManagement} icon={<Users className="w-4 h-4"/>}/>
                            <ActionLink link={registeredListLink} label={labels.buttons.registeredList} icon={<List className="w-4 h-4"/>}/>
                        </div>
                        <HalSubresourceProvider subresourceLinkName="registrations">
                            <RegistrationsTable
                                event={event}
                                onOpenRegistrationDialog={setRegistrationDialogTarget}
                                onOpenTransactionDialog={setTransactionDialogAccount}
                            />
                        </HalSubresourceProvider>
                    </div>
                )}

                {activeTab === 'transport' && transportLink && (
                    <div className="flex flex-col gap-4">
                        <div className="flex flex-wrap gap-3">
                            <ActionLink link={transportListLink} label={labels.buttons.transportList} icon={<Bus className="w-4 h-4"/>}/>
                        </div>
                        <EventTransportTab transportLink={transportLink} busCapacity={event.busCapacity}/>
                    </div>
                )}

                {activeTab === 'accommodation' && accommodationLink && (
                    <div className="flex flex-col gap-4">
                        <div className="flex flex-wrap gap-3">
                            <ActionLink link={accommodationListLink} label={labels.buttons.accommodationList} icon={<List className="w-4 h-4"/>}/>
                        </div>
                        <EventAccommodationTab accommodationLink={accommodationLink}/>
                    </div>
                )}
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

    const unregisterDialogJsx = (
        <EventRegistrationDialog
            registration={unregisterDialogTarget}
            startWithUnregisterConfirmation
            onClose={() => setUnregisterDialogTarget(null)}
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

    if (isEditing && editTemplate) {
        // The ranking choice takes the short name, the resource carries the whole ranking.
        const formData = {...resourceData, ranking: resourceData.ranking?.shortName};
        return (
            <>
                <HalFormDisplay
                    template={editTemplate}
                    templateName="updateEvent"
                    resourceData={formData as Record<string, unknown>}
                    onClose={cancelEditing}
                    postprocessPayload={postprocessPayload}
                    successMessage={labels.ui.savedSuccessfully}
                    submitButtonLabel={labels.buttons.saveChanges}
                    submitIcon={<Check className="w-4 h-4"/>}
                    customLayout={renderEditForm}
                    fieldsFactory={eventFormFieldsFactory}
                />
                {registrationEditDialogJsx}
                {unregisterDialogJsx}
                {newRegistrationDialogJsx}
                {financeTransactionDialogJsx}
            </>
        );
    }

    return (
        <>
            {renderContent()}
            {registrationEditDialogJsx}
            {unregisterDialogJsx}
            {newRegistrationDialogJsx}
            {financeTransactionDialogJsx}
        </>
    );
};
