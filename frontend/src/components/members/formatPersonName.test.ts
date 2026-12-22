import {describe, expect, it} from 'vitest';
import {formatPersonName, hasPersonName, type PersonNameVariant} from './formatPersonName';

const person = {firstName: 'Jana', lastName: 'Nováková', registrationNumber: 'ZBM9500'};

describe('formatPersonName', () => {
    it.each<[PersonNameVariant, string]>([
        ['firstName', 'Jana'],
        ['lastName', 'Nováková'],
        ['fullName', 'Jana Nováková'],
        ['fullNameWithRegNumber', 'Jana Nováková (ZBM9500)'],
        ['regNumber', 'ZBM9500'],
    ])('formats the %s variant', (variant, expected) => {
        expect(formatPersonName(person, variant)).toBe(expected);
    });

    it('formats the full name by default', () => {
        expect(formatPersonName(person)).toBe('Jana Nováková');
    });

    it.each<PersonNameVariant>(['firstName', 'lastName', 'fullName', 'fullNameWithRegNumber', 'regNumber'])(
        'shows "—" for the %s variant of a person without any data', (variant) => {
            expect(formatPersonName(undefined, variant)).toBe('—');
            expect(formatPersonName({firstName: null, lastName: '', registrationNumber: undefined}, variant)).toBe('—');
        });

    it.each<[string, Parameters<typeof formatPersonName>[0], PersonNameVariant, string]>([
        ['only the first name', {firstName: 'Jana'}, 'fullName', 'Jana'],
        ['only the last name', {lastName: 'Nováková'}, 'fullName', 'Nováková'],
        ['no registration number', {firstName: 'Jana', lastName: 'Nováková'}, 'fullNameWithRegNumber', 'Jana Nováková'],
        ['only the registration number', {registrationNumber: 'ZBM9500'}, 'fullNameWithRegNumber', '— (ZBM9500)'],
    ])('handles %s', (_case, input, variant, expected) => {
        expect(formatPersonName(input, variant)).toBe(expected);
    });
});

describe('hasPersonName', () => {
    it.each([
        [{firstName: 'Jana'}, true],
        [{lastName: 'Nováková'}, true],
        [{registrationNumber: 'ZBM9500'}, false],
        [undefined, false],
    ])('for %o is %s', (input, expected) => {
        expect(hasPersonName(input)).toBe(expected);
    });
});
