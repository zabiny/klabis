import type {HalResourceLinks} from "./types.ts";
import type {Link} from "./index.ts";
import {isString} from "formik";

export const isLink = (item: unknown): item is Link => {
    return item !== undefined && item !== null && typeof item === 'object' && 'href' in item;
}

export function toHref(source: HalResourceLinks): string {
    if (Array.isArray(source)) {
        return toHref(source[0])
    } else if (isLink(source)) {
        if (!source.href) {
            throw new Error("Chybi hodnota href attributu v Link instanci (" + JSON.stringify(source) + ")")
        }
        return source.href
    } else if (isString(source)) {
        return source;
    } else {
        throw new Error("Unknown NavigationTarget: " + JSON.stringify(source, null, 2))
    }
}

export function asLinkArray(links: HalResourceLinks | undefined | null): Link[] {
    if (!links) return [];
    return Array.isArray(links) ? links : [links];
}

/**
 * Parses a HAL link href into a URL object for query-param manipulation.
 *
 * Backend HAL links may be relative (`/api/events?year=2026`) or absolute
 * (`https://host/api/events`). `new URL(relativeHref)` throws `TypeError: Invalid URL`, so a
 * base is always supplied. Pair with {@link serializeHalHref} to get an href string back.
 *
 * @param href HAL link href, relative or absolute
 * @returns URL resolved against `window.location.origin`
 */
export const parseHalHref = (href: string): URL => new URL(href, window.location.origin);

/**
 * Serializes a {@link parseHalHref} URL back to an origin-relative href (`pathname` + `search` +
 * `hash`). The Klabis fetch layer (`authorizedFetch`, `useAuthorizedQuery`) is origin-agnostic,
 * so the absolute origin is never needed and is dropped to keep hrefs readable.
 */
export const serializeHalHref = (url: URL): string => `${url.pathname}${url.search}${url.hash}`;

export const stripHrefTemplate = (href: string): string => href.replace(/\{[^}]*\}/g, '');

/**
 * Drops the URI template part of a HAL href and sets the given query params. Empty values
 * (null, undefined, false, '') are skipped so callers can pass optional filters directly.
 */
export const expandHref = (
    href: string,
    params: Record<string, string | number | boolean | null | undefined>,
): string => {
    const url = parseHalHref(stripHrefTemplate(href));
    Object.entries(params).forEach(([key, value]) => {
        if (value !== null && value !== undefined && value !== false && value !== '') {
            url.searchParams.set(key, String(value));
        }
    });
    return serializeHalHref(url);
};

export function selfHref(
    resource: {_links?: {self?: HalResourceLinks}} | null | undefined
): string | undefined {
    const self = resource?._links?.self;
    return self ? toHref(self) : undefined;
}
