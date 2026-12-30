import React from 'react';
import {act, renderHook, waitFor} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import {AuthProvider} from './AuthContext2';
import {useAuth} from './authContext';
import {getRegisteredEndpoint, setRegisteredEndpoint} from '../pwa/pushSubscriptionStore';
import type {User, UserManager} from 'oidc-client-ts';

const navigate = vi.fn();
vi.mock('react-router-dom', async (importOriginal) => ({
    ...(await importOriginal<typeof import('react-router-dom')>()),
    useNavigate: () => navigate,
}));

const callOrder: string[] = [];
const signoutRedirect = vi.fn(async () => {
    callOrder.push('signoutRedirect');
});
const userManager = {
    getUser: vi.fn(async () => null),
    signinRedirect: vi.fn(async () => undefined),
    signoutRedirect,
    signinRedirectCallback: vi.fn(),
    settings: {redirect_uri: 'http://localhost/callback'},
    events: {
        addUserLoaded: vi.fn(),
        addUserUnloaded: vi.fn(),
        removeUserLoaded: vi.fn(),
        removeUserUnloaded: vi.fn(),
    },
} as unknown as UserManager;

const getServiceWorkerRegistration = vi.fn();
vi.mock('../pwa/registerServiceWorker', () => ({
    getServiceWorkerRegistration: () => getServiceWorkerRegistration(),
}));

const ENDPOINT = 'https://push.example/subscription-1';

const wrapper = ({children}: { children: React.ReactNode }) => (
    <MemoryRouter>
        <AuthProvider userManager={userManager}>{children}</AuthProvider>
    </MemoryRouter>
);

async function renderAuth() {
    const hook = renderHook(() => useAuth(), {wrapper});
    await waitFor(() => expect(hook.result.current.isLoading).toBe(false));
    return hook;
}

function registrationWith(getSubscription: () => Promise<unknown>) {
    return {pushManager: {getSubscription}};
}

describe('AuthProvider user state', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('follows user loaded and unloaded events of the shared user manager', async () => {
        const {result} = await renderAuth();
        const onUserLoaded = vi.mocked(userManager.events.addUserLoaded).mock.calls.at(-1)![0];
        const onUserUnloaded = vi.mocked(userManager.events.addUserUnloaded).mock.calls.at(-1)![0];

        act(() => onUserLoaded({expired: false, profile: {sub: '1'}} as User));
        expect(result.current.isAuthenticated).toBe(true);

        act(() => onUserUnloaded());
        expect(result.current.isAuthenticated).toBe(false);
    });
});

describe('AuthProvider logout', () => {
    beforeEach(() => {
        callOrder.length = 0;
        vi.clearAllMocks();
        vi.stubGlobal('PushManager', class {});
        setRegisteredEndpoint(ENDPOINT);
    });

    afterEach(() => {
        vi.useRealTimers();
        vi.unstubAllGlobals();
        localStorage.clear();
    });

    it('unsubscribes the push subscription before signoutRedirect', async () => {
        let endpointAtUnsubscribe: string | null = ENDPOINT;
        const unsubscribe = vi.fn(async () => {
            endpointAtUnsubscribe = getRegisteredEndpoint();
            callOrder.push('unsubscribe');
            return true;
        });
        getServiceWorkerRegistration.mockResolvedValue(registrationWith(async () => ({unsubscribe})));
        const {result} = await renderAuth();

        await act(() => result.current.logout());

        expect(endpointAtUnsubscribe).toBeNull();
        expect(callOrder).toEqual(['unsubscribe', 'signoutRedirect']);
    });

    it('logs out when there is no subscription', async () => {
        getServiceWorkerRegistration.mockResolvedValue(registrationWith(async () => null));
        const {result} = await renderAuth();

        await act(() => result.current.logout());

        expect(getRegisteredEndpoint()).toBeNull();
        expect(signoutRedirect).toHaveBeenCalled();
    });

    it('logs out when there is no service worker registration', async () => {
        getServiceWorkerRegistration.mockResolvedValue(null);
        const {result} = await renderAuth();

        await act(() => result.current.logout());

        expect(signoutRedirect).toHaveBeenCalled();
    });

    it('logs out when unsubscribe rejects', async () => {
        getServiceWorkerRegistration.mockResolvedValue(
            registrationWith(async () => ({unsubscribe: () => Promise.reject(new Error('boom'))})));
        const {result} = await renderAuth();

        await act(() => result.current.logout());

        expect(getRegisteredEndpoint()).toBeNull();
        expect(signoutRedirect).toHaveBeenCalled();
    });

    it('logs out when push is unsupported', async () => {
        vi.stubGlobal('PushManager', undefined);
        delete (globalThis as {PushManager?: unknown}).PushManager;
        const {result} = await renderAuth();

        await act(() => result.current.logout());

        expect(getServiceWorkerRegistration).not.toHaveBeenCalled();
        expect(signoutRedirect).toHaveBeenCalled();
    });

    it('logs out when unsubscribe hangs', async () => {
        getServiceWorkerRegistration.mockResolvedValue(
            registrationWith(async () => ({unsubscribe: () => new Promise(() => {})})));
        const {result} = await renderAuth();
        vi.useFakeTimers();

        const logout = act(() => result.current.logout());
        await vi.advanceTimersByTimeAsync(2000);
        await logout;

        expect(signoutRedirect).toHaveBeenCalled();
        expect(getRegisteredEndpoint()).toBeNull();
    });

    it('does not start sign-in while logout is in progress', async () => {
        getServiceWorkerRegistration.mockResolvedValue(
            registrationWith(async () => ({unsubscribe: () => new Promise(() => {})})));
        const {result} = await renderAuth();
        vi.useFakeTimers();

        const logout = act(() => result.current.logout());
        act(() => result.current.login());
        await vi.advanceTimersByTimeAsync(2000);
        await logout;
        act(() => result.current.login());

        expect(userManager.signinRedirect).not.toHaveBeenCalled();
        expect(signoutRedirect).toHaveBeenCalledTimes(1);
    });

    it('allows sign-in again after signoutRedirect rejects', async () => {
        getServiceWorkerRegistration.mockResolvedValue(registrationWith(async () => null));
        signoutRedirect.mockRejectedValueOnce(new Error('boom'));
        const {result} = await renderAuth();

        await act(() => result.current.logout());
        act(() => result.current.login());

        expect(userManager.signinRedirect).toHaveBeenCalledTimes(1);
    });
});

describe('AuthProvider return path', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    afterEach(() => {
        window.history.replaceState(null, '', '/');
    });

    it('passes the current location as return path when starting sign-in', async () => {
        window.history.replaceState(null, '', '/events/42?x=1#y');
        const {result} = await renderAuth();

        act(() => result.current.login());

        expect(userManager.signinRedirect).toHaveBeenCalledWith({state: {returnTo: '/events/42?x=1#y'}});
    });

    it('passes the home page as return path when sign-in starts on the callback route', async () => {
        window.history.replaceState(null, '', '/auth/callback?code=x');
        vi.mocked(userManager.signinRedirectCallback).mockResolvedValue({expired: false, profile: {sub: '1'}} as User);
        const {result} = await renderAuth();

        act(() => result.current.login());

        expect(userManager.signinRedirect).toHaveBeenCalledWith({state: {returnTo: '/'}});
    });

    describe('after sign-in callback', () => {
        const renderCallback = async (state: unknown) => {
            window.history.replaceState(null, '', '/callback?code=x');
            vi.mocked(userManager.signinRedirectCallback).mockResolvedValue(
                {expired: false, profile: {sub: '1'}, state} as unknown as User);
            await renderAuth();
        };

        it('navigates to the remembered page', async () => {
            await renderCallback({returnTo: '/membership-fee-types'});

            expect(navigate).toHaveBeenCalledWith('/membership-fee-types', {replace: true});
        });

        it.each([
            ['missing state', undefined],
            ['foreign target', {returnTo: '//evil.example'}],
            ['callback route', {returnTo: '/auth/callback'}],
        ])('navigates to the home page for %s', async (_name, state) => {
            await renderCallback(state);

            expect(navigate).toHaveBeenCalledWith('/', {replace: true});
        });
    });
});
