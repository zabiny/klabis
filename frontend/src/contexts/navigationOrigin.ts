import type {Location, NavigationType} from 'react-router-dom';

/** One position of the browser history. */
export interface PageEntry {
    path: string;
    title?: string;
    origin?: TitledPageEntry;
}

/** Only a page that announced its title can be offered as an origin. */
export type TitledPageEntry = PageEntry & {title: string};

export interface PageHistory {
    currentKey: string;
    entries: ReadonlyMap<string, PageEntry>;
}

export const EMPTY_PAGE_HISTORY: PageHistory = {currentKey: '', entries: new Map()};

/** Marks the navigation of the back link, which otherwise looks like any link to the same page. */
export const BACK_NAVIGATION_STATE = {backNavigation: true};

/** A page opened from the main menu or by the user name in the header starts a new path, even when it is already open. */
export const MENU_NAVIGATION_STATE = {menuNavigation: true};

const isTitled = (entry: PageEntry): entry is TitledPageEntry => entry.title !== undefined;

const pathnameOf = (path: string): string => path.split('?')[0];

function enteredFrom(left: PageEntry | undefined, location: Location, type: NavigationType): PageEntry {
    const path = location.pathname + location.search;
    if (location.state?.menuNavigation) {
        return {path};
    }
    if (location.state?.backNavigation) {
        return left?.origin ?? {path};
    }
    if (!left) {
        return {path};
    }
    if (pathnameOf(left.path) === location.pathname) {
        return {...left, path};
    }
    const leftIsOrigin = type !== 'REPLACE' && isTitled(left);
    return {path, origin: leftIsOrigin ? left : left.origin};
}

export function visit(history: PageHistory, location: Location, type: NavigationType): PageHistory {
    if (location.key === history.currentKey) {
        return history;
    }
    // Browser back and forward restore the position; an unknown one (after a reload) has no origin.
    const entry = type === 'POP'
        ? history.entries.get(location.key) ?? {path: location.pathname + location.search}
        : enteredFrom(history.entries.get(history.currentKey), location, type);
    return {currentKey: location.key, entries: new Map(history.entries).set(location.key, entry)};
}

export function withTitle(history: PageHistory, key: string, title: string): PageHistory {
    const entry = history.entries.get(key);
    if (!entry || entry.title === title) {
        return history;
    }
    return {...history, entries: new Map(history.entries).set(key, {...entry, title})};
}
