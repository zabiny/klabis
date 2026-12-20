import type {ReactElement} from 'react';
import {Pencil, Trash2} from 'lucide-react';
import type {GetEventTransportCarsItemResource, GetEventTransportMembersItemResource, GetEventTransportResource, Link as HalLink} from '../../api';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalRoute} from '../../contexts/halRouteContext.ts';
import {asLinkArray} from '../../api/hateoas.ts';
import {labels} from '../../localization';
import {halResource} from '../../api/halResource';
import {MemberName} from '../members/MemberName.tsx';
import {Button} from '../UI';
import {useTemplateDialog, type TemplateDialog} from '../HalNavigator2/useTemplateDialog.tsx';

const transportLabels = labels.events.transportTab;
const statusLabels = transportLabels.status;

const statusText = (mode: string | undefined, member: GetEventTransportMembersItemResource): string => {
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

const memberKey = (links: {member?: unknown} | undefined): string =>
    asLinkArray(links?.member as Parameters<typeof asLinkArray>[0])[0]?.href ?? '';

const idOf = (href: string): string => href.split('/').filter(Boolean).pop() ?? href;

const LinkedMemberName = ({link}: { link: HalLink | undefined }): ReactElement | null =>
    link ? <HalRouteProvider routeLink={link}><MemberName/></HalRouteProvider> : null;

const CarCard = ({car, dialog}: { car: GetEventTransportCarsItemResource; dialog: TemplateDialog }): ReactElement => {
    const actions = halResource(car);
    const updateAction = actions.template('updateCar');
    const cancelAction = actions.template('cancelCar');
    const seatAction = actions.template('seatPassenger');
    const passengers = car.passengers ?? [];

    return (
        <div data-testid={`transport-car-${car.id}`} className="rounded-md border border-border p-3 flex flex-col gap-2">
            <div className="flex items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-x-4 gap-y-1">
                    <span className="font-medium text-text-primary">
                        <span className="sr-only">{transportLabels.driver}: </span>
                        <LinkedMemberName link={asLinkArray(car._links?.driver)[0]}/>
                    </span>
                    <span className="text-sm text-text-secondary">
                        {transportLabels.carSeats(car.seats, car.freeSeats)}
                    </span>
                </div>
                <div className="flex items-center gap-1">
                    {seatAction && (
                        <Button variant="secondary" size="sm" onClick={() => dialog.open(seatAction)}>
                            {seatAction.label}
                        </Button>
                    )}
                    {updateAction && (
                        <Button variant="ghost" size="sm" aria-label={updateAction.label}
                                onClick={() => dialog.open(updateAction, {initialData: {seats: car.seats, note: car.note}})}>
                            <Pencil className="w-4 h-4"/>
                        </Button>
                    )}
                    {cancelAction && (
                        <Button variant="ghost" size="sm" aria-label={cancelAction.label}
                                onClick={() => dialog.open(cancelAction)}>
                            <Trash2 className="w-4 h-4"/>
                        </Button>
                    )}
                </div>
            </div>
            {car.note && <p className="text-sm text-text-secondary">{car.note}</p>}
            {passengers.length === 0 ? (
                <p className="text-sm text-text-secondary">{transportLabels.noPassengers}</p>
            ) : (
                <ul className="text-sm text-text-primary">
                    {passengers.map(passenger => {
                        const unseatAction = halResource(passenger).template('unseatPassenger');
                        return (
                            <li key={memberKey(passenger._links)} className="flex items-center gap-2">
                                <LinkedMemberName link={asLinkArray(passenger._links?.member)[0]}/>
                                {unseatAction && (
                                    <Button variant="ghost" size="sm" onClick={() => dialog.open(unseatAction)}>
                                        {unseatAction.label}
                                    </Button>
                                )}
                            </li>
                        );
                    })}
                </ul>
            )}
        </div>
    );
};

const BusCard = (
    {members, capacity, free}: { members: GetEventTransportMembersItemResource[]; capacity: number | undefined; free: number | undefined },
): ReactElement => (
    <div data-testid="transport-bus" className="rounded-md border border-border p-3 flex flex-col gap-2">
        <div className="flex flex-wrap items-center gap-x-4 gap-y-1">
            <span className="font-medium text-text-primary">{transportLabels.bus}</span>
            {capacity !== undefined && free !== undefined && (
                <span className="text-sm text-text-secondary">{transportLabels.carSeats(capacity, free)}</span>
            )}
        </div>
        {members.length === 0 ? (
            <p className="text-sm text-text-secondary">{transportLabels.noBusMembers}</p>
        ) : (
            <ul className="text-sm text-text-primary">
                {members.map(member => (
                    <li key={memberKey(member._links)}>
                        <LinkedMemberName link={asLinkArray(member._links?.member)[0]}/>
                    </li>
                ))}
            </ul>
        )}
    </div>
);

const TransportOverview = (): ReactElement | null => {
    const {resourceData} = useHalRoute();
    const transport = resourceData as GetEventTransportResource | null;
    const carDialog = useTemplateDialog({size: 'md'});
    if (!transport) return null;

    const {totals, members, transportMode} = transport;
    const missing = totals.missing ?? 0;
    const cars = transport.cars ?? [];
    const offerAction = halResource(transport).template('offerCar');
    const hasBus = transportMode !== 'CARPOOL';
    const isInCar = (member: GetEventTransportMembersItemResource) => Boolean(member.carId);
    const busMembers = hasBus
        ? members.filter(member => !isInCar(member) && (totals.capacity === undefined || member.transportStatus === 'PLACE'))
        : [];
    const unplaced = members.filter(member => !isInCar(member) && !busMembers.includes(member));
    const carSeats = cars.reduce((sum, car) => sum + car.seats, 0);
    const busCapacity = totals.capacity === undefined ? undefined : totals.capacity - (transportMode === 'COMBINED' ? carSeats : 0);
    const busFree = busCapacity === undefined ? undefined : Math.max(0, busCapacity - busMembers.length);
    const showCars = cars.length > 0 || offerAction !== undefined || transportMode === 'CARPOOL' || transportMode === 'COMBINED';

    return (
        <div className="flex flex-col gap-4">
            <div className="flex flex-wrap gap-x-6 gap-y-1 text-text-primary">
                <span>{labels.events.transportTab.seats(totals.count, totals.capacity)}</span>
                {totals.capacity !== undefined && (
                    <span>{labels.events.transportTab.free(totals.free ?? 0)}</span>
                )}
                {missing > 0 && <span className="text-error">{labels.events.transportTab.missing(missing)}</span>}
            </div>
            {hasBus && (
                <BusCard members={busMembers} capacity={busCapacity} free={busFree}/>
            )}
            {showCars && (
                <section className="flex flex-col gap-2">
                    <div className="flex items-center justify-between">
                        <h3 className="text-lg font-semibold text-text-primary">{transportLabels.cars}</h3>
                        {offerAction && (
                            <Button variant="secondary" size="sm" onClick={() => carDialog.open(offerAction)}>
                                {offerAction.label}
                            </Button>
                        )}
                    </div>
                    {cars.length === 0
                        ? <p className="text-text-secondary">{transportLabels.noCars}</p>
                        : cars.map(car => <CarCard key={car.id} car={car} dialog={carDialog}/>)}
                </section>
            )}
            {unplaced.length > 0 && (
                <section data-testid="transport-unplaced" className="flex flex-col gap-2">
                    <h3 className="text-lg font-semibold text-text-primary">{transportLabels.unplaced}</h3>
                    <ul className="divide-y divide-border">
                        {unplaced.map(member => {
                            const memberLink = asLinkArray(member._links?.member)[0];
                            const memberHref = memberKey(member._links);
                            return (
                                <li key={memberHref} data-testid={`transport-member-${idOf(memberHref)}`} className="flex items-center justify-between py-2">
                                    <LinkedMemberName link={memberLink}/>
                                    <span className="text-sm text-text-secondary">{statusText(transportMode, member)}</span>
                                </li>
                            );
                        })}
                    </ul>
                </section>
            )}
            {members.length === 0 && !hasBus && !showCars && (
                <p className="text-text-secondary">{transportLabels.noMembers}</p>
            )}
            {carDialog.dialog}
        </div>
    );
};

export const EventTransportTab = ({transportLink}: { transportLink: HalLink }): ReactElement => (
    <HalRouteProvider routeLink={transportLink}>
        <TransportOverview/>
    </HalRouteProvider>
);
