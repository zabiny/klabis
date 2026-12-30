import type {ReactElement} from 'react';
import {renderYesNo} from '../../utils/formatters';
import {offersCar, transportStatusText, wantsTransport, type TransportMode} from '../../utils/transportMode';
import {labels} from '../../localization';
import {MemberDisplay} from '../members/MemberDisplay';
import type {Link as HalLink} from '../../api';

interface TransportChoiceValueProps {
    choice: string | null | undefined;
    status?: string | null;
    mode?: TransportMode | null;
    driverLink?: HalLink;
}

interface TransportStatusDetailProps {
    status?: string | null;
    mode?: TransportMode | null;
    driverLink?: HalLink;
}

export const TransportStatusDetail = ({status, mode, driverLink}: TransportStatusDetailProps): ReactElement | null => {
    if (driverLink) {
        return (
            <span data-testid="transport-seat-status">
                {labels.events.transportTab.status.inCarOf}{' '}
                <MemberDisplay link={driverLink}/>
            </span>
        );
    }
    const statusLabel = transportStatusText(mode, status);
    return statusLabel ? <span data-testid="transport-seat-status">{statusLabel}</span> : null;
};

export const TransportChoiceValue = ({choice, status, mode, driverLink}: TransportChoiceValueProps): ReactElement => {
    if (offersCar(choice)) return <span>{labels.events.offersCar}</span>;

    const wants = wantsTransport(choice);
    const hasDetail = wants && (driverLink !== undefined || transportStatusText(mode, status) !== undefined);
    return (
        <span>
            {renderYesNo(wants)}
            {hasDetail && <> (<TransportStatusDetail status={status} mode={mode} driverLink={driverLink}/>)</>}
        </span>
    );
};
