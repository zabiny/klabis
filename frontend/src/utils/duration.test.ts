import {describe, expect, it} from 'vitest';
import {formatElapsed, formatInterval} from './duration';

describe('formatElapsed', () => {
    it.each([
        ['PT0.083544906S', '84 ms'],
        ['PT0.000012S', '< 1 ms'],
        ['PT0S', '< 1 ms'],
        ['PT0.9996S', '1 s'],
        ['PT4S', '4 s'],
        ['PT2.512345678S', '2,5 s'],
        ['PT59.96S', '1 min'],
        ['PT2M5.4S', '2 min 5 s'],
        ['PT1H2M30S', '1 h 2 min 30 s'],
        ['PT25H', '25 h'],
    ])('formats %s as %s', (value, expected) => {
        expect(formatElapsed(value)).toBe(expected);
    });

    it('keeps a value it cannot read', () => {
        expect(formatElapsed('soon')).toBe('soon');
    });
});

describe('formatInterval', () => {
    it.each([
        ['PT15M', 'každých 15 min'],
        ['PT1M', 'každou minutu'],
        ['PT2M', 'každé 2 min'],
        ['PT1H', 'každou hodinu'],
        ['PT2H', 'každé 2 h'],
        ['PT12H', 'každých 12 h'],
        ['PT1H30M', 'každých 90 min'],
        ['PT30S', 'každých 30 s'],
        ['PT1S', 'každou sekundu'],
    ])('formats %s as "%s"', (value, expected) => {
        expect(formatInterval(value)).toBe(expected);
    });
});
