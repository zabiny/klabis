import {formatDate, getFutureDeadlines, getRelevantDeadlineIndex} from './dateUtils';

describe('formatDate', () => {
    it.each([
        ['2025-06-15', '15. 6. 2025'],
        ['2025-06-15T14:30:00', '15. 6. 2025'],
        ['2025-06-15T00:00:00Z', '15. 6. 2025'],
        ['2025-06-15T14:30:45.123Z', '15. 6. 2025'],
        ['2025-06-15T14:30:45.123456Z', '15. 6. 2025'],
        [' 2025-06-15 ', '15. 6. 2025'],
        ['2024-02-29', '29. 2. 2024'],
        ['2024-12-31', '31. 12. 2024'],
        ['2025-01-01', '1. 1. 2025'],
        ['2025-01-05', '5. 1. 2025'],
        ['2025-01-15', '15. 1. 2025'],
        ['2025-01-15T12:00:00Z', '15. 1. 2025'],
        ['2025-04-30', '30. 4. 2025'],
        ['2025-05-31', '31. 5. 2025'],
        ['2025-12-25', '25. 12. 2025'],
        ['1900-01-01', '1. 1. 1900'],
        ['2000-01-01', '1. 1. 2000'],
        ['2099-12-31', '31. 12. 2099'],
        // Date rolls an overflowing day into the next month and fills in a missing day
        ['2025-02-30', '2. 3. 2025'],
        ['2025-06', '1. 6. 2025'],
        // 22:00 UTC and later is already the next day in Prague in summer
        ['2025-06-15T22:00:00Z', '16. 6. 2025'],
        ['2025-06-15T23:00:00Z', '16. 6. 2025'],
        ['2025-06-15T23:59:59Z', '16. 6. 2025'],
        // a bare number is read as a year
        ['12345', '1. 1. 12345'],
    ])('formats %j as %s', (input, expected) => {
        expect(formatDate(input).replace(/\s/g, ' ')).toBe(expected);
    });

    it.each([
        null,
        undefined,
        '',
        '   ',
        '\t\t',
        '\n\n',
        'not-a-date',
        'Lorem ipsum dolor sit',
        '2025-13-01',
        '2025-00-15',
        '2025-06-00',
        '15/06/2025',
        '2025-06-15T25:00:00',
    ])('returns "-" for %j', (input) => {
        expect(formatDate(input)).toBe('-');
    });
});

describe('getRelevantDeadlineIndex', () => {
    it('returns 0 for a single deadline in the future', () => {
        expect(getRelevantDeadlineIndex(['2099-12-31'], '2025-05-09')).toBe(0);
    });

    it('returns 0 for a single deadline that is today', () => {
        expect(getRelevantDeadlineIndex(['2025-05-09'], '2025-05-09')).toBe(0);
    });

    it('returns 0 for a single deadline that is in the past', () => {
        expect(getRelevantDeadlineIndex(['2020-01-01'], '2025-05-09')).toBe(0);
    });

    it('returns the index of the first future deadline when multiple deadlines exist', () => {
        expect(getRelevantDeadlineIndex(['2020-01-01', '2099-12-31', '2099-12-31'], '2025-05-09')).toBe(1);
    });

    it('returns 0 as first future deadline when all deadlines are in future', () => {
        expect(getRelevantDeadlineIndex(['2099-01-01', '2099-06-01', '2099-12-31'], '2025-05-09')).toBe(0);
    });

    it('returns last index when all deadlines have passed', () => {
        expect(getRelevantDeadlineIndex(['2020-01-01', '2021-06-01', '2022-12-31'], '2025-05-09')).toBe(2);
    });

    it('returns index of first future deadline when first two have passed', () => {
        expect(getRelevantDeadlineIndex(['2020-01-01', '2021-06-01', '2099-12-31'], '2025-05-09')).toBe(2);
    });

    it('treats today as not yet passed (deadline on today is still relevant)', () => {
        expect(getRelevantDeadlineIndex(['2025-05-09', '2099-12-31'], '2025-05-09')).toBe(0);
    });
});

describe('getFutureDeadlines', () => {
    it('keeps the original 1-based ordinal after filtering past deadlines', () => {
        const result = getFutureDeadlines(['2020-01-01', '2099-06-01', '2099-12-31'], '2025-05-09');
        expect(result).toEqual([
            {date: '2099-06-01', ordinal: 2},
            {date: '2099-12-31', ordinal: 3},
        ]);
    });

    it('returns an empty array when all deadlines have passed', () => {
        expect(getFutureDeadlines(['2020-01-01', '2021-06-01'], '2025-05-09')).toEqual([]);
    });

    it('includes a deadline that is exactly today', () => {
        expect(getFutureDeadlines(['2025-05-09'], '2025-05-09')).toEqual([
            {date: '2025-05-09', ordinal: 1},
        ]);
    });

    it('returns all deadlines with ordinals when none have passed', () => {
        expect(getFutureDeadlines(['2099-01-01', '2099-06-01'], '2025-05-09')).toEqual([
            {date: '2099-01-01', ordinal: 1},
            {date: '2099-06-01', ordinal: 2},
        ]);
    });
});
