import React from "react";
import {type SortDirection} from "../../api";
import {type SortState} from "../../hooks/useTableSort";
export type {SortState};

// Cell rendering props
export interface TableCellRenderProps<T extends object = Record<string, unknown>> {
    item: T;
    column: string;
    value: unknown;
}

// Column definition component props
export interface TableCellProps<T extends object = Record<string, unknown>> {
    column: string;
    hidden?: boolean;
    sortable?: boolean;
    alwaysVisible?: boolean;
    children: React.ReactNode;
    dataRender?: (props: TableCellRenderProps<T>) => React.ReactNode;
}

// Pagination data from API
export interface TablePageData {
    size: number;
    totalElements: number;
    totalPages: number;
    number: number;
}

// Column definition extracted from children
export interface ColumnDef<T extends object = Record<string, unknown>> {
    name: string;
    label: React.ReactNode;
    hidden: boolean;
    sortable: boolean;
    alwaysVisible: boolean;
    dataRender?: (props: TableCellRenderProps<T>) => React.ReactNode;
}

// Pure UI table component props
// This is the pure presentation component with no data fetching
export interface KlabisTableProps<T extends object> {
    // Data (required - from parent)
    data: T[];
    page?: TablePageData;

    // Error state
    error?: Error | null;

    // User interaction callbacks
    onSortChange?: (column: string, direction: SortDirection) => void;
    onSortReset?: () => void;
    onPageChange?: (page: number) => void;
    onRowsPerPageChange?: (rowsPerPage: number) => void;
    onRowClick?: (item: T) => void;

    // UI configuration
    /** Content of a row on a small screen, in place of the label/value pairs of the columns. */
    renderMobileItem?: (item: T) => React.ReactNode;
    children: React.ReactNode;
    emptyMessage?: string;
    hideEmptyColumns?: boolean;
    rowsPerPageOptions?: number[];

    // Controlled state (from parent)
    rowsPerPage?: number;
    currentPage?: number;
    currentSort?: SortState;
}
