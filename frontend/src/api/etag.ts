import {toApiHref} from './apiPath';
import type {ApiError} from './apiError';

/**
 * The ETag travels inside the loaded resource, so it survives the copies pages make of it.
 * Being an enumerable property, a new ETag also yields new data when the body did not change.
 */
interface ResourceEtag {
    value: string;
    path: string;
}

type Tagged = {_etag?: ResourceEtag};

const pathOf = (href: string): string => toApiHref(href).split(/[?#]/)[0];

export function withEtag(body: unknown, etag: string | null, url: string): unknown {
    if (!etag || typeof body !== 'object' || body === null || Array.isArray(body)) {
        return body;
    }
    return {...body, _etag: {value: etag, path: pathOf(url)}};
}

/** The If-Match of a save, only when it goes to the address the data came from. */
export function ifMatchFor(data: object, saveUrl: string): string | undefined {
    const etag = (data as Tagged)._etag;
    return etag && etag.path === pathOf(saveUrl) ? etag.value : undefined;
}

/** The save was refused because somebody else changed the data meanwhile. */
export function isOutdatedDataError(error: ApiError): boolean {
    return error.status === 412 || error.type === '/errors/concurrent-update';
}
