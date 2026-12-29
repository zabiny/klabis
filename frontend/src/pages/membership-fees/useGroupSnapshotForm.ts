import {useCallback, useMemo} from 'react';
import type {GetFeeGroupResource} from '../../api';

const isFilled = (value: unknown): boolean => value !== '' && value !== null && value !== undefined;

const withoutEmptyValues = (rules: unknown): object[] =>
    (Array.isArray(rules) ? rules : []).map((rule: object) =>
        Object.fromEntries(Object.entries(rule).filter(([, value]) => isFilled(value))));

const canonical = (value: unknown): unknown => {
    if (Array.isArray(value)) return value.map(canonical);
    if (value === null || typeof value !== 'object') return value;
    return Object.fromEntries(Object.entries(value)
        .filter(([, nested]) => isFilled(nested))
        .sort(([a], [b]) => a.localeCompare(b))
        .map(([key, nested]) => [key, canonical(nested)]));
};

const sameRules = (a: unknown[], b: unknown[]): boolean => JSON.stringify(canonical(a)) === JSON.stringify(canonical(b));

/**
 * The group is read with `rulesSnapshot` but edited with `rules`, where the percentage is called `percent`.
 * The server keeps the rules of a request without `rules` and clears them on `[]`, so untouched rules are left out.
 */
export const useGroupSnapshotForm = (group: GetFeeGroupResource) => {
    const initialData = useMemo(() => ({
        ...group,
        rules: (group.rulesSnapshot ?? []).map(({percentage, ...rule}) => ({...rule, percent: percentage})),
    }), [group]);

    const postprocessPayload = useCallback(({rules, ...payload}: Record<string, unknown>): Record<string, unknown> => {
        const sent = withoutEmptyValues(rules);
        return sameRules(sent, initialData.rules) ? payload : {...payload, rules: sent};
    }, [initialData]);

    return {initialData, postprocessPayload};
};
