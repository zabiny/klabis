import {act, renderHook, waitFor} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React, {type ReactNode} from 'react';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import {useNow} from './useNow';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const createWrapper = () => {
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
    return ({children}: {children: ReactNode}) =>
        React.createElement(QueryClientProvider, {client: queryClient}, children);
};

const jsonResponse = (data: unknown) => ({
    ok: true,
    status: 200,
    json: async () => data,
    headers: new Headers(),
    clone: function () { return this; },
}) as unknown as Response;

const mockApi = (root: unknown, timeTravel?: unknown) => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.endsWith('/api/time-travel')) return jsonResponse(timeTravel);
        return jsonResponse(root);
    });
    (globalThis as Record<string, unknown>).fetch = fetchMock;
    return fetchMock;
};

const calledUrls = (fetchMock: ReturnType<typeof vi.fn>) => fetchMock.mock.calls.map(call => String(call[0]));

afterEach(() => {
    delete (globalThis as Record<string, unknown>).fetch;
    vi.useRealTimers();
    vi.clearAllMocks();
});

describe('useNow', () => {
    describe('without the timeTravel root link', () => {
        it('returns the browser time and never fetches the time-travel resource', async () => {
            const fetchMock = mockApi({_links: {self: {href: '/api'}}});
            const before = Date.now();

            const {result} = renderHook(() => useNow(), {wrapper: createWrapper()});
            await waitFor(() => expect(fetchMock).toHaveBeenCalled());

            expect(result.current.getTime()).toBeGreaterThanOrEqual(before);
            expect(result.current.getTime()).toBeLessThanOrEqual(Date.now());
            expect(calledUrls(fetchMock).some(url => url.includes('time-travel'))).toBe(false);
        });
    });

    describe('with the timeTravel root link', () => {
        const root = {_links: {timeTravel: {href: 'http://localhost/api/time-travel'}}};
        const applicationTime = '2030-05-17T10:00:00Z';

        beforeEach(() => {
            mockApi(root, {applicationTime, offset: 'P3D', _links: {self: {href: '/api/time-travel'}}});
        });

        it('returns application time moved on by the time elapsed since it was received', async () => {
            const {result} = renderHook(() => useNow(), {wrapper: createWrapper()});

            await waitFor(() => expect(result.current.getFullYear()).toBe(2030));

            const drift = result.current.getTime() - new Date(applicationTime).getTime();
            expect(drift).toBeGreaterThanOrEqual(0);
            expect(drift).toBeLessThan(5000);
        });

        it('re-renders on the tick interval when asked to', async () => {
            vi.useFakeTimers({shouldAdvanceTime: true});
            const {result} = renderHook(() => useNow({tickMs: 30_000}), {wrapper: createWrapper()});
            await waitFor(() => expect(result.current.getFullYear()).toBe(2030));
            const first = result.current.getTime();

            act(() => {
                vi.advanceTimersByTime(30_000);
            });

            expect(result.current.getTime() - first).toBeGreaterThanOrEqual(30_000);
        });
    });
});
