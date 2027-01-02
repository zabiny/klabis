import React, {type PropsWithChildren} from 'react';
import {createPath, useLocation, useNavigate} from 'react-router-dom';
import type {HalResourceLinks, HalResponse, Link} from '../api';
import type {HalRouteContextValue, NavigateToResource} from './halRouteContext';
import {toRoutePath} from '../api/apiPath';
import {useAuthorizedQuery} from "../hooks/useAuthorizedFetch.ts";
import {isLink, parseHalHref, selfHref, serializeHalHref, stripHrefTemplate, toHref} from "../api/hateoas.ts";
import {halResource} from "../api/halResource.ts";
import {HalRouteContext, useHalRoute} from './halRouteContext';
import {useIsAuthReady} from '../hooks/useIsAuthReady';
import {labels} from '../localization';

interface HalRouteProviderProps {
    children: React.ReactNode;
    routeLink?: HalResourceLinks;
}

/** Where the data of the route is: the given link, otherwise the current location. */
function useHalRouteTarget(routeLink?: HalResourceLinks): {pathname: string; resourceUrl: string} {
    const location = useLocation();
    // Template variables (e.g. {?page,size}) are stripped first, they are not part of a url
    const href = routeLink && stripHrefTemplate(toHref(routeLink));
    if (!href) {
        return {pathname: location.pathname, resourceUrl: createPath(location)};
    }
    const url = parseHalHref(href);
    return {pathname: url.pathname, resourceUrl: serializeHalHref(url)};
}

/**
 * Provider component that wraps the entire app
 * Automatically fetches HAL resource data when route pathname changes
 * Uses React Query for caching, deduplication, and advanced features
 */
export const HalRouteProvider: React.FC<HalRouteProviderProps> = ({children, routeLink}) => {
    const navigate = useNavigate();
    const {pathname, resourceUrl} = useHalRouteTarget(routeLink);
    const isAuthReady = useIsAuthReady();

    // Skip HAL fetching for login route and until the user is authenticated
    const shouldFetch = isAuthReady
        && !pathname.startsWith('/login')
        && !pathname.startsWith('/auth/callback');

    // React Query hook for fetching HAL data
    // Stale Time: 5 minutes - HAL navigation data rarely changes, but re-validate on mount
    // Cache Time (gcTime): 5 minutes - keep data cached for tab switches and quick back navigation
    // Retry: 0 - don't retry; show error immediately for better UX (user can refresh if needed)
    const {
        data,
        isLoading,
        isFetching,
        dataUpdatedAt,
        error,
        refetch,
        status
    } = useAuthorizedQuery<HalResponse>(resourceUrl, {
        enabled: shouldFetch,
        staleTime: 5 * 60 * 1000,
        gcTime: 5 * 60 * 1000,
        retry: 0,
        keepPreviousDataOnSamePath: true,
    });

    // A disabled query reports 'pending' in React Query, so only the query itself can say
    // whether it has started: when it does not fetch, the route is idle, not pending.
    const queryState: HalRouteContextValue['queryState'] = shouldFetch ? status : 'idle';

    const navigateToResource: NavigateToResource = (resource, options) => {
        if (!isLink(resource) && !resource?._links?.self) {
            throw new Error('Self link not found in resource data - cannot fetch table data')
        }

        const href = isLink(resource) ? resource.href : selfHref(resource)
        if (!href) {
            throw new Error('Self link href is empty')
        }

        const targetPath = toRoutePath(href);
        navigate(targetPath, options);
    }

    const getLink = (linkName = 'self') => {
        const action = halResource(data).link(linkName);
        return action ? {href: action.href} as Link : null
    }

    const contextValue = {
        resourceData: data ?? null,
        navigateToResource,
        isLoading,
        isFetching,
        dataUpdatedAt,
        error: error instanceof Error ? error : null,
        refetch: async (options?: {cancelRefetch?: boolean}) => {
            await refetch(options);
        },
        pathname,
        queryState,
        getResourceLink: getLink
    };

    return (
        <HalRouteContext.Provider value={contextValue}>
            {children}
        </HalRouteContext.Provider>
    );
};

interface HalSubresourceProviderProps {
    subresourceLinkName: string
}

export const HalSubresourceProvider: React.FC<PropsWithChildren<HalSubresourceProviderProps>> = ({
                                                                                                     subresourceLinkName,
                                                                                                     children
                                                                                                 }) => {
    const {resourceData: parentResource} = useHalRoute();

    const subresourceLink = parentResource?._links?.[subresourceLinkName];
    if (subresourceLink) {
        return <HalRouteProvider routeLink={subresourceLink}>{children}</HalRouteProvider>;
    } else {
        return <div>{labels.errors.notFound}</div>;
    }
}
