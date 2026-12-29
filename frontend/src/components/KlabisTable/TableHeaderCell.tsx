import {RotateCcw} from 'lucide-react'
import type {ColumnDef, SortState} from './types'
import {labels} from '../../localization';

interface TableHeaderCellProps<T extends object> {
    column: ColumnDef<T>
    currentSort?: SortState
    onSort: (column: string) => void
    onSortReset?: () => void
}

export const TableHeaderCell = <T extends object>({column, currentSort, onSort, onSortReset}: TableHeaderCellProps<T>) => {
    const direction = currentSort?.by === column.name ? currentSort.direction : undefined
    const ariaSort = direction ? (direction === 'asc' ? 'ascending' : 'descending') : 'none'

    return (
        <th
            className="h-10 px-3 first:pl-5 last:pr-5 text-left text-xs font-semibold uppercase tracking-wide text-text-muted whitespace-nowrap border-b border-border"
            aria-sort={column.sortable ? ariaSort : undefined}
        >
            {column.sortable ? (
                <span className="inline-flex items-center gap-1">
                    <button
                        className={`inline-flex items-center gap-1 cursor-pointer uppercase tracking-wide hover:text-text${direction ? ' text-text' : ''}`}
                        onClick={() => onSort(column.name)}
                    >
                        {column.label}
                        {direction && (
                            <span className="text-xs" aria-hidden="true">
                                {direction === 'asc' ? '↑' : '↓'}
                            </span>
                        )}
                    </button>
                    {onSortReset && direction && (
                        <button
                            className="-m-1.5 inline-flex items-center p-1.5 text-text-muted hover:text-text"
                            title={labels.tables.resetSort}
                            aria-label={labels.tables.resetSort}
                            onClick={(e) => {
                                e.stopPropagation()
                                onSortReset()
                            }}
                        >
                            <RotateCcw size={12}/>
                        </button>
                    )}
                </span>
            ) : (
                column.label
            )}
        </th>
    )
}
