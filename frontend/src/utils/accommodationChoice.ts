import {labels} from '../localization';

export type AccommodationChoice = 'NONE' | 'WANTS_ACCOMMODATION';

export const WANTS_ACCOMMODATION: AccommodationChoice = 'WANTS_ACCOMMODATION';

export const wantsAccommodation = (choice: string | null | undefined): boolean => choice === WANTS_ACCOMMODATION;

type AccommodationChoiceKey = keyof typeof labels.enums.accommodationChoice;

export const accommodationChoiceLabel = (choice: string | null | undefined): string | undefined =>
    choice ? labels.enums.accommodationChoice[choice as AccommodationChoiceKey] : undefined;
