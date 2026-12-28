import type {ReactNode} from 'react'
import type {ColumnDef, TableCellRenderProps} from './types'
import {cellValue} from './rowAccess'
import {rowActivationProps} from './rowActivation'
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
        className={`border-b border-border last:border-b-0 transition-colors ${
            onRowClick
                ? 'hover:bg-surface-hover cursor-pointer'
                : ''
        }`}
        {...rowActivationProps(item, onRowClick)}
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
                cellContent = <span className="text-danger text-xs">{labels.ui.error}</span>
            }

            return (
                <td key={col.name} className="h-[52px] px-3 py-2 first:pl-5 last:pr-5 align-middle text-sm text-text">
                    {cellContent}
                </td>
            )
        })}
    </tr>
)
