/**
 * Data loading wrapper for KlabisTable using React Query
 *
 * Handles fetching data from a HAL Link, managing pagination and sorting state,
 * building query parameters, and passing everything to the pure UI component.
 */

import type {ReactElement} from 'react'
import type {SortDirection} from '../../api'
import {useHalTableQuery} from '../../hooks/useHalTableQuery'
import {useTableSort, type SortState} from '../../hooks/useTableSort'
import {KlabisTable} from './KlabisTable'

/**
 * HAL Link object from API responses
 */
export interface Link {
    href: string
}

/**
 * Props for KlabisTableWithQuery component
 */
export interface KlabisTableWithQueryProps<T extends object = Record<string, unknown>> {
    // Data source (HAL Link)
    link: Link

    // UI props (passed through to KlabisTable)
    onRowClick?: (item: T) => void
    defaultOrderBy?: string
    defaultOrderDirection?: SortDirection
    emptyMessage?: string
    hideEmptyColumns?: boolean

    /** Content of a row on a small screen */
    renderMobileItem?: (item: T) => React.ReactNode
    rowsPerPageOptions?: number[]
    defaultRowsPerPage?: number

    /** Stable identifier for this table — enables sort persistence in localStorage */
    tableId?: string

    // Column definitions (TableCell components)
    children: React.ReactNode
}

/**
 * Data loading wrapper for KlabisTable
 *
 * When `tableId` and `defaultOrderBy` are both provided, sort preference is persisted
 * to localStorage (key: `klabis.table.<tableId>.sort`). URL sort param always wins.
 *
 * Without `tableId`, behaves exactly as before — sort state is local only.
 *
 * @example
 * // With persistence
 * <KlabisTableWithQuery
 *   tableId="members"
 *   link={{href: '/api/members'}}
 *   defaultOrderBy="lastName"
 *   defaultOrderDirection="asc"
 * >
 *   <TableCell column="lastName" sortable>Příjmení</TableCell>
 * </KlabisTableWithQuery>
 */
export function KlabisTableWithQuery<T extends object = Record<string, unknown>>({
    link,
    tableId,
    defaultOrderBy,
    defaultOrderDirection = 'asc',
    defaultRowsPerPage = 10,
    children,
    ...tableProps
}: KlabisTableWithQueryProps<T>): ReactElement {
    const persistedTableId = defaultOrderBy ? tableId : undefined
    const {sort, setSort, reset} = useTableSort<SortState | undefined>(
        persistedTableId,
        defaultOrderBy ? {by: defaultOrderBy, direction: defaultOrderDirection} : undefined,
    )
    const {items, pageMetadata, error, currentPage, setPage, rowsPerPage, setRowsPerPage} =
        useHalTableQuery<T>(link, sort, defaultRowsPerPage)

    const handleSortChange = (column: string, direction: SortDirection) => {
        setSort({by: column, direction})
        setPage(0)
    }

    return (
        <KlabisTable<T>
            {...tableProps}
            data={items}
            page={pageMetadata}
            error={error}
            onSortChange={handleSortChange}
            onSortReset={persistedTableId ? reset : undefined}
            onPageChange={setPage}
            onRowsPerPageChange={setRowsPerPage}
            currentPage={currentPage}
            rowsPerPage={rowsPerPage}
            currentSort={sort}
        >
            {children}
        </KlabisTable>
    )
}
