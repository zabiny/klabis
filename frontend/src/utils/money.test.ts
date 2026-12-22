import {formatMoney, parseMoney} from './money.ts';

describe('formatMoney', () => {
    it.each([
        ['100 CZK', '100 Kč'],
        ['1200 CZK', '1 200 Kč'],
        ['1234567.5 CZK', '1 234 567,50 Kč'],
        ['12.5 EUR', '12,50 EUR'],
        ['100.00 CZK', '100 Kč'],
        ['-20 CZK', '-20 Kč'],
        ['0 CZK', '0 Kč'],
    ])('prints %s as %s', (text, expected) => {
        expect(formatMoney(text)).toBe(expected);
    });

    it('prints the absolute value when asked', () => {
        expect(formatMoney('-12.5 EUR', {absolute: true})).toBe('12,50 EUR');
    });

    it.each([undefined, null, '', 'abc', 100])('prints a placeholder for %s', (value) => {
        expect(formatMoney(value)).toBe('- Kč');
    });
});

describe('parseMoney', () => {
    it('splits the API text without going through a floating point number', () => {
        expect(parseMoney('-12345678901234567.89 EUR')).toEqual({amount: '-12345678901234567.89', currency: 'EUR'});
    });

    it.each([undefined, null, '', '100', 'CZK', {amount: 1, currency: 'CZK'}])('returns nothing for %s', (value) => {
        expect(parseMoney(value)).toBeUndefined();
    });
});
