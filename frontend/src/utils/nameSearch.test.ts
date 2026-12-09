import {matchesNameSearch} from './nameSearch';

describe('matchesNameSearch', () => {
    it.each([
        ['jan', 'Jan', 'Novák', true, 'is case-insensitive'],
        ['JAN', 'jan', 'novák', true, 'is case-insensitive for an upper-case query'],
        ['dvorakova', 'Jana', 'Dvořáková', true, 'ignores diacritics in the name'],
        ['DVOŘÁK', 'Jana', 'Dvorakova', true, 'ignores diacritics in the query'],
        ['', 'Petr', 'Svoboda', true, 'matches everything for an empty query'],
        ['  ', 'Petr', 'Svoboda', true, 'matches everything for a blank query'],
        ['svob', 'Petr', 'Svoboda', true, 'matches in the last name'],
        ['vobo', 'Petr', 'Svoboda', true, 'matches in the middle of a name'],
        ['jan nov', 'Jan', 'Novák', true, 'matches when every query word matches'],
        ['jan nov', 'Jan', 'Svoboda', false, 'does not match when one query word is missing'],
        ['jan', 'Petr', 'Svoboda', false, 'does not match an unrelated name'],
    ])('query "%s" vs "%s %s" -> %s (%s)', (query, firstName, lastName, expected) => {
        expect(matchesNameSearch(query, firstName, lastName)).toBe(expected);
    });
});
