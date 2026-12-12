import {render, renderHook, screen, waitFor} from '@testing-library/react';
import {QueryClientProvider} from '@tanstack/react-query';
import React, {type ReactNode} from 'react';
import {afterEach, describe, expect, it, vi} from 'vitest';
import {ApplicationTimeProvider} from '../contexts/ApplicationTimeProvider';
import {createTestQueryClient, stubFetch} from '../__mocks__/halDialogTest';
import {TIME_TRAVEL_REFRESH_MS, useNow, useTodayIso} from './useNow';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const createWrapper = () => {
    const queryClient = createTestQueryClient();
    return ({children}: {children: ReactNode}) =>
        React.createElement(QueryClientProvider, {client: queryClient},
            React.createElement(ApplicationTimeProvider, null, children));
};

const mockApi = (root: unknown, timeTravel?: unknown) =>
    stubFetch(url => url.endsWith('/api/time-travel') ? timeTravel : root).fetchSpy;

const calledUrls = (fetchMock: ReturnType<typeof vi.fn>) => fetchMock.mock.calls.map(call => String(call[0]));

afterEach(() => {
    vi.unstubAllGlobals();
    vi.useRealTimers();
});

describe('useNow', () => {
    it('returns the browser time without a provider', () => {
        const before = Date.now();

        const {result} = renderHook(() => useNow());

        expect(result.current.getTime()).toBeGreaterThanOrEqual(before);
        expect(result.current.getTime()).toBeLessThanOrEqual(Date.now());
    });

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

        it('does not poll the time-travel resource', async () => {
            vi.useFakeTimers({shouldAdvanceTime: true});
            const consoleError = vi.spyOn(console, 'error').mockImplementation(() => undefined);
            const fetchMock = mockApi({_links: {self: {href: '/api'}}});
            renderHook(() => useNow(), {wrapper: createWrapper()});
            await waitFor(() => expect(fetchMock).toHaveBeenCalled());
            const callsBefore = fetchMock.mock.calls.length;

            await vi.advanceTimersByTimeAsync(TIME_TRAVEL_REFRESH_MS * 2);

            expect(fetchMock.mock.calls.length).toBe(callsBefore);
            expect(consoleError).not.toHaveBeenCalled();
            consoleError.mockRestore();
        });
    });

    describe('with the timeTravel root link', () => {
        const root = {_links: {timeTravel: {href: 'http://localhost/api/time-travel'}}};
        const applicationTime = '2030-05-17T10:00:00Z';

        const setup = () => mockApi(root, {applicationTime, offset: 'P3D', _links: {self: {href: '/api/time-travel'}}});

        it('returns application time moved on by the time elapsed since it was received', async () => {
            setup();
            const {result} = renderHook(() => useNow(), {wrapper: createWrapper()});

            await waitFor(() => expect(result.current.getFullYear()).toBe(2030));

            const drift = result.current.getTime() - new Date(applicationTime).getTime();
            expect(drift).toBeGreaterThanOrEqual(0);
            expect(drift).toBeLessThan(5000);
        });

        it('fetches the time-travel resource once for all consumers', async () => {
            const fetchMock = setup();
            const Consumers = () => <><Probe id="a"/><Probe id="b"/></>;
            const Probe = ({id}: {id: string}) => <span data-testid={id}>{useTodayIso()}</span>;
            render(
                <QueryClientProvider client={createTestQueryClient()}>
                    <ApplicationTimeProvider><Consumers/></ApplicationTimeProvider>
                </QueryClientProvider>
            );

            await waitFor(() => expect(screen.getByTestId('a')).toHaveTextContent('2030-05-17'));
            expect(screen.getByTestId('b')).toHaveTextContent('2030-05-17');
            expect(calledUrls(fetchMock).filter(url => url.includes('time-travel'))).toHaveLength(1);
        });

        it('picks up a time shift made on the server within a minute', async () => {
            vi.useFakeTimers({shouldAdvanceTime: true});
            let serverTime = applicationTime;
            stubFetch(url => url.endsWith('/api/time-travel')
                ? {applicationTime: serverTime, offset: 'P3D', _links: {self: {href: '/api/time-travel'}}}
                : root);
            const {result} = renderHook(() => useNow(), {wrapper: createWrapper()});
            await waitFor(() => expect(result.current.getFullYear()).toBe(2030));

            serverTime = '2031-05-17T10:00:00Z';
            await vi.advanceTimersByTimeAsync(TIME_TRAVEL_REFRESH_MS);

            await waitFor(() => expect(result.current.getFullYear()).toBe(2031));
        });
    });
});
