import type {ReactElement, ReactNode} from 'react';
import {useFormikContext} from 'formik';
import {DetailRow} from '../UI';
import {labels} from '../../localization';

interface EventAccommodationCapacityFieldsProps {
    renderInput: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
}

// Hidden inputs stay in the form state, so unticking the offer and ticking it again keeps the values.
export const EventAccommodationCapacityFields = ({renderInput, hasField}: EventAccommodationCapacityFieldsProps): ReactElement | null => {
    const {values} = useFormikContext<{ sharedAccommodationEnabled?: boolean }>();
    if (!values.sharedAccommodationEnabled) {
        return null;
    }

    return (
        <>
            {hasField('accommodationCapacity') && (
                <DetailRow label={labels.fields.accommodationCapacity}>{renderInput('accommodationCapacity')}</DetailRow>
            )}
            {hasField('accommodationSubstitutes') && (
                <DetailRow label={labels.fields.accommodationSubstitutes}>{renderInput('accommodationSubstitutes')}</DetailRow>
            )}
        </>
    );
};
