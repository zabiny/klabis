import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';

export type SortState = { by: string; direction: 'asc' | 'desc' };

function storageKey(tableId: string): string {
    return `klabis.table.${tableId}.sort`;
}

function parseSortString(value: string | null): SortState | null {
    if (!value) return null;
    const commaIndex = value.lastIndexOf(',');
    if (commaIndex <= 0) return null;
    const by = value.substring(0, commaIndex);
    const direction = value.substring(commaIndex + 1);
    if (!by || (direction !== 'asc' && direction !== 'desc')) return null;
    return { by, direction };
}

function readLocalStorage(tableId: string): SortState | null {
    try {
        return parseSortString(localStorage.getItem(storageKey(tableId)));
    } catch {
        return null;
    }
}

function resolveInitialSort<S extends SortState | undefined>(
    urlSortParam: string | null,
    tableId: string | undefined,
    defaultSort: S,
): SortState | S {
    if (!tableId) return defaultSort;
    return parseSortString(urlSortParam) ?? readLocalStorage(tableId) ?? defaultSort;
}

/**
 * Sort state of a table. With a `tableId` it is persisted in the URL and localStorage
 * (the URL wins); without one it lives only in the component.
 */
export function useTableSort<S extends SortState | undefined>(
    tableId: string | undefined,
    defaultSort: S,
): {
    sort: SortState | S;
    setSort: (next: SortState) => void;
    reset: () => void;
} {
    const [searchParams, setSearchParams] = useSearchParams();

    const [sort, setSortState] = useState<SortState | S>(() =>
        resolveInitialSort(searchParams.get('sort'), tableId, defaultSort),
    );
    const [previousTableId, setPreviousTableId] = useState(tableId);

    let currentSort = sort;
    if (previousTableId !== tableId) {
        currentSort = resolveInitialSort(searchParams.get('sort'), tableId, defaultSort);
        setPreviousTableId(tableId);
        setSortState(currentSort);
    }

    const setSort = (next: SortState) => {
        setSortState(next);
        if (!tableId) return;
        const sortValue = `${next.by},${next.direction}`;
        localStorage.setItem(storageKey(tableId), sortValue);
        setSearchParams(
            (prev) => {
                const next = new URLSearchParams(prev);
                next.set('sort', sortValue);
                return next;
            },
            { replace: true },
        );
    };

    const reset = () => {
        setSortState(defaultSort);
        if (!tableId) return;
        localStorage.removeItem(storageKey(tableId));
        setSearchParams(
            (prev) => {
                const next = new URLSearchParams(prev);
                next.delete('sort');
                return next;
            },
            { replace: true },
        );
    };

    return { sort: currentSort, setSort, reset };
}
