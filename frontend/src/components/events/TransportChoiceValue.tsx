import type {ReactElement} from 'react';
import {renderYesNo} from '../../utils/formatters';
import {transportStatusLabel, wantsTransport} from '../../utils/transportMode';

interface TransportChoiceValueProps {
    choice: string | null | undefined;
    status?: string | null;
}

export const TransportChoiceValue = ({choice, status}: TransportChoiceValueProps): ReactElement => {
    const wants = wantsTransport(choice);
    const statusLabel = wants ? transportStatusLabel(status) : undefined;
    return (
        <span>
            {renderYesNo(wants)}
            {statusLabel && <span data-testid="transport-seat-status"> ({statusLabel})</span>}
        </span>
    );
};
