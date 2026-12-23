import type {ReactElement} from 'react';
import {Card} from '../../components/UI';
import type {GetEventResource} from '../../api';
import {labels} from '../../localization';

interface EventSharedServicesCardProps {
    summary: NonNullable<GetEventResource['sharedServicesSummary']>;
}

export const EventSharedServicesCard = ({summary}: EventSharedServicesCardProps): ReactElement => (
    <Card className="p-6">
        <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.sharedServices}</h3>
        <ul className="space-y-1">
            {summary.sharedTransport && (
                <li className="text-text-primary">
                    {labels.ui.sharedTransportStatus(summary.sharedTransport)}
                </li>
            )}
            {summary.sharedAccommodation && (
                <li className="text-text-primary">
                    {labels.ui.sharedAccommodationStatus(summary.sharedAccommodation)}
                </li>
            )}
        </ul>
    </Card>
);
