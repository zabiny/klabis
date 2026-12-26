const parseParts = (value: string | null): number[] | undefined => {
    const parts = value?.split('-');
    return parts?.length === 3 ? parts.map(part => parseInt(part, 10)) : undefined;
};

const isMonth = (month: number): boolean => month >= 1 && month <= 12;

/** First day of the month the date falls into; the day itself is not checked. */
export const parseMonthStart = (value: string | null): Date | undefined => {
    const [year, month] = parseParts(value) ?? [];
    return !isNaN(year) && isMonth(month) ? new Date(year, month - 1, 1) : undefined;
};

export const parseDate = (value: string | null): Date | undefined => {
    const [year, month, day] = parseParts(value) ?? [];
    if (isNaN(year) || !isMonth(month) || !(day >= 1 && day <= 31)) return undefined;
    const parsed = new Date(year, month - 1, day);
    // A day beyond the end of the month would silently roll over to the next one
    return parsed.getMonth() === month - 1 ? parsed : undefined;
};
