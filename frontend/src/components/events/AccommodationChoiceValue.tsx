import type {ReactElement} from 'react';
import {renderYesNo} from '../../utils/formatters';
import {accommodationStatusLabel, wantsAccommodation} from '../../utils/accommodationChoice';

interface AccommodationChoiceValueProps {
    choice: string | null | undefined;
    status?: string | null;
    showChoice?: boolean;
}

export const AccommodationChoiceValue = ({choice, status, showChoice = true}: AccommodationChoiceValueProps): ReactElement => {
    const wants = wantsAccommodation(choice);
    const statusLabel = wants ? accommodationStatusLabel(status) : undefined;
    return (
        <span>
            {showChoice && renderYesNo(wants)}
            {statusLabel && <>{showChoice ? ' (' : ''}<span data-testid="accommodation-status">{statusLabel}</span>{showChoice ? ')' : ''}</>}
        </span>
    );
};
