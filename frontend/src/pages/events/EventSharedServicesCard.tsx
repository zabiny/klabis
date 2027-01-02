import type {ReactElement} from 'react';
import {SectionCard} from '../../components/UI';
import type {GetEventAccommodationResource, GetEventResource, GetEventTransportResource, HalResourceLinks} from '../../api';
import {stripHrefTemplate, toHref} from '../../api/hateoas.ts';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {labels} from '../../localization';

type Overview = Pick<GetEventTransportResource | GetEventAccommodationResource, 'totals'>;

interface EventSharedServicesCardProps {
    event: GetEventResource;
}

// The url and the options of HalRouteProvider, so the block and the tab of the offer share one cached overview.
const useOverviewTotals = (link: HalResourceLinks | undefined): Overview['totals'] | undefined => {
    const url = link && stripHrefTemplate(toHref(link));
    const {data} = useAuthorizedQuery<Overview>(url, {
        staleTime: 5 * 60 * 1000,
        gcTime: 5 * 60 * 1000,
        retry: 0,
    });
    return data?.totals;
};

export const EventSharedServicesCard = ({event}: EventSharedServicesCardProps): ReactElement | null => {
    // The numbers are not secret (the tabs show them), the block is just an overview for those managing the event.
    const shown = event.status === 'ACTIVE' && !!event._links?.registeredList;
    const transport = useOverviewTotals(shown ? event._links?.transport : undefined);
    const accommodation = useOverviewTotals(shown ? event._links?.accommodation : undefined);

    if (!transport && !accommodation) return null;

    return (
        <SectionCard title={labels.sections.sharedServices} caption>
            <ul className="space-y-1">
                {transport && <li className="text-text">{labels.ui.sharedTransportStatus(transport)}</li>}
                {accommodation && <li className="text-text">{labels.ui.sharedAccommodationStatus(accommodation)}</li>}
            </ul>
        </SectionCard>
    );
};
