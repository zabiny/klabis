import type {ReactElement, ReactNode} from 'react';
import {useFormikContext} from 'formik';

interface EventSiPolicyFieldsProps {
    renderRow: (name: string) => ReactNode;
}

// Rental makes no sense when the event does not use SI cards at all.
export const EventSiPolicyFields = ({renderRow}: EventSiPolicyFieldsProps): ReactElement => {
    const {values} = useFormikContext<{ siUsage?: string }>();

    return (
        <>
            {renderRow('siUsage')}
            {values.siUsage !== 'NOT_USED' && renderRow('siRentalAllowed')}
        </>
    );
};
