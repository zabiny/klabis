import type {ReactElement} from 'react';
import {renderYesNo} from '../../utils/formatters';
import {offersCar, transportModeAllowsCars, transportStatusLabel, wantsTransport} from '../../utils/transportMode';
import {labels} from '../../localization';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {MemberName} from '../members/MemberName';
import type {Link as HalLink} from '../../api';

interface TransportChoiceValueProps {
    choice: string | null | undefined;
    status?: string | null;
    mode?: string | null;
    driverLink?: HalLink;
}

const carModeStatusLabel = (status: string | null | undefined, mode: string | null | undefined): string | undefined => {
    const statusLabels = labels.events.transportTab.status;
    if (mode === 'COMBINED' && status === 'PLACE') return statusLabels.busPlace;
    if (mode === 'COMBINED' && status === 'SUBSTITUTE') return statusLabels.busSubstitute;
    return status ? statusLabels.notSeated : undefined;
};

const seatStatusLabel = (status: string | null | undefined, mode: string | null | undefined): string | undefined =>
    transportModeAllowsCars(mode) ? carModeStatusLabel(status, mode) : transportStatusLabel(status);

interface TransportStatusDetailProps {
    status?: string | null;
    mode?: string | null;
    driverLink?: HalLink;
}

export const TransportStatusDetail = ({status, mode, driverLink}: TransportStatusDetailProps): ReactElement | null => {
    if (driverLink) {
        return (
            <span data-testid="transport-seat-status">
                {labels.events.transportTab.status.inCarOf}{' '}
                <HalRouteProvider routeLink={driverLink}><MemberName/></HalRouteProvider>
            </span>
        );
    }
    const statusLabel = seatStatusLabel(status, mode);
    return statusLabel ? <span data-testid="transport-seat-status">{statusLabel}</span> : null;
};

export const TransportChoiceValue = ({choice, status, mode, driverLink}: TransportChoiceValueProps): ReactElement => {
    if (offersCar(choice)) return <span>{labels.events.offersCar}</span>;

    const wants = wantsTransport(choice);
    const hasDetail = wants && (driverLink !== undefined || seatStatusLabel(status, mode) !== undefined);
    return (
        <span>
            {renderYesNo(wants)}
            {hasDetail && <> (<TransportStatusDetail status={status} mode={mode} driverLink={driverLink}/>)</>}
        </span>
    );
};
