import React from 'react';
import {renderHook, waitFor} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {useHalFormGetAvailability} from './useHalFormGetAvailability';
import {createMockResponse} from '../__mocks__/mockFetch';
import {ApiError} from '../api/authorizedFetch';
import {type Mock, vi} from 'vitest';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

describe('useHalFormGetAvailability', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
        vi.clearAllMocks();
        fetchSpy = vi.fn() as Mock;
        // eslint-disable-next-line @typescript-eslint/no-explicit-any
        (globalThis as any).fetch = fetchSpy;
    });

    afterEach(() => {
        // eslint-disable-next-line @typescript-eslint/no-explicit-any
        delete (globalThis as any).fetch;
    });

    const createWrapper = () => {
        return ({children}: {children: React.ReactNode}) => (
            <QueryClientProvider client={queryClient}>
                {children}
            </QueryClientProvider>
        );
    };

    it.each<[string, Record<string, string>, boolean]>([
        ['contains GET and POST', {Allow: 'GET, POST'}, true],
        ['is lowercase', {Allow: 'get, post'}, true],
        ['lists GET among multiple methods', {Allow: 'POST, GET, PATCH'}, true],
        ['does not contain GET', {Allow: 'POST, PATCH'}, false],
        ['is missing on a 200 response', {}, false],
    ])('reads isGetAllowed when the Allow header %s', async (_, headers, expected) => {
        fetchSpy.mockResolvedValueOnce(createMockResponse(null, 200, headers));

        const {result} = renderHook(
            () => useHalFormGetAvailability('/events/456', true),
            {wrapper: createWrapper()}
        );

        await waitFor(() => {
            expect(result.current.isLoading).toBe(false);
        });

        expect(result.current.isGetAllowed).toBe(expected);
        expect(result.current.error).toBeNull();
    });

    it('does not fire request when enabled is false', () => {
        const {result} = renderHook(
            () => useHalFormGetAvailability('/events/456', false),
            {wrapper: createWrapper()}
        );

        expect(fetchSpy).not.toHaveBeenCalled();
        expect(result.current.isGetAllowed).toBeUndefined();
        expect(result.current.isLoading).toBe(false);
    });

    it.each([
        ['an empty string', ''],
        ['undefined', undefined],
    ])('does not fire request when URL is %s', (_, url) => {
        const {result} = renderHook(
            () => useHalFormGetAvailability(url, true),
            {wrapper: createWrapper()}
        );

        expect(fetchSpy).not.toHaveBeenCalled();
        expect(result.current.isGetAllowed).toBeUndefined();
        expect(result.current.isLoading).toBe(false);
    });

    it('propagates error and keeps isGetAllowed undefined when OPTIONS fails', async () => {
        const fetchError = new ApiError(403);
        fetchSpy.mockRejectedValueOnce(fetchError);

        const {result} = renderHook(
            () => useHalFormGetAvailability('/events/456', true),
            {wrapper: createWrapper()}
        );

        await waitFor(() => {
            expect(result.current.isLoading).toBe(false);
        });

        expect(result.current.isGetAllowed).toBeUndefined();
        expect(result.current.error).toBeTruthy();
    });

    it('uses cached result — calling the hook twice with the same URL results in a single OPTIONS request', async () => {
        const sharedQueryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 60000},
            },
        });
        const wrapper = ({children}: {children: React.ReactNode}) => (
            <QueryClientProvider client={sharedQueryClient}>
                {children}
            </QueryClientProvider>
        );

        fetchSpy.mockResolvedValue(createMockResponse(null, 200, {'Allow': 'GET, POST'}));

        const {result: result1} = renderHook(
            () => useHalFormGetAvailability('/events/456', true),
            {wrapper}
        );

        await waitFor(() => {
            expect(result1.current.isGetAllowed).toBe(true);
        });

        const {result: result2} = renderHook(
            () => useHalFormGetAvailability('/events/456', true),
            {wrapper}
        );

        await waitFor(() => {
            expect(result2.current.isGetAllowed).toBe(true);
        });

        expect(fetchSpy).toHaveBeenCalledTimes(1);

        sharedQueryClient.clear();
    });
});
