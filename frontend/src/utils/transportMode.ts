import {labels} from '../localization';
import type {components} from '../api/klabisApi';

export type TransportMode = 'NONE' | 'CLUB_BUS' | 'CARPOOL' | 'COMBINED';
export type TransportChoice = 'NONE' | 'WANTS_TRANSPORT' | 'OFFERS_CAR';

export const WANTS_TRANSPORT: TransportChoice = 'WANTS_TRANSPORT';

export const transportModeHasBus = (mode: string | null | undefined): boolean => mode === 'CLUB_BUS' || mode === 'COMBINED';

export const OFFERS_CAR: TransportChoice = 'OFFERS_CAR';

export const transportModeAllowsCars = (mode: string | null | undefined): boolean => mode === 'CARPOOL' || mode === 'COMBINED';

export const transportModeOffersTransport = (mode: string | null | undefined): boolean => !!mode && mode !== 'NONE';

export const offersCar = (choice: string | null | undefined): boolean => choice === OFFERS_CAR;

export const wantsTransport = (choice: string | null | undefined): boolean => choice === WANTS_TRANSPORT;

type TransportAllocationStatus = keyof typeof labels.enums.transportAllocationStatus;

export const transportStatusText = (mode: TransportMode | null | undefined, status: string | null | undefined): string | undefined => {
    if (!status) return undefined;
    if (!transportModeAllowsCars(mode)) return labels.enums.transportAllocationStatus[status as TransportAllocationStatus];

    const texts = labels.events.transportTab.status;
    if (mode === 'COMBINED' && status === 'PLACE') return texts.busPlace;
    if (mode === 'COMBINED' && status === 'SUBSTITUTE') return texts.busSubstitute;
    return texts.notSeated;
};

type TransportHint = components['schemas']['ServiceHintDto'];

export const transportHintText = (hint: TransportHint | undefined, mode: TransportMode | null | undefined): {bus?: string; cars?: string} => {
    const texts = labels.events.registrationModal.transportHint;
    const busText = (): string | undefined => {
        if (hint?.status === undefined) return undefined;
        if (hint.status === 'PLACE') return hint.freePlaces === undefined ? undefined : texts.PLACE(hint.freePlaces);
        if (hint.status === 'SUBSTITUTE' && mode === 'COMBINED') return texts.SUBSTITUTE_COMBINED;
        return texts[hint.status];
    };
    return {
        bus: busText(),
        cars: hint?.carFreeSeats === undefined ? undefined : texts.carFreeSeats(hint.carFreeSeats),
    };
};

export interface TransportLayout<M> {
    bus?: M[];
    unplaced: M[];
    carsShown: boolean;
}

export const transportLayout = <M extends {carId?: string; transportStatus: string}>(
    mode: TransportMode | null | undefined,
    members: readonly M[],
    {limited, hasCarsOrOffer}: {limited: boolean; hasCarsOrOffer: boolean},
): TransportLayout<M> => {
    const hasBus = transportModeHasBus(mode);
    const bus: M[] = [];
    const unplaced: M[] = [];
    members.forEach(member => {
        if (member.carId) return;
        const onBus = hasBus && (!limited || member.transportStatus === 'PLACE');
        (onBus ? bus : unplaced).push(member);
    });
    return {
        bus: hasBus ? bus : undefined,
        unplaced,
        carsShown: hasCarsOrOffer || transportModeAllowsCars(mode),
    };
};
