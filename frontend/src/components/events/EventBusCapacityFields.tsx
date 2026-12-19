import type {ReactElement, ReactNode} from 'react';
import {useFormikContext} from 'formik';
import {DetailRow} from '../UI';
import {labels} from '../../localization';
import {transportModeHasBus} from '../../utils/transportMode.ts';

interface EventBusCapacityFieldsProps {
    renderInput: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
}

// Hidden inputs stay in the form state, so switching the mode away from the bus and back keeps the values.
export const EventBusCapacityFields = ({renderInput, hasField}: EventBusCapacityFieldsProps): ReactElement | null => {
    const {values} = useFormikContext<{ transportMode?: string }>();
    if (!transportModeHasBus(values.transportMode)) {
        return null;
    }

    return (
        <>
            {hasField('busCapacity') && (
                <DetailRow label={labels.fields.busCapacity}>{renderInput('busCapacity')}</DetailRow>
            )}
            {hasField('busSubstitutes') && (
                <DetailRow label={labels.fields.busSubstitutes}>{renderInput('busSubstitutes')}</DetailRow>
            )}
        </>
    );
};
