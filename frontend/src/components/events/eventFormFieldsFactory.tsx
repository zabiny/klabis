import {type ReactElement} from 'react';
import {expandHalFormsFieldFactory, type CustomFieldFactory, type HalFormFieldFactory, type HalFormsInputProps} from '../HalNavigator2/halforms';
import {HalFormsCollectionField, HalFormsTextArea} from '../HalNavigator2/halforms/fields';
import {klabisCustomFieldFactory} from '../KlabisFieldsFactory.tsx';
import {EventTypeSelectField} from './EventTypeSelectField.tsx';
import {EventDeadlinesField} from './EventDeadlinesField.tsx';
import {EventCategoriesField} from './EventCategoriesField.tsx';
import {EventEntryFeeField} from './EventEntryFeeField.tsx';
import {EventPillGroupField} from './EventPillGroupField.tsx';
import {EventRankingField} from './EventRankingField.tsx';
import {EventCheckboxField} from './EventCheckboxField.tsx';
import {FieldWrapper} from '../UI/forms';
import {fieldLabel} from '../HalNavigator2/halforms/fields/fieldLabel.ts';
import {labels} from '../../localization';

const MEMBER_INFO_MAX_LENGTH = 2000;

const eventCustomFieldFactory: CustomFieldFactory = (fieldType: string, conf: HalFormsInputProps): ReactElement | null => {
    if (conf.prop.name === 'eventTypeId') {
        return <EventTypeSelectField {...conf}/>;
    }

    return klabisCustomFieldFactory(fieldType, conf);
};

const eventFieldsFactory = expandHalFormsFieldFactory(eventCustomFieldFactory);

// Keyed by field name, ahead of the generic factory, which would render "multi" properties as a collection.
const EVENT_FIELDS: Record<string, (conf: HalFormsInputProps) => ReactElement> = {
    deadlines: (conf) => <EventDeadlinesField {...conf}/>,
    categories: (conf) => <EventCategoriesField {...conf}/>,
    baseEntryFee: (conf) => <EventEntryFeeField {...conf}/>,
    transportMode: (conf) => <EventPillGroupField {...conf}/>,
    siUsage: (conf) => <EventPillGroupField {...conf}/>,
    ranking: (conf) => <EventRankingField {...conf}/>,
    // The generic collection labels every member row with its form path ("coordinators.0"), and its own heading
    // does not look like the other labels of this form.
    coordinators: (conf) => (
        <FieldWrapper label={fieldLabel(conf.prop)} error={conf.errorText}>
            <HalFormsCollectionField {...conf} renderMode="input" fieldFactory={(type, row) => eventFieldsFactory(
                type, {...row, renderMode: 'input', prop: {...row.prop, prompt: conf.prop.prompt}},
            )}/>
        </FieldWrapper>
    ),
    sharedAccommodationEnabled: (conf) => <EventCheckboxField {...conf}/>,
    siRentalAllowed: (conf) => <EventCheckboxField {...conf}/>,
    memberInfo: (conf) => <HalFormsTextArea {...conf} prop={{...conf.prop, maxLength: conf.prop.maxLength ?? MEMBER_INFO_MAX_LENGTH}}/>,
};

/**
 * Field factory for event create/edit forms.
 * Extends klabisFieldsFactory (which handles range, MemberId, etc.) with the event form's own
 * widgets and field labels.
 */
export const eventFormFieldsFactory: HalFormFieldFactory = (
    fieldType: string,
    conf: HalFormsInputProps
): ReactElement | null => {
    const formLabels: Record<string, string | undefined> = labels.eventForm.fields;
    const prompt = formLabels[conf.prop.name];
    const eventConf = prompt ? {...conf, prop: {...conf.prop, prompt}} : conf;

    const eventField = EVENT_FIELDS[eventConf.prop.name];
    return eventField ? eventField(eventConf) : eventFieldsFactory(fieldType, eventConf);
};
