import {HalFormsCheckboxGroup} from '../HalNavigator2/halforms/fields';
import type {HalFormFieldFactory} from '../HalNavigator2/halforms';
import {klabisFieldsFactory} from '../KlabisFieldsFactory.tsx';

export const eventTagsFieldsFactory: HalFormFieldFactory = (fieldType, conf) =>
    conf.prop.name === 'tagIds'
        ? <HalFormsCheckboxGroup {...conf}/>
        : klabisFieldsFactory(fieldType, conf);
