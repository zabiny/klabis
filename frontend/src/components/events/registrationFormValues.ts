import type {GetRegistrationResource} from '../../api';

/** The registration as the form and the read-only view read it: the category by its id, the rental as a boolean. */
export const toRegistrationFormValues = (registration: GetRegistrationResource | undefined): Record<string, unknown> => {
    if (!registration) return {};
    const base: Record<string, unknown> = {...registration};
    const categoryId = (registration as {category?: {id?: string}}).category?.id;
    const withDefaults = {...base, wantsToRentSi: base.wantsToRentSi === true};
    return categoryId !== undefined ? {...withDefaults, categoryId} : withDefaults;
};
