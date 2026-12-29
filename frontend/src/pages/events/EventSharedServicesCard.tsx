import type {ReactElement} from 'react';
import {SectionCard} from '../../components/UI';
import type {GetEventResource} from '../../api';
import {labels} from '../../localization';

interface EventSharedServicesCardProps {
    summary: NonNullable<GetEventResource['sharedServicesSummary']>;
}

export const EventSharedServicesCard = ({summary}: EventSharedServicesCardProps): ReactElement => (
    <SectionCard title={labels.sections.sharedServices} caption>
        <ul className="space-y-1">
            {summary.sharedTransport && (
                <li className="text-text">
                    {labels.ui.sharedTransportStatus(summary.sharedTransport)}
                </li>
            )}
            {summary.sharedAccommodation && (
                <li className="text-text">
                    {labels.ui.sharedAccommodationStatus(summary.sharedAccommodation)}
                </li>
            )}
        </ul>
    </SectionCard>
);
