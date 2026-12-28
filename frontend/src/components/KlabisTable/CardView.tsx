import type {ReactNode} from 'react'
import type {ColumnDef, TableCellRenderProps} from './types'
import {cellValue, rowKey} from './rowAccess'
import {rowActivationProps} from './rowActivation'
import {ChevronRight} from 'lucide-react'
import {TableEmpty} from './TableEmpty'
import {labels} from '../../localization'

interface CardViewProps<T extends object> {
    data: T[]
    columns: ColumnDef<T>[]
    onRowClick?: (item: T) => void
    emptyMessage: string
    renderItem?: (item: T) => ReactNode
}

const defaultRenderCell = (props: Pick<TableCellRenderProps, 'value'>): ReactNode => (
    <span>{String(props.value ?? '')}</span>
)

export const CardView = <T extends object>({
    data,
    columns,
    onRowClick,
    emptyMessage,
    renderItem,
}: CardViewProps<T>) => {
    // Filter out action columns (prefixed with _) on mobile
    const dataColumns = columns.filter(col => !col.name.startsWith('_'))

    if (data.length === 0) {
        return <TableEmpty message={emptyMessage}/>
    }

    return (
        <div className="flex flex-col divide-y divide-border">
            {data.map((item, rowIndex) => {
                return (
                <div
                    key={rowKey(item, rowIndex, 'card')}
                    className={`flex items-center gap-3 min-h-14 px-4 py-3 transition-colors ${
                        onRowClick ? 'cursor-pointer hover:bg-surface-hover active:bg-surface-hover' : ''
                    }`}
                    {...rowActivationProps(item, onRowClick)}
                    role={onRowClick ? 'button' : undefined}
                >
                    <div className="flex-1 min-w-0">
                    {renderItem ? renderItem(item) : dataColumns.map((col, columnIndex) => {
                        const value = cellValue(item, col.name)
                        const renderFn = col.dataRender || defaultRenderCell
                        let cellContent: ReactNode
                        try {
                            cellContent = renderFn({item, column: col.name, value})
                        } catch {
                            cellContent = <span className="text-danger text-xs">{labels.ui.error}</span>
                        }

                        return (
                            <div key={col.name} className="flex items-baseline justify-between py-0.5">
                                <span className="text-[13px] text-text-muted shrink-0 mr-3">{col.label}</span>
                                <span className={`text-right text-text ${columnIndex === 0 ? 'text-[15px] font-medium' : 'text-sm'}`}>{cellContent}</span>
                            </div>
                        )
                    })}
                    </div>
                    {onRowClick && !renderItem && <ChevronRight className="w-[18px] h-[18px] flex-none text-text-muted" aria-hidden="true"/>}
                </div>
                )
            })}
        </div>
    )
}
