import {renderHook} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {BrowserRouter} from 'react-router-dom';
import {beforeEach, describe, expect, it} from 'vitest';
import {useHalPageData} from './useHalPageData';
import {HalRouteProvider} from '../contexts/HalRouteContext';

describe('useHalPageData', () => {
    let queryClient: QueryClient;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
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

    describe('Flat interface', () => {
        it('should return exactly the narrowed set of properties', () => {
            const {result} = renderHook(() => useHalPageData(), {wrapper: createWrapper()});

            expect(Object.keys(result.current).sort()).toEqual([
                'error', 'getResourceLink', 'isLoading', 'navigateToResource', 'queryState', 'refetch', 'resourceData',
            ]);
        });
    });
});
