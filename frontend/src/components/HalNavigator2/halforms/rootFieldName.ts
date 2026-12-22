/** Template property a server error path such as `rules[0].fixedAmount` or `address.city` belongs to. */
export const rootFieldName = (path: string): string => path.split(/[.[]/)[0];
