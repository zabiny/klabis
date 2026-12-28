import {renderHook} from '@testing-library/react';
import {describe, expect, it} from 'vitest';
import type {GetFeeGroupResource} from '../../api';
import {useGroupSnapshotForm} from './useGroupSnapshotForm.ts';

const group = {
    name: 'Skupina',
    rulesSnapshot: [
        {eventTypeId: 'type-1', rankingShortName: 'A', ruleType: 'FIXED_AMOUNT', fixedAmount: {amount: 100, currency: 'CZK'}},
    ],
} as unknown as GetFeeGroupResource;

const payloadFor = (rules: unknown) => {
    const {result} = renderHook(() => useGroupSnapshotForm(group));
    return result.current.postprocessPayload({name: 'Skupina', rules});
};

describe('useGroupSnapshotForm', () => {
    it('leaves out untouched rules even when the form lists their keys in another order', () => {
        expect(payloadFor([
            {fixedAmount: {currency: 'CZK', amount: 100}, percent: undefined, ruleType: 'FIXED_AMOUNT', rankingShortName: 'A', eventTypeId: 'type-1'},
        ])).not.toHaveProperty('rules');
    });

    it('sends the rules once a nested value changes', () => {
        expect(payloadFor([
            {eventTypeId: 'type-1', rankingShortName: 'A', ruleType: 'FIXED_AMOUNT', fixedAmount: {amount: 200, currency: 'CZK'}},
        ])).toHaveProperty('rules');
    });
});
