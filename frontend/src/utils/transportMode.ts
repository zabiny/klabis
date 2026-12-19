import {labels} from '../localization';

export type TransportMode = 'NONE' | 'CLUB_BUS' | 'CARPOOL' | 'COMBINED';
export type TransportChoice = 'NONE' | 'WANTS_TRANSPORT';

export const WANTS_TRANSPORT: TransportChoice = 'WANTS_TRANSPORT';

export const transportModeHasBus = (mode: string | null | undefined): boolean => mode === 'CLUB_BUS' || mode === 'COMBINED';

export const wantsTransport = (choice: string | null | undefined): boolean => choice === WANTS_TRANSPORT;

type TransportAllocationStatus = keyof typeof labels.enums.transportAllocationStatus;

export const transportStatusLabel = (status: string | null | undefined): string | undefined =>
    status ? labels.enums.transportAllocationStatus[status as TransportAllocationStatus] : undefined;
