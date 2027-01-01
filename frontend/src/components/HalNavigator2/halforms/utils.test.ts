import {describe, expect, it} from 'vitest';
import {isMultipleProperty, sanitizeFormValues} from './utils.ts';
import type {HalFormsProperty} from '../../../api';

const prop = (overrides: Partial<HalFormsProperty>): HalFormsProperty => ({
    name: 'testField',
    type: 'text',
    ...overrides,
});

describe('isMultipleProperty', () => {
    it('returns true when multiple is true', () => {
        expect(isMultipleProperty(prop({multiple: true}))).toBe(true);
    });

    it('returns true when backend sends multi: true', () => {
        expect(isMultipleProperty(prop({multi: true}))).toBe(true);
    });

    it('returns false when both multiple and multi are absent', () => {
        expect(isMultipleProperty(prop({}))).toBe(false);
    });

    it('returns false when multiple is false', () => {
        expect(isMultipleProperty(prop({multiple: false}))).toBe(false);
    });

    it('returns false when multi is false', () => {
        expect(isMultipleProperty(prop({multi: false}))).toBe(false);
    });
});

describe('sanitizeFormValues', () => {
    const guardian = {name: 'John', birthDate: '2000-01-01'};
    const tags = ['a', 'b'];

    it.each<[string, unknown, unknown]>([
        ['an empty string', '', null],
        ['a non-empty string', 'Jan', 'Jan'],
        ['null', null, null],
        ['an object', guardian, guardian],
        ['a boolean', false, false],
        ['an array', tags, tags],
    ])('maps %s', (_case, input, expected) => {
        expect(sanitizeFormValues({field: input}).field).toBe(expected);
    });

    it('handles multiple fields in one call', () => {
        const result = sanitizeFormValues({
            firstName: 'Jan',
            bankAccountNumber: '',
            guardian: '',
            identityCard: '',
        });

        expect(result.firstName).toBe('Jan');
        expect(result.bankAccountNumber).toBeNull();
        expect(result.guardian).toBeNull();
        expect(result.identityCard).toBeNull();
    });
});
