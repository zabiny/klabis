const normalize = (text: string): string =>
    text.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();

export const matchesNameSearch = (query: string, ...names: (string | undefined)[]): boolean => {
    const words = normalize(query).split(/\s+/).filter(Boolean);
    if (words.length === 0) return true;
    const haystack = normalize(names.filter(Boolean).join(' '));
    return words.every(word => haystack.includes(word));
};
