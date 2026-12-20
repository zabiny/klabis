import type {ReactElement} from 'react';
import type {GetEventTransportMembersItemResource, GetEventTransportResource, Link as HalLink} from '../../api';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalRoute} from '../../contexts/halRouteContext.ts';
import {asLinkArray} from '../../api/hateoas.ts';
import {labels} from '../../localization';
import {MemberName} from '../members/MemberName.tsx';

const statusLabels = labels.events.transportTab.status;

const statusText = (mode: string | undefined, member: GetEventTransportMembersItemResource): string => {
    if (member.carId) return statusLabels.inCar;
    const status = member.transportStatus;
    if (mode === 'CLUB_BUS') {
        if (status === 'PLACE') return statusLabels.clubBusPlace;
        if (status === 'SUBSTITUTE') return statusLabels.clubBusSubstitute;
        return statusLabels.clubBusNone;
    }
    if (mode === 'COMBINED') {
        if (status === 'PLACE') return statusLabels.busPlace;
        if (status === 'SUBSTITUTE') return statusLabels.busSubstitute;
    }
    return statusLabels.notSeated;
};

const TransportOverview = (): ReactElement | null => {
    const {resourceData} = useHalRoute();
    const transport = resourceData as GetEventTransportResource | null;
    if (!transport) return null;

    const {totals, members, transportMode} = transport;
    const missing = totals.missing ?? 0;

    return (
        <div className="flex flex-col gap-4">
            <div className="flex flex-wrap gap-x-6 gap-y-1 text-text-primary">
                <span>{labels.events.transportTab.seats(totals.count, totals.capacity)}</span>
                {totals.capacity !== undefined && (
                    <span>{labels.events.transportTab.free(totals.free ?? 0)}</span>
                )}
                {missing > 0 && <span className="text-error">{labels.events.transportTab.missing(missing)}</span>}
            </div>
            {members.length === 0 ? (
                <p className="text-text-secondary">{labels.events.transportTab.noMembers}</p>
            ) : (
                <ul className="divide-y divide-border">
                    {members.map(member => {
                        const memberLink = asLinkArray(member._links?.member)[0];
                        return (
                            <li key={member.memberId} className="flex items-center justify-between py-2">
                                {memberLink && <HalRouteProvider routeLink={memberLink}><MemberName/></HalRouteProvider>}
                                <span className="text-sm text-text-secondary">{statusText(transportMode, member)}</span>
                            </li>
                        );
                    })}
                </ul>
            )}
        </div>
    );
};

export const EventTransportTab = ({transportLink}: { transportLink: HalLink }): ReactElement => (
    <HalRouteProvider routeLink={transportLink}>
        <TransportOverview/>
    </HalRouteProvider>
);
