import type {ReactElement} from 'react';
import {Link} from 'react-router-dom';
import {Check} from 'lucide-react';
import {Badge} from '../../components/UI';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {type FormRenderHelpers} from '../../components/HalNavigator2/halforms';
import {EventFormLayout} from '../../components/events/EventFormLayout.tsx';
import {EventCategoryRemovalWarning} from '../../components/events/EventCategoryRemovalWarning.tsx';
import {eventFormFieldsFactory} from '../../components/events/eventFormFieldsFactory.tsx';
import type {GetEventResource, HalFormsTemplate} from '../../api';
import {labels, getEnumLabel} from '../../localization';

interface EventDetailEditFormProps {
    event: GetEventResource;
    template: HalFormsTemplate;
    fieldNames: ReadonlySet<string>;
    postprocessPayload: (payload: Record<string, unknown>) => Record<string, unknown>;
    onClose: () => void;
}

export const EventDetailEditForm = ({event, template, fieldNames, postprocessPayload, onClose}: EventDetailEditFormProps): ReactElement => {
    // Present for every event paired with ORIS and visible to every signed-in user.
    const orisImported = !!event._links?.sync;
    // The ranking choice takes the short name, the resource carries the whole ranking.
    const formData = {...event, ranking: event.ranking?.shortName};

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
                hasField={(name) => fieldNames.has(name)}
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

    return (
        <HalFormDisplay
            template={template}
            templateName="updateEvent"
            resourceData={formData}
            onClose={onClose}
            postprocessPayload={postprocessPayload}
            successMessage={labels.ui.savedSuccessfully}
            submitButtonLabel={labels.buttons.saveChanges}
            submitIcon={<Check className="w-4 h-4"/>}
            customLayout={renderEditForm}
            fieldsFactory={eventFormFieldsFactory}
        />
    );
};
