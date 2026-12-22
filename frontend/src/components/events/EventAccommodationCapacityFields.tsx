import type {ReactElement, ReactNode} from 'react';
import {useFormikContext} from 'formik';

interface EventAccommodationCapacityFieldsProps {
    renderRow: (name: string) => ReactNode;
}

// Hidden inputs stay in the form state, so unticking the offer and ticking it again keeps the values.
export const EventAccommodationCapacityFields = ({renderRow}: EventAccommodationCapacityFieldsProps): ReactElement | null => {
    const {values} = useFormikContext<{ sharedAccommodationEnabled?: boolean }>();
    if (!values.sharedAccommodationEnabled) {
        return null;
    }

    return (
        <>
            {renderRow('accommodationCapacity')}
            {renderRow('accommodationSubstitutes')}
        </>
    );
};
