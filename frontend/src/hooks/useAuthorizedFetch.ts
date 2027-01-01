import type {UseMutationResult, UseQueryOptions, UseQueryResult} from '@tanstack/react-query';
import {type QueryClient, type QueryKey, skipToken, useMutation, useQuery, useQueryClient} from '@tanstack/react-query';
import {authorizedFetch} from '../api/authorizedFetch';
import {toApiHref} from '../api/apiPath';
import {ApiError} from '../api/apiError';
import {isOutdatedDataError, withEtag} from '../api/etag';

/**
 * Options for useAuthorizedQuery hook
 */
export interface UseAuthorizedQueryOptions<T = unknown> {
    /**
     * Custom headers to include in the request
     */
    headers?: Record<string, string>;

    /**
     * Whether to enable this query (default: true)
     */
    enabled?: boolean;

    /**
     * Time in milliseconds until cached data is considered stale (default: 0)
     */
    staleTime?: number;

    /**
     * Refetch from the server every N milliseconds, regardless of staleTime (default: no polling)
     */
    refetchInterval?: UseQueryOptions<unknown, ApiError>['refetchInterval'];

    gcTime?: number,

    retry?: number | boolean,

    /**
     * Keep showing the data of the previous url while a new url of the same path loads
     */
    keepPreviousDataOnSamePath?: boolean,

    /**
     * Transform function to process fetched data
     */
    select?: (data: unknown) => T;
}

const AUTHORIZED_QUERY_KEY = ['authorized'] as const;
const NO_URL_KEY = '__no-url__';

const pathOfKey = (queryKey: QueryKey): string => String(queryKey[1]).split(/[?#]/)[0];

// Must return a new function per call: TanStack reuses the previous placeholder for an identical
// function, which would leak another path's data after navigating while a request is pending.
function keepDataOfSamePath(queryKey: QueryKey) {
    return <T>(previousData: T | undefined, previousQuery: {queryKey: QueryKey} | undefined): T | undefined =>
        previousQuery && pathOfKey(previousQuery.queryKey) === pathOfKey(queryKey) ? previousData : undefined;
}

/**
 * Marks every authorized query stale and refetches the active ones.
 * Use it after a mutation done outside useAuthorizedMutation.
 */
export function invalidateAuthorizedQueries(queryClient: QueryClient): Promise<void> {
    return queryClient.invalidateQueries({queryKey: AUTHORIZED_QUERY_KEY});
}

/**
 * Hook to fetch data using authorizedFetch with React Query
 *
 * Automatically handles:
 * - Authorization headers (via authorizedFetch)
 * - Loading/error states
 * - Caching and deduplication
 * - JSON parsing
 * - Keeping the ETag of the response with the data (see api/etag)
 *
 * @param url - The URL to fetch; undefined means there is nothing to fetch
 * @param options - Configuration options
 * @returns Query result with data, loading state, and error
 *
 * @example
 * const { data, isLoading, error } = useAuthorizedQuery('/api/members', {
 *   staleTime: 5 * 60 * 1000,
 * });
 */
export function useAuthorizedQuery<T = unknown>(
    url: string | undefined,
    options?: UseAuthorizedQueryOptions<T>
): UseQueryResult<T | undefined, ApiError> {
    // TODO: find way how to put there actual type from OpenApi generated schemas. Check useKlabisQuery (url: Path<API> => Result<API>?)

    const queryKey = [...AUTHORIZED_QUERY_KEY, url === undefined ? NO_URL_KEY : toApiHref(url)];

    return useQuery<unknown, ApiError, T | undefined>({
        queryKey,
        queryFn: url === undefined
            ? skipToken
            : async () => {
                const response = await authorizedFetch(
                    url,
                    options?.headers ? {headers: options.headers} : {},
                    true
                );
                return withEtag(await response.json(), response.headers.get('ETag'), url);
            },
        select: options?.select,
        placeholderData: options?.keepPreviousDataOnSamePath ? keepDataOfSamePath(queryKey) : undefined,
        gcTime: options?.gcTime,
        ...(options?.retry !== undefined && {retry: options.retry}),
        enabled: options?.enabled !== false,
        staleTime: options?.staleTime ?? 0,
        refetchInterval: options?.refetchInterval,
    });
}

/**
 * Result shape returned by the mutation function — carries both the parsed body and
 * the raw Location response header so callers can navigate to newly-created resources.
 */
export interface MutationResult {
    data: unknown;
    location: string | null;
}

/**
 * Options for useAuthorizedMutation hook
 */
export interface UseAuthorizedMutationOptions {
    /**
     * HTTP method for the mutation (POST, PUT, DELETE, etc.)
     */
    method: string;
    /**
     * Called once for each successful request, also when the calling component has unmounted by then
     * (per-call mutate callbacks are skipped in that case). Runs before those callbacks.
     */
    onResponse?: (result: MutationResult) => void;
    /**
     * Takes over the reload after the server refused an outdated change. Default: reload at once.
     */
    onOutdatedData?: () => void;
}

/**
 * Variables for useAuthorizedMutation mutation function
 */
export interface UseAuthorizedMutationVariables {
    /**
     * The URL to mutate
     */
    url: string;

    /**
     * Data to send in request body (optional)
     */
    data?: unknown;

    /**
     * ETag of the data being changed, sent in the If-Match header (optional)
     */
    ifMatch?: string;
}

/**
 * Hook to mutate data using authorizedFetch with React Query
 *
 * Automatically handles:
 * - Authorization headers (via authorizedFetch)
 * - Loading/error states
 * - Request serialization (JSON by default)
 * - Reloading of the authorized queries when the server refuses an outdated change (see onOutdatedData)
 * - Refetching of active authorized queries after a successful response. The refetch is
 *   started but not awaited: the per-call onSuccess runs while it is in flight, so it can
 *   navigate away or close a dialog before a refetch that finds the resource gone (404/403)
 *   swaps the screen for an error page. It lives in the hook, not in the per-call callbacks,
 *   because those are skipped once the calling component has unmounted.
 *
 * @param options - Configuration options
 * @returns Mutation result with mutate function and state
 *
 * @example
 * const { mutate, isPending } = useAuthorizedMutation({method: 'POST'});
 *
 * mutate(
 *   { url: '/api/members', data: { name: 'John' } },
 *   { onSuccess: (result) => console.log('Success', result), onError: (error) => console.error(error) },
 * );
 */
export function useAuthorizedMutation(
    options: UseAuthorizedMutationOptions
): UseMutationResult<MutationResult, ApiError, UseAuthorizedMutationVariables> {
    const queryClient = useQueryClient();

    return useMutation<MutationResult, ApiError, UseAuthorizedMutationVariables>({
        mutationFn: async ({url, data, ifMatch}: UseAuthorizedMutationVariables): Promise<MutationResult> => {
            const headers: Record<string, string> = {
                'Content-Type': 'application/json',
                ...(ifMatch !== undefined && {'If-Match': ifMatch}),
            };

            const fetchOptions: RequestInit = {
                method: options.method,
                headers,
            };

            if (data !== undefined) {
                fetchOptions.body = JSON.stringify(data);
            }

            let response: Response;
            try {
                response = await authorizedFetch(url, fetchOptions, true);
            } catch (error) {
                if (error instanceof ApiError && isOutdatedDataError(error)) {
                    if (options.onOutdatedData) {
                        options.onOutdatedData();
                    } else {
                        void invalidateAuthorizedQueries(queryClient).catch(() => undefined);
                    }
                }
                throw error;
            }

            const location = response.headers.get('Location');

            let parsedData: unknown = null;
            try {
                parsedData = await response.json();
            } catch {
                // No JSON body — leave as null
            }

            void invalidateAuthorizedQueries(queryClient).catch(() => undefined);

            const result = {data: parsedData, location};
            // The request is already saved; a failing callback must not report it as failed.
            try {
                options.onResponse?.(result);
            } catch (error) {
                console.error('onResponse callback failed after a successful request:', error);
            }
            return result;
        },
    });
}
