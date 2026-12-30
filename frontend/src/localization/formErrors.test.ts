import {describe, expect, it} from 'vitest';
import {ApiError} from '../api/apiError';
import {describeError} from './describeError';
import {describeFormError, describeFormErrorInline, fieldMessages, fieldOfPath} from './formErrors';
import {labels} from './labels';

const validationFailed = (details: ConstructorParameters<typeof ApiError>[1]) =>
    new ApiError(400, {type: '/errors/validation-failed', ...details});

const votingDeadlineError = new ApiError(400, {
    type: '/errors/voting-deadline-not-in-future',
    field: 'votingDeadline',
});

const fieldsError = validationFailed({fieldErrors: {name: 'nesmí být prázdné', email: 'musí být e-mailová adresa'}});

describe('describeFormError', () => {
    it('lists form-level error texts', () => {
        const summary = describeFormError(validationFailed({errors: ['Hesla se neshodují']}));

        expect(summary).toEqual({message: undefined, details: ['Hesla se neshodují'], hasFieldErrors: false});
    });

    it('leaves out the generic validation message when field errors say it all', () => {
        const summary = describeFormError(fieldsError);

        expect(summary.message).toBeUndefined();
        expect(summary.hasFieldErrors).toBe(true);
    });

    it('keeps the generic validation message when validation-failed carries no details', () => {
        const summary = describeFormError(validationFailed({}));

        expect(summary.message).toBe(labels.errorTypes['/errors/validation-failed']({}));
    });

    it('introduces field errors by the prompts of their fields, after the form-level texts', () => {
        const error = validationFailed({errors: ['Obecná chyba'], fieldErrors: {name: 'chyba'}});

        expect(describeFormError(error, {name: 'Název'}).details).toEqual(['Obecná chyba', 'Název: chyba']);
    });

    it('names the field of a nested key by the prompt of its template property', () => {
        const error = validationFailed({fieldErrors: {'address.street': 'nesmí být prázdné'}});

        expect(describeFormError(error, {address: 'Adresa'}).details).toEqual(['Adresa: nesmí být prázdné']);
    });

    it('shows an unmatched field error without its raw key', () => {
        const error = validationFailed({fieldErrors: {unknownKey: 'chyba'}});

        expect(describeFormError(error, {name: 'Název'}).details).toEqual(['chyba']);
    });

    it('introduces a typed error by the prompt of its field', () => {
        const summary = describeFormError(votingDeadlineError, {votingDeadline: 'Termín'});

        expect(summary.message).toBe('Termín: Uzávěrka výběru musí být v budoucnosti.');
        expect(summary.details).toEqual([]);
    });

    it('words a typed error bound to a field that is not in the form without a label', () => {
        const summary = describeFormError(votingDeadlineError, {name: 'Název'});

        expect(summary.message).toBe('Uzávěrka výběru musí být v budoucnosti.');
    });

    it('falls back to the generic description of an error that is not from the API', () => {
        const error = new Error('Failed to fetch');

        expect(describeFormError(error)).toEqual({message: describeError(error), details: [], hasFieldErrors: false});
    });
});

describe('describeFormErrorInline', () => {
    it('joins the labelled field errors into one line', () => {
        expect(describeFormErrorInline(fieldsError, {name: 'Název', email: 'E-mail'}))
            .toBe('Název: nesmí být prázdné, E-mail: musí být e-mailová adresa');
    });

    it('puts the message ahead of the details', () => {
        const error = new ApiError(409, {type: '/errors/conflict', errors: ['Detail']});

        expect(describeFormErrorInline(error)).toBe(`${describeError(error)}, Detail`);
    });

    it('is the description of an error without details', () => {
        expect(describeFormErrorInline(votingDeadlineError)).toBe('Uzávěrka výběru musí být v budoucnosti.');
    });
});

describe('fieldMessages', () => {
    it('returns the field errors by request path', () => {
        const error = validationFailed({fieldErrors: {'categories[0].name': 'chyba'}});

        expect(fieldMessages(error)).toEqual({'categories.0.name': 'chyba'});
    });

    it('includes the message of a typed error bound to one field', () => {
        expect(fieldMessages(votingDeadlineError))
            .toEqual({votingDeadline: 'Uzávěrka výběru musí být v budoucnosti.'});
    });

    it('prefers the field error of the server over the typed message of the same field', () => {
        const error = validationFailed({field: 'name', fieldErrors: {name: 'chyba'}});

        expect(fieldMessages(error)).toEqual({name: 'chyba'});
    });
});

describe('fieldOfPath', () => {
    it.each([
        ['name', 'name'],
        ['address.city', 'address'],
        ['rules[0].fixedAmount', 'rules'],
    ])('returns the template property of %s', (path, property) => {
        expect(fieldOfPath(path)).toBe(property);
    });
});
