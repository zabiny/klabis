import {type ReactElement, useMemo, useState} from 'react';
import {useLocation} from 'react-router-dom';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {EventRegistrationDialog} from '../../components/events/EventRegistrationDialog.tsx';
import {OwnRegistrationColumn} from '../../components/events/OwnRegistrationColumn.tsx';
import {FinanceTransactionDialog} from '../../components/finance/FinanceTransactionDialog.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {useEventTypes} from '../../hooks/useEventTypes.ts';
import {useInlineEditing} from '../../hooks/useInlineEditing.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import type {GetEventResource, HalFormsTemplate, Link as HalLink} from '../../api';
import {labels} from '../../localization';
import {EventDeadlinesCard} from './EventDeadlinesCard.tsx';
import {EventDetailEditForm} from './EventDetailEditForm.tsx';
import {EventDetailHeader} from './EventDetailHeader.tsx';
import {EventDetailTabs} from './EventDetailTabs.tsx';
import {EventInfoCard, EventMemberInfoCard} from './EventInfoCard.tsx';
import {EventSharedServicesCard} from './EventSharedServicesCard.tsx';

type EventDetail = GetEventResource;

export const EventDetailPage = (): ReactElement => (
    <HalPageGate<EventDetail>>
        {(resourceData) => <EventDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);

// The update is a PATCH, so its template marks nothing required, but the event cannot be saved without these.
const REQUIRED_EDIT_FIELDS = new Set(['name', 'eventDate', 'organizer', 'siUsage']);

interface EventDetailContentProps {
    resourceData: EventDetail;
}

const EventDetailContent = ({resourceData}: EventDetailContentProps): ReactElement => {
    const {refetch} = useHalPageData<EventDetail>();
    const {getById: getEventTypeById} = useEventTypes();
    const location = useLocation();
    const initialEditing = !!(location.state as { editing?: boolean })?.editing;
    const [registrationDialog, setRegistrationDialog] = useState<{link: HalLink; confirmUnregister?: boolean} | null>(null);
    const [transactionDialogAccount, setTransactionDialogAccount] = useState<HalLink | null>(null);

    const openRegistrationDialog = (link: HalLink | null) => setRegistrationDialog(link && {link});

    const event = resourceData;
    usePageTitle(event.name);
    const ownRegistrationLink = event._links?.ownRegistration;
    const template: HalFormsTemplate | null = event._templates?.updateEvent ?? null;

    const {isEditing, enrichedTemplate, enrichedFieldNames, startEditing, cancelEditing, postprocessPayload} =
        useInlineEditing(template, resourceData as Record<string, unknown>, {initialEditing});

    const editTemplate = useMemo(() => enrichedTemplate && {
        ...enrichedTemplate,
        properties: enrichedTemplate.properties.map(
            (property) => REQUIRED_EDIT_FIELDS.has(property.name) ? {...property, required: true} : property),
    }, [enrichedTemplate]);

    const renderView = (): ReactElement => {
        const showOwnRegistration = ownRegistrationLink !== undefined;

        return (
            <div className="flex flex-col gap-8">
                <BackLink parent={{path: '/events', title: labels.nav.events}}/>

                <EventDetailHeader
                    event={event}
                    eventType={event.eventTypeId ? getEventTypeById(event.eventTypeId) : undefined}
                    onEdit={startEditing}
                    onRegister={openRegistrationDialog}
                />

                <hr className="border-border"/>

                <div className={`grid gap-8 ${showOwnRegistration ? 'lg:grid-cols-2' : ''}`}>
                    <div className="flex flex-col gap-8">
                        <EventInfoCard event={event}/>

                        {event.memberInfo && <EventMemberInfoCard memberInfo={event.memberInfo}/>}

                        {event.deadlines && event.deadlines.length > 0 && (
                            <EventDeadlinesCard deadlines={event.deadlines}/>
                        )}

                        {event.sharedServicesSummary && (
                            <EventSharedServicesCard summary={event.sharedServicesSummary}/>
                        )}
                    </div>
                    {showOwnRegistration && ownRegistrationLink && (
                        <OwnRegistrationColumn
                            ownRegistrationLink={ownRegistrationLink}
                            transportMode={event.transportMode}
                            onEdit={openRegistrationDialog}
                            onUnregister={(link) => setRegistrationDialog({link, confirmUnregister: true})}
                        />
                    )}
                </div>

                <EventDetailTabs
                    event={event}
                    onOpenRegistrationDialog={openRegistrationDialog}
                    onOpenTransactionDialog={setTransactionDialogAccount}
                />
            </div>
        );
    };

    return (
        <>
            {isEditing && editTemplate ? (
                <EventDetailEditForm
                    event={event}
                    template={editTemplate}
                    fieldNames={enrichedFieldNames}
                    postprocessPayload={postprocessPayload}
                    onClose={cancelEditing}
                />
            ) : renderView()}
            {registrationDialog && (
                <EventRegistrationDialog
                    key={registrationDialog.link.href}
                    registration={registrationDialog.link}
                    startWithUnregisterConfirmation={registrationDialog.confirmUnregister}
                    onClose={() => setRegistrationDialog(null)}
                    onChanged={refetch}
                />
            )}
            {transactionDialogAccount && (
                <FinanceTransactionDialog
                    key={transactionDialogAccount.href}
                    accountLink={transactionDialogAccount}
                    onClose={() => setTransactionDialogAccount(null)}
                    defaultNote={event.name}
                />
            )}
        </>
    );
};
