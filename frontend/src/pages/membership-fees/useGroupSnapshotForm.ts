import {useCallback, useMemo} from 'react';
import type {GetFeeGroupResource} from '../../api';

const withoutEmptyValues = (rules: unknown): unknown[] =>
    (Array.isArray(rules) ? rules : []).map((rule: object) =>
        Object.fromEntries(Object.entries(rule).filter(([, value]) => value !== '' && value !== null && value !== undefined)));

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
        const untouched = JSON.stringify(sent) === JSON.stringify(withoutEmptyValues(initialData.rules));
        return untouched ? payload : {...payload, rules: sent};
    }, [initialData]);

    return {initialData, postprocessPayload};
};
