import {parseDate} from './calendarDate';

describe('parseDate', () => {
    it.each(['invalid-date', '2025-13-01'])('returns undefined for "%s"', value => {
        expect(parseDate(value)).toBeUndefined();
    });
});
