import {matchesNameSearch} from './nameSearch';

describe('matchesNameSearch', () => {
    it('matches a first name prefix case-insensitively', () => {
        expect(matchesNameSearch('jan', 'Jan', 'Novák')).toBe(true);
        expect(matchesNameSearch('jan', 'Jana', 'Dvořáková')).toBe(true);
        expect(matchesNameSearch('jan', 'Petr', 'Svoboda')).toBe(false);
    });

    it('ignores diacritics in both query and names', () => {
        expect(matchesNameSearch('dvorakova', 'Jana', 'Dvořáková')).toBe(true);
        expect(matchesNameSearch('DVOŘÁK', 'Jana', 'Dvorakova')).toBe(true);
    });

    it('matches everything for an empty or blank query', () => {
        expect(matchesNameSearch('', 'Petr', 'Svoboda')).toBe(true);
        expect(matchesNameSearch('  ', 'Petr', 'Svoboda')).toBe(true);
    });
});
