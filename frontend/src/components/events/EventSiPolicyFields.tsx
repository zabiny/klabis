import type {ReactElement, ReactNode} from 'react';
import {useFormikContext} from 'formik';

interface EventSiPolicyFieldsProps {
    renderRow: (name: string) => ReactNode;
    hasField: (name: string) => boolean;
}

// Rental makes no sense when the event does not use SI cards at all.
export const EventSiPolicyFields = ({renderRow, hasField}: EventSiPolicyFieldsProps): ReactElement => {
    const {values} = useFormikContext<{ siUsage?: string }>();
    const showRental = hasField('siRentalAllowed') && values.siUsage !== 'NOT_USED';

    return (
        <>
            {hasField('siUsage') && renderRow('siUsage')}
            {showRental && renderRow('siRentalAllowed')}
        </>
    );
};
