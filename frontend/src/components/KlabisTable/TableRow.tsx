import type {ReactNode} from 'react'
import type {ColumnDef, TableCellRenderProps} from './types'
import {cellValue} from './rowAccess'
import {labels} from '../../localization'

interface TableRowProps<T extends object> {
    item: T
    columns: ColumnDef<T>[]
    onRowClick?: (item: T) => void
}

const defaultRenderCell = (props: Pick<TableCellRenderProps, 'value'>): ReactNode => (
    <span>{String(props.value)}</span>
)

export const TableRow = <T extends object>({item, columns, onRowClick}: TableRowProps<T>) => (
    <tr
        className={`border-b border-border transition-colors ${
            onRowClick
                ? 'hover:bg-surface-base cursor-pointer'
                : ''
        }`}
        onClick={() => onRowClick?.(item)}
        onKeyDown={(e) => {
            if ((e.key === 'Enter' || e.key === ' ') && onRowClick) {
                e.preventDefault()
                onRowClick(item)
            }
        }}
        tabIndex={onRowClick ? 0 : -1}
        role={onRowClick ? 'button' : undefined}
    >
        {columns.map((col) => {
            const value = cellValue(item, col.name)
            const renderFn = col.dataRender || defaultRenderCell
            let cellContent: ReactNode
            try {
                cellContent = renderFn({item, column: col.name, value})
            } catch (renderError) {
                console.error(`Error rendering cell for column "${col.name}":`, renderError)
                cellContent = <span className="text-red-500 text-xs">{labels.ui.error}</span>
            }

            return (
                <td key={col.name} className="px-4 py-3 text-sm text-text-primary">
                    {cellContent}
                </td>
            )
        })}
    </tr>
)
