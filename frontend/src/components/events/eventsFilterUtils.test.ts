import {describe, expect, it} from 'vitest';
import {
    combineYearAndTimeWindowToDateParams,
    DEFAULT_TIME_WINDOW,
    getDefaultSortForTimeWindow,
    getTimeWindowFromWhenParam,
    getYearRange,
    isCurrentYear,
    timeWindowToDateParams,
} from './eventsFilterUtils';

describe('eventsFilterUtils', () => {
    describe('timeWindowToDateParams', () => {
        it('maps Budoucí to dateFrom=today', () => {
            const today = '2024-06-15';
            const result = timeWindowToDateParams('budouci', today);
            expect(result).toEqual({dateFrom: '2024-06-15', dateTo: undefined});
        });

        it('maps Proběhlé to dateTo=today-1', () => {
            const today = '2024-06-15';
            const result = timeWindowToDateParams('probehle', today);
            expect(result).toEqual({dateFrom: undefined, dateTo: '2024-06-14'});
        });

        it('maps Vše to neither dateFrom nor dateTo', () => {
            const today = '2024-06-15';
            const result = timeWindowToDateParams('vse', today);
            expect(result).toEqual({dateFrom: undefined, dateTo: undefined});
        });

        it('computes yesterday correctly for Jan 1st (year boundary)', () => {
            const today = '2024-01-01';
            const result = timeWindowToDateParams('probehle', today);
            expect(result).toEqual({dateFrom: undefined, dateTo: '2023-12-31'});
        });

        it('computes yesterday correctly for Mar 1st in leap year', () => {
            const today = '2024-03-01';
            const result = timeWindowToDateParams('probehle', today);
            expect(result).toEqual({dateFrom: undefined, dateTo: '2024-02-29'});
        });
    });

    describe('getDefaultSortForTimeWindow', () => {
        it('returns eventDate,asc for Budoucí', () => {
            expect(getDefaultSortForTimeWindow('budouci')).toEqual({by: 'eventDate', direction: 'asc'});
        });

        it('returns eventDate,desc for Proběhlé', () => {
            expect(getDefaultSortForTimeWindow('probehle')).toEqual({by: 'eventDate', direction: 'desc'});
        });

        it('returns eventDate,desc for Vše', () => {
            expect(getDefaultSortForTimeWindow('vse')).toEqual({by: 'eventDate', direction: 'desc'});
        });
    });

    const NOW = new Date(2024, 5, 15);

    describe('getYearRange', () => {
        it('returns range from currentYear-10 to currentYear+2', () => {
            const range = getYearRange(NOW);
            expect(range[0]).toBe(2014);
            expect(range[range.length - 1]).toBe(2026);
            expect(range).toHaveLength(13);
        });

        it('returns years in ascending order', () => {
            const range = getYearRange(NOW);
            for (let i = 1; i < range.length; i++) {
                expect(range[i]).toBe(range[i - 1] + 1);
            }
        });
    });

    describe('getTimeWindowFromWhenParam', () => {
        it.each([
            ['budouci', 'budouci'],
            ['probehle', 'probehle'],
            ['vse', 'vse'],
            [null, DEFAULT_TIME_WINDOW],
            ['unknown', DEFAULT_TIME_WINDOW],
        ])('maps %s to %s', (param, expected) => {
            expect(getTimeWindowFromWhenParam(param)).toBe(expected);
        });
    });

    describe('isCurrentYear', () => {
        it.each([
            [2024, true],
            [2023, false],
            [2025, false],
            [null, false],
        ])('returns for year %s: %s', (year, expected) => {
            expect(isCurrentYear(year, NOW)).toBe(expected);
        });
    });

    describe('combineYearAndTimeWindowToDateParams — AND semantics', () => {
        const today = '2024-06-15';

        it('when year and Budoucí: dateFrom=max(today, Y-01-01), dateTo=Y-12-31', () => {
            // today (2024-06-15) > 2024-01-01, so dateFrom = today
            expect(combineYearAndTimeWindowToDateParams(2024, 'budouci', today)).toEqual({
                dateFrom: '2024-06-15',
                dateTo: '2024-12-31',
            });
        });

        it('when year and Budoucí and today is before year start: dateFrom=Y-01-01, dateTo=Y-12-31', () => {
            // today (2024-06-15) < 2025-01-01, so dateFrom = 2025-01-01
            expect(combineYearAndTimeWindowToDateParams(2025, 'budouci', today)).toEqual({
                dateFrom: '2025-01-01',
                dateTo: '2025-12-31',
            });
        });

        it('when year and Proběhlé: dateFrom=Y-01-01, dateTo=min(yesterday, Y-12-31)', () => {
            // yesterday (2024-06-14) < 2024-12-31, so dateTo = yesterday
            expect(combineYearAndTimeWindowToDateParams(2024, 'probehle', today)).toEqual({
                dateFrom: '2024-01-01',
                dateTo: '2024-06-14',
            });
        });

        it('when year and Proběhlé and yesterday is after year end: dateFrom=Y-01-01, dateTo=Y-12-31', () => {
            // today is 2025-06-15, yesterday is 2025-06-14, year is 2024, yesterday > 2024-12-31
            expect(combineYearAndTimeWindowToDateParams(2024, 'probehle', '2025-06-15')).toEqual({
                dateFrom: '2024-01-01',
                dateTo: '2024-12-31',
            });
        });

        it('when year and Vše: dateFrom=Y-01-01, dateTo=Y-12-31 (whole year)', () => {
            expect(combineYearAndTimeWindowToDateParams(2024, 'vse', today)).toEqual({
                dateFrom: '2024-01-01',
                dateTo: '2024-12-31',
            });
        });

        it('when no year and Budoucí: only dateFrom=today (no dateTo)', () => {
            expect(combineYearAndTimeWindowToDateParams(null, 'budouci', today)).toEqual({
                dateFrom: '2024-06-15',
                dateTo: undefined,
            });
        });

        it('when no year and Proběhlé: only dateTo=yesterday (no dateFrom)', () => {
            expect(combineYearAndTimeWindowToDateParams(null, 'probehle', today)).toEqual({
                dateFrom: undefined,
                dateTo: '2024-06-14',
            });
        });

        it('when no year and Vše: no date constraints', () => {
            expect(combineYearAndTimeWindowToDateParams(null, 'vse', today)).toEqual({
                dateFrom: undefined,
                dateTo: undefined,
            });
        });
    });
});
