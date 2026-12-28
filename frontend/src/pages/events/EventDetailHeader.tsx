import type {ReactElement} from 'react';
import {ClipboardCheck, Globe, Pencil, Tags, UserPlus, XCircle} from 'lucide-react';
import {Badge, Button, PageHeader} from '../../components/UI';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {SyncStatusIndicator} from '../../components/sync/SyncStatusIndicator.tsx';
import {EventTypeBadge} from '../../components/events/EventTypeBadge.tsx';
import type {EventTypeCatalogItem} from '../../hooks/useEventTypes.ts';
import type {GetEventResource, Link as HalLink} from '../../api';
import {asLinkArray} from '../../api/hateoas.ts';
import {getActionVariant} from '../../utils/actionVariants.ts';
import {labels, getEnumLabel} from '../../localization';
import {EventActionLink} from './EventActionLink.tsx';

const STATUS_VARIANT: Record<string, 'default' | 'primary' | 'success' | 'warning' | 'error' | 'info'> = {
    DRAFT: 'default',
    ACTIVE: 'success',
    FINISHED: 'info',
    CANCELLED: 'error',
};

interface EventDetailHeaderProps {
    event: GetEventResource;
    eventType: EventTypeCatalogItem | undefined;
    onEdit: () => void;
    onRegister: (registrationLink: HalLink) => void;
}

export const EventDetailHeader = ({event, eventType, onEdit, onRegister}: EventDetailHeaderProps): ReactElement => {
    const statusVariant = event.status ? (STATUS_VARIANT[event.status] ?? 'default') : 'default';
    const isCancelled = event.status === 'CANCELLED';
    const hasEditTemplate = !!event._templates?.updateEvent;
    const rollCallLink = event._links?.rollCall;
    const newRegistrationLink = asLinkArray(event._links?.newRegistration)[0];

    return (
        <PageHeader
            breadcrumbs={<BackLink parent={{path: '/events', title: labels.nav.events}}/>}
            title={event.name}
            titleClassName={isCancelled ? 'line-through opacity-60' : undefined}
            badges={
                <>
                    <Badge variant={statusVariant} size="sm">
                        {event.status ? getEnumLabel('eventStatus', event.status) : event.status}
                    </Badge>
                    <SyncStatusIndicator syncLink={event._links?.sync} mode="icon+date"/>
                    {eventType && <EventTypeBadge eventType={eventType}/>}
                </>
            }
            meta={isCancelled && event.cancellationReason && (
                <p className="text-sm text-danger">{event.cancellationReason}</p>
            )}
            actions={
                <>
                    {hasEditTemplate && (
                        <Button
                            variant="primary"
                            onClick={onEdit}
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
                            onClick={() => onRegister(newRegistrationLink)}
                            startIcon={<UserPlus className="w-4 h-4"/>}
                        >
                            {labels.templates.registerForEvent}
                        </Button>
                    )}
                    <HalFormButton name="changeEventTags" modal={true} variant="secondary" icon={<Tags className="w-4 h-4"/>}/>
                    <EventActionLink link={rollCallLink} label={labels.buttons.rollCall} icon={<ClipboardCheck className="w-4 h-4"/>}/>
                </>
            }
        />
    );
};
