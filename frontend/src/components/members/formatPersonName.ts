export interface PersonName {
    firstName?: string | null;
    lastName?: string | null;
    registrationNumber?: string | null;
}

export type PersonNameVariant = 'firstName' | 'lastName' | 'fullName' | 'fullNameWithRegNumber' | 'regNumber';

const MISSING = '—';

/** For callers which show something else than "—" (or nothing) when there is no name. */
export const hasPersonName = (person?: PersonName): boolean => Boolean(person?.firstName || person?.lastName);

export const formatPersonName = (person?: PersonName, variant: PersonNameVariant = 'fullName'): string => {
    const fullName = [person?.firstName, person?.lastName].filter(Boolean).join(' ');
    const regNumber = person?.registrationNumber;

    switch (variant) {
        case 'firstName':
            return person?.firstName || MISSING;
        case 'lastName':
            return person?.lastName || MISSING;
        case 'fullName':
            return fullName || MISSING;
        case 'fullNameWithRegNumber':
            return regNumber ? `${fullName || MISSING} (${regNumber})` : fullName || MISSING;
        case 'regNumber':
            return regNumber || MISSING;
    }
};
