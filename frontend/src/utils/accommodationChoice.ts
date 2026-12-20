import {labels} from '../localization';

export type AccommodationChoice = 'NONE' | 'WANTS_ACCOMMODATION';

export const WANTS_ACCOMMODATION: AccommodationChoice = 'WANTS_ACCOMMODATION';

export const wantsAccommodation = (choice: string | null | undefined): boolean => choice === WANTS_ACCOMMODATION;

type AccommodationAllocationStatus = keyof typeof labels.enums.accommodationAllocationStatus;

export const accommodationStatusLabel = (status: string | null | undefined): string | undefined =>
    status ? labels.enums.accommodationAllocationStatus[status as AccommodationAllocationStatus] : undefined;
