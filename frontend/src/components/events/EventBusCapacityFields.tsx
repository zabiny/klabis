import type {ReactElement, ReactNode} from 'react';
import {useFormikContext} from 'formik';
import {transportModeHasBus} from '../../utils/transportMode.ts';

interface EventBusCapacityFieldsProps {
    renderRow: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
}

// Hidden inputs stay in the form state, so switching the mode away from the bus and back keeps the values.
export const EventBusCapacityFields = ({renderRow, hasField}: EventBusCapacityFieldsProps): ReactElement | null => {
    const {values} = useFormikContext<{ transportMode?: string }>();
    if (!transportModeHasBus(values.transportMode)) {
        return null;
    }

    return (
        <>
            {hasField('busCapacity') && renderRow('busCapacity')}
            {hasField('busSubstitutes') && renderRow('busSubstitutes')}
        </>
    );
};
