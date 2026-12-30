import type {ReactElement} from 'react';
import {Badge, PageHeader} from '../../components/UI';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {EventFormLayout} from '../../components/events/EventFormLayout.tsx';
import {EventCategoryRemovalWarning} from '../../components/events/EventCategoryRemovalWarning.tsx';
import type {InlineFormHelpers} from '../../hooks/useInlineEditing.tsx';
import type {GetEventResource} from '../../api';
import {labels, getEnumLabel} from '../../localization';

type EventDetailEditFormProps = InlineFormHelpers & {event: GetEventResource};

export const EventDetailEditForm = ({event, ...helpers}: EventDetailEditFormProps): ReactElement => {
    // Present for every event paired with ORIS and visible to every signed-in user.
    const orisImported = !!event._links?.sync;

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                breadcrumbs={<BackLink parent={{path: '/events', title: labels.nav.events}}/>}
                title={event.name}
                meta={<span className="text-sm text-text-muted">{labels.eventForm.editSubtitle(event.status ? getEnumLabel('eventStatus', event.status) : '')}</span>}
                actions={orisImported && (
                    <Badge variant="info" size="sm" className="self-start !rounded-full border border-info">
                        {labels.eventForm.orisBadge}
                    </Badge>
                )}
            />
            <EventFormLayout
                {...helpers}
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
};
