import {type ReactElement, useMemo, useState} from 'react';
import {Check} from 'lucide-react';
import {useLocation} from 'react-router-dom';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {EventRegistrationDialog} from '../../components/events/EventRegistrationDialog.tsx';
import {OwnRegistrationColumn} from '../../components/events/OwnRegistrationColumn.tsx';
import {FinanceTransactionDialog} from '../../components/finance/FinanceTransactionDialog.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {useEventTypes} from '../../hooks/useEventTypes.ts';
import {useInlineEditing} from '../../hooks/useInlineEditing.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import type {GetEventResource, Link as HalLink} from '../../api';
import {eventFormFieldsFactory} from '../../components/events/eventFormFieldsFactory.tsx';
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
    // Temporary until the server declares the required fields on the updateEvent template.
    const editableEvent = useMemo(() => {
        const template = event._templates?.updateEvent;
        if (!template) return event;
        const properties = template.properties.map(
            (property) => REQUIRED_EDIT_FIELDS.has(property.name) ? {...property, required: true} : property);
        return {...event, _templates: {...event._templates, updateEvent: {...template, properties}}};
    }, [event]);

    // The ranking choice takes the short name, the resource carries the whole ranking.
    const editFormData = useMemo(() => ({...event, ranking: event.ranking?.shortName}), [event]);

    const edit = useInlineEditing(editableEvent, 'updateEvent', {
        initialEditing,
        formData: editFormData,
        fieldsFactory: eventFormFieldsFactory,
        submitIcon: <Check className="w-4 h-4"/>,
    });

    const renderView = (): ReactElement => {
        const showOwnRegistration = ownRegistrationLink !== undefined;

        return (
            <div className="flex flex-col gap-4">
                <EventDetailHeader
                    event={event}
                    eventType={event.eventTypeId ? getEventTypeById(event.eventTypeId) : undefined}
                    onEdit={edit.start}
                    onRegister={openRegistrationDialog}
                />

                <div className={`grid items-start gap-4 ${showOwnRegistration ? 'lg:grid-cols-3' : ''}`}>
                    <div className={`flex min-w-0 flex-col gap-4 ${showOwnRegistration ? 'lg:col-span-2' : ''}`}>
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
                            className="order-first lg:order-none"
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
            {edit.form((helpers) => <EventDetailEditForm {...helpers} event={event}/>) ?? renderView()}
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
