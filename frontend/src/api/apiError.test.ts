import {describe, expect, it} from 'vitest';
import {ApiError} from './apiError';

describe('ApiError field keys', () => {
    it('uses dotted paths for indexes of collection items', () => {
        const error = new ApiError(400, {
            field: 'categories[1]',
            fieldErrors: {'categories[0].name': 'a', 'coordinators[2]': 'b', name: 'c'},
        });

        expect(error.field).toBe('categories.1');
        expect(error.fieldErrors).toEqual({'categories.0.name': 'a', 'coordinators.2': 'b', name: 'c'});
    });
});
