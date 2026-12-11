import {renderHook, waitFor} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React, {type ReactNode} from 'react';
import {vi} from 'vitest';
import {useIsAdmin} from './useIsAdmin';
import {useRootNavigation} from './useRootNavigation';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const createWrapper = () => {
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return ({children}: {children: ReactNode}) =>
        React.createElement(QueryClientProvider, {client: queryClient}, children);
};

const mockRootLinks = (rels: string[]) => {
    const body = {_links: Object.fromEntries(rels.map(rel => [rel, {href: `/api/${rel}`}]))};
    (globalThis as Record<string, unknown>).fetch = vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => body,
        headers: new Headers(),
        clone: function () { return this; },
    } as unknown as Response);
};

describe('useIsAdmin', () => {
    it('is true when the root resource has the admin link', async () => {
        mockRootLinks(['members', 'admin']);

        const {result} = renderHook(() => useIsAdmin(), {wrapper: createWrapper()});

        await waitFor(() => expect(result.current.isAdmin).toBe(true));
    });

    it('is false when the root resource has no admin link', async () => {
        mockRootLinks(['members']);

        const {result} = renderHook(() => useIsAdmin(), {wrapper: createWrapper()});

        await waitFor(() => expect(result.current.isLoading).toBe(false));
        expect(result.current.isAdmin).toBe(false);
    });

    it('does not turn the admin link into a menu item', async () => {
        mockRootLinks(['members', 'admin']);

        const {result} = renderHook(() => useRootNavigation(), {wrapper: createWrapper()});

        await waitFor(() => expect(result.current.data).toBeDefined());
        expect(result.current.data?.map(i => i.rel)).toEqual(['members']);
    });
});
