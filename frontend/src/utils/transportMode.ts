export type TransportMode = 'NONE' | 'CLUB_BUS';
export type TransportChoice = 'NONE' | 'WANTS_TRANSPORT';

export const WANTS_TRANSPORT: TransportChoice = 'WANTS_TRANSPORT';

export const transportModeHasBus = (mode: string | null | undefined): boolean => mode === 'CLUB_BUS';

export const wantsTransport = (choice: string | null | undefined): boolean => choice === WANTS_TRANSPORT;
