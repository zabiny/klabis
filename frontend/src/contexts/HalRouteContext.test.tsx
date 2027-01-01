import {render, renderHook, screen, waitFor} from '@testing-library/react';
import {HalRouteProvider, HalSubresourceProvider} from './HalRouteContext';
import * as authorizedFetchModule from '../api/authorizedFetch';
import {useHalRoute} from './halRouteContext';
import {AuthContext} from './authContext';
import {mockHalResponse} from '../__mocks__/halData';
import {createDelayedMockResponse, createMockResponse} from '../__mocks__/mockFetch';
import {BrowserRouter, MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React from 'react';
import {type Mock, vi} from 'vitest';

// Mock the auth user manager to return a user with access token
vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

describe('useHalRoute Hook', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
        vi.clearAllMocks();
        // Mock global fetch
        fetchSpy = vi.fn() as Mock;
        (globalThis as unknown as Record<string, unknown>).fetch = fetchSpy;
    });

    afterEach(() => {
        delete (globalThis as unknown as Record<string, unknown>).fetch;
    });

    const createWrapper = () => {
        return ({children}: { children: React.ReactNode }) => (
            <QueryClientProvider client={queryClient}>
                <BrowserRouter>
                    <HalRouteProvider>{children}</HalRouteProvider>
                </BrowserRouter>
            </QueryClientProvider>
        );
    };

    const mockFetchResponse = (data: unknown, status = 200) => {
        fetchSpy.mockResolvedValueOnce(createMockResponse(data, status));
    };

    const mockFetchError = (error: Error) => {
        fetchSpy.mockRejectedValueOnce(error);
    };

    describe('Hook Usage', () => {
        it('should throw error when used outside HalRouteProvider', () => {
            // Suppress console.error for this test
            const consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => {
            });

            expect(() => {
                renderHook(() => useHalRoute());
            }).toThrow('useHalRoute must be used within a component wrapped by HalRouteProvider');

            consoleSpy.mockRestore();
        });
    });

    describe('Authentication gating', () => {
        const renderWithAuth = (isAuthenticated: boolean, isLoading: boolean) =>
            renderHook(() => useHalRoute(), {
                wrapper: ({children}: { children: React.ReactNode }) => (
                    <QueryClientProvider client={queryClient}>
                        <BrowserRouter>
                            <AuthContext.Provider
                                value={{isAuthenticated, isLoading, login: vi.fn(), logout: vi.fn(), getUser: () => null}}>
                                <HalRouteProvider>{children}</HalRouteProvider>
                            </AuthContext.Provider>
                        </BrowserRouter>
                    </QueryClientProvider>
                ),
            });

        it('should not fetch while user is not authenticated', async () => {
            renderWithAuth(false, false);

            await new Promise(resolve => setTimeout(resolve, 50));
            expect(fetchSpy).not.toHaveBeenCalled();
        });

        it('should fetch once user is authenticated', async () => {
            mockFetchResponse(mockHalResponse());
            renderWithAuth(true, false);

            await waitFor(() => expect(fetchSpy).toHaveBeenCalled());
        });
    });

    describe('Loading State', () => {
        it('should have isLoading false after data is loaded', async () => {
            const mockData = mockHalResponse();
            mockFetchResponse(mockData);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.isLoading).toBe(false);
            });
            expect(result.current.queryState).toBe('success');
        });
    });

    describe('Url with a hash', () => {
        it.each([
            ['a route link', '/api/items?page=1#top', '/'],
            ['an absolute route link', 'https://localhost:8443/api/items?page=1#top', '/'],
            ['the current location', undefined, '/api/items?page=1#top'],
        ])('requests %s with a single hash', async (_, href, location) => {
            const requestSpy = vi.spyOn(authorizedFetchModule, 'authorizedFetch');
            mockFetchResponse(mockHalResponse({name: 'First'}));

            renderHook(() => useHalRoute(), {
                wrapper: ({children}: { children: React.ReactNode }) => (
                    <QueryClientProvider client={queryClient}>
                        <MemoryRouter initialEntries={[location]}>
                            <HalRouteProvider routeLink={href ? {href} : undefined}>{children}</HalRouteProvider>
                        </MemoryRouter>
                    </QueryClientProvider>
                ),
            });

            await waitFor(() => expect(requestSpy).toHaveBeenCalled());
            expect(requestSpy.mock.calls[0][0]).toBe('/api/items?page=1#top');
            requestSpy.mockRestore();
        });
    });

    describe('Previous data while a new url loads', () => {
        const renderRoute = (href: string) => {
            fetchSpy
                .mockResolvedValueOnce(createMockResponse(mockHalResponse({name: 'First'})))
                .mockReturnValue(new Promise(() => {}));
            let routeLink = {href};
            const hook = renderHook(() => useHalRoute(), {
                wrapper: ({children}: { children: React.ReactNode }) => (
                    <QueryClientProvider client={queryClient}>
                        <BrowserRouter>
                            <HalRouteProvider routeLink={routeLink}>{children}</HalRouteProvider>
                        </BrowserRouter>
                    </QueryClientProvider>
                ),
            });
            const open = (nextHref: string) => {
                routeLink = {href: nextHref};
                hook.rerender();
            };
            const awaitFirst = () => waitFor(() => expect(hook.result.current.resourceData).toMatchObject({name: 'First'}));
            return {result: hook.result, open, awaitFirst};
        };

        it.each([
            ['only the query changes', '/api/items?page=2'],
            ['the same path is written without the /api prefix', '/items?page=2'],
            ['the same path is written as an absolute url', 'https://localhost:8443/api/items?page=2#top'],
        ])('keeps the previous data when %s', async (_, nextHref) => {
            const {result, open, awaitFirst} = renderRoute('/api/items?page=1');
            await awaitFirst();

            open(nextHref);

            expect(result.current.isLoading).toBe(false);
            expect(result.current.queryState).toBe('success');
            expect(result.current.resourceData).toMatchObject({name: 'First'});
        });

        it('shows the loading state when the path changes', async () => {
            const {result, open, awaitFirst} = renderRoute('/api/items?page=1');
            await awaitFirst();

            open('/api/others?page=1');

            expect(result.current.isLoading).toBe(true);
            expect(result.current.resourceData).toBeNull();
        });

        it('shows the loading state when the path changes while a query change is pending', async () => {
            const {result, open, awaitFirst} = renderRoute('/api/items?page=1');
            await awaitFirst();

            open('/api/items?page=2');
            open('/api/others');

            expect(result.current.isLoading).toBe(true);
            expect(result.current.resourceData).toBeNull();
        });
    });

    describe('Resource Data', () => {
        it('should provide resourceData after successful fetch', async () => {
            const mockData = mockHalResponse({name: 'Test Item'});
            mockFetchResponse(mockData);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.resourceData).toEqual(mockData);
            });
            expect(result.current.error).toBeNull();
        });

        it('should be null initially', () => {
            fetchSpy.mockImplementationOnce(() =>
                createDelayedMockResponse(mockHalResponse(), 100),
            );

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            expect(result.current.resourceData).toBeNull();
        });

        it('should handle undefined data gracefully', async () => {
            mockFetchResponse(undefined);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.queryState).toBe('error');
            });
            expect(result.current.resourceData).toBeNull();
        });
    });

    describe('Error Handling', () => {
        it('should capture error when fetch fails', async () => {
            const testError = new Error('Fetch failed');
            mockFetchError(testError);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.error).toEqual(testError);
            });
            expect(result.current.queryState).toBe('error');
        });
    });

    describe('Pathname', () => {
        it('should provide current pathname', () => {
            mockFetchResponse(mockHalResponse());

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            expect(result.current.pathname).toBe('/');
        });
    });

    describe('Query State', () => {
        it('should have pending state while loading', () => {
            fetchSpy.mockImplementationOnce(() =>
                createDelayedMockResponse(mockHalResponse(), 100),
            );

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            expect(result.current.queryState).toBe('pending');
            expect(result.current.isLoading).toBe(true);
        });

        it('should be idle while authentication is not ready', async () => {
            const {result} = renderHook(() => useHalRoute(), {
                wrapper: ({children}: { children: React.ReactNode }) => (
                    <QueryClientProvider client={queryClient}>
                        <BrowserRouter>
                            <AuthContext.Provider
                                value={{
                                    isAuthenticated: false,
                                    isLoading: true,
                                    login: vi.fn(),
                                    logout: vi.fn(),
                                    getUser: () => null
                                }}>
                                <HalRouteProvider>{children}</HalRouteProvider>
                            </AuthContext.Provider>
                        </BrowserRouter>
                    </QueryClientProvider>
                ),
            });

            await waitFor(() => {
                expect(result.current.queryState).toBe('idle');
            });
            await new Promise(resolve => setTimeout(resolve, 50));
            expect(fetchSpy).not.toHaveBeenCalled();
        });

        it('should be idle on the /login route', async () => {
            const {result} = renderHook(() => useHalRoute(), {
                wrapper: ({children}: { children: React.ReactNode }) => (
                    <QueryClientProvider client={queryClient}>
                        <MemoryRouter initialEntries={['/login']}>
                            <HalRouteProvider>{children}</HalRouteProvider>
                        </MemoryRouter>
                    </QueryClientProvider>
                ),
            });

            await waitFor(() => {
                expect(result.current.queryState).toBe('idle');
            });
            expect(fetchSpy).not.toHaveBeenCalled();
        });
    });

    describe('Refetch Function', () => {
        it('should refetch data when called', async () => {
            const mockData1 = mockHalResponse({name: 'First'});
            const mockData2 = mockHalResponse({name: 'Second'});

            mockFetchResponse(mockData1);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.resourceData?.name).toBe('First');
            });

            // Update mock for next fetch
            mockFetchResponse(mockData2);

            await result.current.refetch();

            await waitFor(() => {
                expect(result.current.resourceData?.name).toBe('Second');
            });
        });

        it('should handle refetch errors', async () => {
            const mockData = mockHalResponse();
            mockFetchResponse(mockData);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.resourceData).not.toBeNull();
            });

            // Update mock to throw error
            mockFetchError(new Error('Refetch failed'));

            await result.current.refetch();

            await waitFor(() => {
                expect(result.current.error).toBeTruthy();
            });
        });
    });

    describe('Provider Behavior', () => {
        it('should cache data between hook instances with same route', async () => {
            const cachingQueryClient = new QueryClient({
                defaultOptions: {
                    queries: {retry: false}, // Remove gcTime: 0 to enable caching
                },
            });

            const createCachingWrapper = () => {
                return ({children}: { children: React.ReactNode }) => (
                    <QueryClientProvider client={cachingQueryClient}>
                        <BrowserRouter>
                            <HalRouteProvider>{children}</HalRouteProvider>
                        </BrowserRouter>
                    </QueryClientProvider>
                );
            };

            const mockData = mockHalResponse();
            mockFetchResponse(mockData);

            const {result: result1, unmount: unmount1} = renderHook(() => useHalRoute(), {
                wrapper: createCachingWrapper(),
            });

            await waitFor(() => {
                expect(result1.current.resourceData).toEqual(mockData);
            });

            expect(fetchSpy).toHaveBeenCalledTimes(1);
            unmount1();

            const {result: result2} = renderHook(() => useHalRoute(), {
                wrapper: createCachingWrapper(),
            });

            await waitFor(() => {
                expect(result2.current.resourceData).toEqual(mockData);
            });

            expect(fetchSpy).toHaveBeenCalledTimes(1);
        });

        // Note: staleTime of 5 minutes is configured but not directly tested.
        // Testing would require jest.useFakeTimers() and advancing time.
        // Caching behavior is tested in "should cache data between hook instances with same route"
    });

    describe('getResourceLink — templated link filtering', () => {
        it('returns the non-templated entry when self is an array with non-templated first', async () => {
            const mockData = mockHalResponse({
                _links: {
                    self: [
                        {href: '/api/events?page=0'},
                        {href: '/api/events{?q,registeredBy}', templated: true},
                    ],
                },
            });
            mockFetchResponse(mockData);

            const {result} = renderHook(() => useHalRoute(), {wrapper: createWrapper()});

            await waitFor(() => {
                expect(result.current.getResourceLink()).toEqual({href: '/api/events?page=0'});
            });
            expect(result.current.getResourceLink('missing')).toBeNull();
        });
    });
});

describe('HalSubresourceProvider', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
        vi.clearAllMocks();
        // Mock global fetch
        fetchSpy = vi.fn() as Mock;
        (globalThis as unknown as Record<string, unknown>).fetch = fetchSpy;
    });

    afterEach(() => {
        delete (globalThis as unknown as Record<string, unknown>).fetch;
    });

    const mockFetchResponse = (data: unknown, status = 200) => {
        fetchSpy.mockResolvedValueOnce(createMockResponse(data, status));
    };

    const mockFetchError = (error: Error) => {
        fetchSpy.mockRejectedValueOnce(error);
    };

    // Test helper component - not used in these tests
    // HalSubresourceProvider tests use the actual HalRouteProvider

    describe('Subresource Link Existence', () => {
        it('should render children when subresource link exists', async () => {
            const parentResource = mockHalResponse({
                balance: 1500,
                _links: {
                    self: {href: '/api/finances/123'},
                    owner: {href: '/api/members/456'},
                },
            });

            mockFetchResponse(parentResource);
            mockFetchResponse({firstName: 'Jan', lastName: 'Novák'});

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: ({children}: {children: React.ReactNode}) => (
                    <QueryClientProvider client={queryClient}>
                        <BrowserRouter>
                            <HalRouteProvider>
                                <HalSubresourceProvider subresourceLinkName="owner">
                                    {children}
                                </HalSubresourceProvider>
                            </HalRouteProvider>
                        </BrowserRouter>
                    </QueryClientProvider>
                ),
            });

            await waitFor(() => {
                expect(result.current.resourceData).toBeDefined();
            });
        });

        it('should handle array of links for subresource', async () => {
            const parentResource = mockHalResponse({
                balance: 1500,
                _links: {
                    self: {href: '/api/finances/123'},
                    transactions: [
                        {href: '/api/finances/123/transactions'},
                        {href: '/api/finances/123/transactions?page=2'},
                    ],
                },
            });

            mockFetchResponse(parentResource);
            mockFetchResponse({items: []});

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: ({children}: {children: React.ReactNode}) => (
                    <QueryClientProvider client={queryClient}>
                        <BrowserRouter>
                            <HalRouteProvider>
                                <HalSubresourceProvider subresourceLinkName="transactions">
                                    {children}
                                </HalSubresourceProvider>
                            </HalRouteProvider>
                        </BrowserRouter>
                    </QueryClientProvider>
                ),
            });

            await waitFor(() => {
                expect(result.current.resourceData).toBeDefined();
            });

            // Verify fetch was called with exactly the first link's href (array handling)
            expect(fetchSpy).toHaveBeenCalledWith(expect.stringContaining('/finances/123/transactions'), expect.any(Object));
            expect(fetchSpy).not.toHaveBeenCalledWith(expect.stringContaining('/finances/123/transactions?page=2'), expect.any(Object));
        });
    });

    describe('Error Handling', () => {
        const ParentState = () => {
            const {queryState} = useHalRoute();
            return <div data-testid="parentQueryState">{queryState}</div>;
        };

        it.each([
            ['the parent has no such link', mockHalResponse({_links: {self: {href: '/api/items/1'}}}), 'missing'],
            ['the parent has no _links', {balance: 1500}, 'owner'],
            ['the link name is empty', mockHalResponse({_links: {self: {href: '/api/items/1'}, owner: {href: '/api/users/1'}}}), ''],
            ['the parent resource is null', null, 'owner'],
        ])('shows the not found message when %s', async (_, parentResource, linkName) => {
            mockFetchResponse(parentResource);

            render(
                <QueryClientProvider client={queryClient}>
                    <BrowserRouter>
                        <HalRouteProvider>
                            <ParentState/>
                            <HalSubresourceProvider subresourceLinkName={linkName}>
                                <div>Child content</div>
                            </HalSubresourceProvider>
                        </HalRouteProvider>
                    </BrowserRouter>
                </QueryClientProvider>
            );

            await waitFor(() => expect(screen.getByTestId('parentQueryState')).toHaveTextContent('success'));
            expect(screen.getByText('Požadovaná položka nebyla nalezena.')).toBeInTheDocument();
            expect(screen.queryByText('Child content')).not.toBeInTheDocument();
        });
    });

    describe('Data Fetching', () => {
        it('should fetch subresource data when link exists', async () => {
            const parentResource = mockHalResponse({
                _links: {
                    self: {href: '/api/finances/123'},
                    owner: {href: '/api/members/456'},
                },
            });

            const subresourceData = mockHalResponse({
                firstName: 'Jan',
                lastName: 'Novák',
            });

            mockFetchResponse(parentResource);
            mockFetchResponse(subresourceData);

            const {result} = renderHook(() => useHalRoute(), {
                wrapper: ({children}: {children: React.ReactNode}) => (
                    <QueryClientProvider client={queryClient}>
                        <BrowserRouter>
                            <HalRouteProvider>
                                <HalSubresourceProvider subresourceLinkName="owner">
                                    {children}
                                </HalSubresourceProvider>
                            </HalRouteProvider>
                        </BrowserRouter>
                    </QueryClientProvider>
                ),
            });

            await waitFor(() => {
                expect(result.current.resourceData).toEqual(subresourceData);
            });
        });

        it('should pass loading state while fetching subresource', async () => {
            const parentResource = mockHalResponse({
                _links: {
                    self: {href: '/api/finances/123'},
                    owner: {href: '/api/members/456'},
                },
            });

            mockFetchResponse(parentResource);
            fetchSpy.mockImplementationOnce(() =>
                createDelayedMockResponse({firstName: 'Jan'}, 100),
            );

            const TestComponent = () => {
                const {queryState, isLoading} = useHalRoute();
                return (
                    <div>
                        <div data-testid="queryState">{queryState}</div>
                        <div data-testid="isLoading">{isLoading ? 'true' : 'false'}</div>
                    </div>
                );
            };

            render(
                <QueryClientProvider client={queryClient}>
                    <BrowserRouter>
                        <HalRouteProvider>
                            <HalSubresourceProvider subresourceLinkName="owner">
                                <TestComponent/>
                            </HalSubresourceProvider>
                        </HalRouteProvider>
                    </BrowserRouter>
                </QueryClientProvider>
            );

            // Wait for hook to be properly initialized within the provider
            await waitFor(() => {
                const queryState = screen.getByTestId('queryState').textContent;
                expect(['pending', 'idle', 'success']).toContain(queryState);
            });

            await waitFor(() => {
                expect(screen.getByTestId('isLoading')).toHaveTextContent('false');
            });
        });

        it('should handle fetch error for subresource', async () => {
            const parentResource = mockHalResponse({
                _links: {
                    self: {href: '/api/finances/123'},
                    owner: {href: '/api/members/456'},
                },
            });

            const error = new Error('Subresource fetch failed');

            mockFetchResponse(parentResource);
            mockFetchError(error);

            const TestComponent = () => {
                const {error: ctxError} = useHalRoute();
                return (
                    <div>
                        <div data-testid="error">{ctxError ? ctxError.message : 'no-error'}</div>
                    </div>
                );
            };

            render(
                <QueryClientProvider client={queryClient}>
                    <BrowserRouter>
                        <HalRouteProvider>
                            <HalSubresourceProvider subresourceLinkName="owner">
                                <TestComponent/>
                            </HalSubresourceProvider>
                        </HalRouteProvider>
                    </BrowserRouter>
                </QueryClientProvider>
            );

            await waitFor(() => {
                expect(screen.getByTestId('error')).not.toHaveTextContent('no-error');
            });
        });
    });
});
