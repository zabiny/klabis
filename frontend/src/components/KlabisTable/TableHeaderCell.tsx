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
            className="px-4 py-3 text-left text-sm font-semibold text-text-primary"
            aria-sort={column.sortable ? ariaSort : undefined}
        >
            {column.sortable ? (
                <span className="inline-flex items-center gap-1">
                    <button
                        className="inline-flex items-center gap-2 cursor-pointer hover:text-text-secondary"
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
                            className="inline-flex items-center text-text-secondary hover:text-text-primary"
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
