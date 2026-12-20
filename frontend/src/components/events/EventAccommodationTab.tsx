import type {ReactElement} from 'react';
import type {GetEventAccommodationMembersItemResource, GetEventAccommodationResource, Link as HalLink} from '../../api';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalRoute} from '../../contexts/halRouteContext.ts';
import {asLinkArray} from '../../api/hateoas.ts';
import {labels} from '../../localization';
import {MemberName} from '../members/MemberName.tsx';

const accommodationLabels = labels.events.accommodationTab;

const memberHref = (member: GetEventAccommodationMembersItemResource): string | undefined =>
    asLinkArray(member._links?.member)[0]?.href;

const MemberItem = ({member, status}: { member: GetEventAccommodationMembersItemResource; status?: string }): ReactElement => {
    const link = asLinkArray(member._links?.member)[0];
    return (
        <li className="flex items-center justify-between py-2">
            {link && <HalRouteProvider routeLink={link}><MemberName/></HalRouteProvider>}
            {status && <span className="text-sm text-text-secondary">{status}</span>}
        </li>
    );
};

const AccommodationOverview = (): ReactElement | null => {
    const {resourceData} = useHalRoute();
    const accommodation = resourceData as GetEventAccommodationResource | null;
    if (!accommodation) return null;

    const {totals, members} = accommodation;
    const missing = totals.missing ?? 0;
    const placed = members.filter(member => member.allocationStatus === 'PLACE');
    const unplaced = members.filter(member => member.allocationStatus !== 'PLACE');

    return (
        <div className="flex flex-col gap-4">
            <div className="flex flex-wrap gap-x-6 gap-y-1 text-text-primary">
                <span>{accommodationLabels.beds(totals.count, totals.capacity)}</span>
                {totals.capacity !== undefined && <span>{accommodationLabels.free(totals.free ?? 0)}</span>}
                {missing > 0 && <span className="text-error">{accommodationLabels.missing(missing)}</span>}
            </div>
            {members.length === 0 && <p className="text-text-secondary">{accommodationLabels.noMembers}</p>}
            {placed.length > 0 && (
                <section data-testid="accommodation-placed" className="flex flex-col gap-2">
                    <h3 className="text-lg font-semibold text-text-primary">{accommodationLabels.placed}</h3>
                    <ul className="divide-y divide-border">
                        {placed.map((member, index) => <MemberItem key={memberHref(member) ?? index} member={member}/>)}
                    </ul>
                </section>
            )}
            {unplaced.length > 0 && (
                <section data-testid="accommodation-unplaced" className="flex flex-col gap-2">
                    <h3 className="text-lg font-semibold text-text-primary">{accommodationLabels.unplaced}</h3>
                    <ul className="divide-y divide-border">
                        {unplaced.map((member, index) => (
                            <MemberItem
                                key={memberHref(member) ?? index}
                                member={member}
                                status={member.allocationStatus === 'SUBSTITUTE'
                                    ? accommodationLabels.status.substitute
                                    : accommodationLabels.status.none}
                            />
                        ))}
                    </ul>
                </section>
            )}
        </div>
    );
};

export const EventAccommodationTab = ({accommodationLink}: { accommodationLink: HalLink }): ReactElement => (
    <HalRouteProvider routeLink={accommodationLink}>
        <AccommodationOverview/>
    </HalRouteProvider>
);
