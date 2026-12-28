import type {ReactElement} from 'react';
import type {GetEventAccommodationMembersItemResource, GetEventAccommodationResource, Link as HalLink} from '../../api';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalRoute} from '../../contexts/halRouteContext.ts';
import {asLinkArray} from '../../api/hateoas.ts';
import {labels} from '../../localization';
import {MemberDisplay} from '../members/MemberDisplay.tsx';
import {SectionCard} from '../UI';

const accommodationLabels = labels.events.accommodationTab;

const memberHref = (member: GetEventAccommodationMembersItemResource): string | undefined =>
    asLinkArray(member._links?.member)[0]?.href;

const MemberItem = ({member, status}: { member: GetEventAccommodationMembersItemResource; status?: string }): ReactElement => {
    return (
        <li className="flex items-center justify-between py-2">
            <MemberDisplay link={asLinkArray(member._links?.member)[0]}/>
            {status && <span className="text-sm text-text-muted">{status}</span>}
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
            <div className="flex flex-wrap gap-x-6 gap-y-1 text-text">
                <span>{accommodationLabels.beds(totals.count, totals.capacity)}</span>
                {totals.capacity !== undefined && <span>{accommodationLabels.free(totals.free ?? 0)}</span>}
                {missing > 0 && <span className="text-danger">{accommodationLabels.missing(missing)}</span>}
            </div>
            {members.length === 0 && <p className="text-text-muted">{accommodationLabels.noMembers}</p>}
            {placed.length > 0 && (
                <SectionCard data-testid="accommodation-placed" title={accommodationLabels.placed}>
                    <ul className="divide-y divide-border">
                        {placed.map((member, index) => <MemberItem key={memberHref(member) ?? index} member={member}/>)}
                    </ul>
                </SectionCard>
            )}
            {unplaced.length > 0 && (
                <SectionCard data-testid="accommodation-unplaced" title={accommodationLabels.unplaced}>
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
                </SectionCard>
            )}
        </div>
    );
};

export const EventAccommodationTab = ({accommodationLink}: { accommodationLink: HalLink }): ReactElement => (
    <HalRouteProvider routeLink={accommodationLink}>
        <AccommodationOverview/>
    </HalRouteProvider>
);
