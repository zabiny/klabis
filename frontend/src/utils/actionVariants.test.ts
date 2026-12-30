import {describe, it, expect} from 'vitest';
import {getActionVariant} from './actionVariants';

describe('getActionVariant', () => {
    it.each([
        ['registerForEvent', 'primary-ghost'],
        ['publishEvent', 'primary-ghost'],
        ['newRegistration', 'primary-ghost'],
        ['unregisterFromEvent', 'warning-ghost'],
        ['cancelEvent', 'danger-ghost'],
        ['updateEvent', 'ghost'],
    ])('maps %s to %s', (name, variant) => {
        expect(getActionVariant(name)).toBe(variant);
    });

    it('falls back to ghost for unknown affordance names', () => {
        expect(getActionVariant('totallyUnknown')).toBe('ghost');
    });
});
