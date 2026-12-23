import {labels} from '../../localization'
import type {ReactElement, ReactNode} from 'react'
import React, {isValidElement, useEffect, useRef, useState} from 'react'
import type {ColumnDef, KlabisTableProps, TableCellProps} from './types'
import {Pagination} from './Pagination'
import {CardView} from './CardView'
import type {SortDirection} from '../../api'
import {ErrorDisplay} from '../UI'
import {useMediaQuery} from '../../hooks/useMediaQuery'
import {cellValue, rowKey} from './rowAccess'
import {TableHeaderCell} from './TableHeaderCell'
import {TableRow} from './TableRow'

// Extract column definitions from children (TableCell components)
const extractColumns = <T extends object>(children: ReactNode): ColumnDef<T>[] => {
    const columns: ColumnDef<T>[] = []

    React.Children.forEach(children, (child) => {
        if (isValidElement(child)) {
            const props = child.props as Partial<TableCellProps<T>>
            if (props.column) {
                columns.push({
                    name: props.column,
                    label: props.children,
                    hidden: props.hidden || false,
                    sortable: props.sortable || false,
                    alwaysVisible: props.alwaysVisible || false,
                    dataRender: props.dataRender
                })
            }
        }
    })

    return columns
}

// Add rowsPerPage to options if it's not already there
const ensurePageSizeInOptions = (pageSize: number, options: number[]): number[] => {
    if (options.includes(pageSize)) {
        return options
    }
    return [...options, pageSize].sort((a, b) => a - b)
}

const noop = () => {}

/**
 * Pure UI table component
 *
 * This is a presentation-only component that renders table UI.
 * All state management (pagination, sorting, data fetching) is handled by parent components.
 *
 * @example
 * // Basic usage with controlled state
 * function MyTable() {
 *   const [page, setPage] = useState(0);
 *   const [sort, setSort] = useState<SortState | undefined>();
 *
 *   return (
 *     <KlabisTable
 *       data={tableData}
 *       page={pageInfo}
 *       currentPage={page}
 *       onPageChange={setPage}
 *       onSortChange={(col, dir) => setSort({ by: col, direction: dir })}
 *       currentSort={sort}
 *     >
 *       <TableCell column="name" sortable>Name</TableCell>
 *       <TableCell column="email">Email</TableCell>
 *     </KlabisTable>
 *   );
 * }
 */
export const KlabisTable = <T extends object>({
                                                                   data,
                                                                   page,
                                                                   error,
                                                                   onSortChange,
                                                                   onSortReset,
                                                                   onPageChange = noop,
                                                                   onRowsPerPageChange = noop,
                                                                   onRowClick,
                                                                   children,
                                                                   emptyMessage = labels.tables.empty,
                                                                   rowsPerPageOptions = [5, 10, 25, 50],
                                                                   rowsPerPage = 10,
                                                                   currentPage = 0,
                                                                   currentSort,
                                                                   hideEmptyColumns = false
                                                               }: KlabisTableProps<T>): ReactElement => {
    const isMobile = useMediaQuery('(max-width: 639px)')
    const scrollRef = useRef<HTMLDivElement>(null)
    const [canScrollRight, setCanScrollRight] = useState(false)

    const columns = extractColumns<T>(children)
    const visibleColumns = columns.filter(col => !col.hidden)
    const rows = data || []

    // Filter out columns where all values are empty.
    const effectiveColumns = !hideEmptyColumns || !rows.length
        ? visibleColumns
        : visibleColumns.filter(col => {
            if (col.name.startsWith('_')) return true
            if (col.alwaysVisible) return true
            return rows.some(row => {
                const val = cellValue(row, col.name)
                return val !== null && val !== undefined && val !== ''
            })
        })

    // Handle sort change
    const handleSort = (column: string) => {
        if (!onSortChange) return

        // Determine new sort direction
        let newDirection: SortDirection = 'asc'
        if (currentSort?.by === column && currentSort.direction === 'asc') {
            newDirection = 'desc'
        }

        onSortChange(column, newDirection)
    }

    // Scroll shadow detection
    useEffect(() => {
        if (isMobile) return
        const el = scrollRef.current
        if (!el) return

        const updateScrollShadow = () =>
            setCanScrollRight(el.scrollWidth > el.clientWidth && el.scrollLeft + el.clientWidth < el.scrollWidth - 1)

        updateScrollShadow()
        el.addEventListener('scroll', updateScrollShadow)
        const observer = new ResizeObserver(updateScrollShadow)
        observer.observe(el)

        return () => {
            el.removeEventListener('scroll', updateScrollShadow)
            observer.disconnect()
        }
    }, [isMobile])

    // Render error state if present
    if (error) {
        return <ErrorDisplay error={error} title={labels.errors.loadDataFailed}/>
    }

    return (
        <div className="shadow-md rounded-md overflow-hidden border border-border bg-surface-raised">
            {isMobile ? (
                <CardView
                    data={rows}
                    columns={effectiveColumns}
                    onRowClick={onRowClick}
                    emptyMessage={emptyMessage}
                />
            ) : (
                <div className="relative">
                    <div className="overflow-x-auto" ref={scrollRef}>
                        <table className="w-full" aria-label={labels.tables.caption}>
                            <thead>
                            <tr className="bg-surface-base border-b border-border">
                                {effectiveColumns.map((col) => (
                                    <TableHeaderCell
                                        key={col.name}
                                        column={col}
                                        currentSort={currentSort}
                                        onSort={handleSort}
                                        onSortReset={onSortReset}
                                    />
                                ))}
                            </tr>
                            </thead>

                            <tbody>
                            {rows.length === 0 ? (
                                <tr>
                                    <td
                                        colSpan={effectiveColumns.length}
                                        className="px-4 py-8 text-center text-sm text-text-secondary"
                                    >
                                        {emptyMessage}
                                    </td>
                                </tr>
                            ) : (
                                rows.map((item, rowIndex) => (
                                    <TableRow
                                        key={rowKey(item, rowIndex, 'row')}
                                        item={item}
                                        columns={effectiveColumns}
                                        onRowClick={onRowClick}
                                    />
                                ))
                            )}
                            </tbody>
                        </table>
                    </div>
                    {canScrollRight && (
                        <div
                            className="absolute top-0 right-0 bottom-0 w-8 pointer-events-none"
                            style={{background: 'linear-gradient(to left, var(--color-bg-elevated), transparent)'}}
                        />
                    )}
                </div>
            )}

            {/* Pagination */}
            {page && (
                <Pagination
                    count={page.totalElements}
                    page={currentPage}
                    rowsPerPage={rowsPerPage}
                    onPageChange={onPageChange}
                    onRowsPerPageChange={onRowsPerPageChange}
                    rowsPerPageOptions={ensurePageSizeInOptions(rowsPerPage, rowsPerPageOptions)}
                />
            )}
        </div>
    )
}
