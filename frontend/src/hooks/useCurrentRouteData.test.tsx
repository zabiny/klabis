import {renderHook} from '@testing-library/react';
import {vi} from 'vitest';
import type {HalRouteContextValue} from '../contexts/halRouteContext';
import {useCurrentRouteData} from './useCurrentRouteData';

const routeWith = (overrides: Partial<HalRouteContextValue> = {}): HalRouteContextValue => ({
    resourceData: null,
    navigateToResource: vi.fn(),
    isLoading: false,
    isFetching: false,
    dataUpdatedAt: Date.now(),
    error: null,
    refetch: vi.fn(async () => {}),
    pathname: '/events/1',
    queryState: 'success',
    getResourceLink: () => null,
    ...overrides,
});

const renderWith = (route: HalRouteContextValue) =>
    renderHook((props: HalRouteContextValue) => useCurrentRouteData(props), {initialProps: route});

describe('useCurrentRouteData', () => {
    it('does not load data just loaded again', () => {
        const route = routeWith();

        const {result} = renderWith(route);

        expect(result.current).toBe(false);
        expect(route.refetch).not.toHaveBeenCalled();
    });

    it('stops waiting when the load fails', () => {
        const stale = routeWith({dataUpdatedAt: Date.now() - 60_000});
        const {result, rerender} = renderWith(stale);
        expect(result.current).toBe(true);
        rerender({...stale, isFetching: true});
        expect(result.current).toBe(true);

        rerender({...stale, error: new Error('HTTP 500')});

        expect(result.current).toBe(false);
    });

    it('waits for a load which is already running', () => {
        const running = routeWith({isFetching: true});

        const {result, rerender} = renderWith(running);

        expect(result.current).toBe(true);
        expect(running.refetch).toHaveBeenCalledTimes(1);
        expect(running.refetch).toHaveBeenCalledWith({cancelRefetch: false});
        rerender({...running, isFetching: false, dataUpdatedAt: running.dataUpdatedAt! + 1});
        expect(result.current).toBe(false);
    });
});
