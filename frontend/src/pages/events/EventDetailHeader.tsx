import type {ReactElement} from 'react';
import {ClipboardCheck, Globe, Pencil, Tags, UserPlus, XCircle} from 'lucide-react';
import {Badge, Button} from '../../components/UI';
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
        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div className="flex flex-col gap-1">
                <div className="flex items-center gap-4 flex-wrap">
                    <h1 className={`text-3xl font-bold text-text-primary ${isCancelled ? 'line-through opacity-60' : ''}`}>{event.name}</h1>
                    <Badge variant={statusVariant} size="sm">
                        {event.status ? getEnumLabel('eventStatus', event.status) : event.status}
                    </Badge>
                    <SyncStatusIndicator syncLink={event._links?.sync} mode="icon+date"/>
                    {eventType && <EventTypeBadge eventType={eventType}/>}
                </div>
                {isCancelled && event.cancellationReason && (
                    <p className="text-sm text-error">{event.cancellationReason}</p>
                )}
            </div>

            <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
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
            </div>
        </div>
    );
};
