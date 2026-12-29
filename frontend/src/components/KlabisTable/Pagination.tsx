import type {ReactNode} from 'react'
import {Button} from '../UI'

interface PaginationProps {
    count: number
    page: number
    rowsPerPage: number
    onPageChange: (page: number) => void
    onRowsPerPageChange: (rowsPerPage: number) => void
    rowsPerPageOptions?: number[]
    labelRowsPerPage?: string
    labelDisplayedRows?: (paginationInfo: { from: number; to: number; count: number }) => ReactNode
    className?: string
}

/**
 * Pagination - Custom pagination control
 * Replaces MUI TablePagination with Tailwind styling
 */
export const Pagination = ({
                               count,
                               page,
                               rowsPerPage,
                               onPageChange,
                               onRowsPerPageChange,
                               rowsPerPageOptions = [5, 10, 25, 50],
                               labelRowsPerPage = 'Řádků na stránku:',
                               labelDisplayedRows,
                               className = ''
                           }: PaginationProps) => {
    const from = page * rowsPerPage + 1
    const to = Math.min((page + 1) * rowsPerPage, count)
    const totalPages = Math.ceil(count / rowsPerPage)
    const canPreviousPage = page > 0
    const canNextPage = page < totalPages - 1

    const defaultDisplayedRows = `${from}–${to} z ${count}`
    const displayedRows = labelDisplayedRows ? labelDisplayedRows({from, to, count}) : defaultDisplayedRows

    const handleRowsPerPageChange = (e: React.ChangeEvent<HTMLSelectElement>) => {
        onRowsPerPageChange(parseInt(e.target.value, 10))
    }

    return (
        <div
            className={`flex flex-wrap sm:flex-nowrap items-center justify-between gap-2 sm:gap-4 px-4 sm:px-5 py-3 border-t border-border num ${className}`}>
            {/* Displayed rows info — full width on mobile, first row */}
            <div className="text-sm text-text-muted order-first w-full text-center sm:order-none sm:w-auto sm:text-left">
                {displayedRows}
            </div>

            {/* Rows per page selector */}
            <div className="flex items-center gap-2">
                <label htmlFor="rows-per-page" className="text-sm text-text-muted hidden sm:inline">
                    {labelRowsPerPage}
                </label>
                <select
                    id="rows-per-page"
                    aria-label={labelRowsPerPage}
                    value={rowsPerPage}
                    onChange={handleRowsPerPageChange}
                    className="form-select py-1 pl-2 text-sm h-control-sm bg-surface border border-border-strong rounded-md text-text focus:outline-none focus:ring-2 focus:ring-focus-ring"
                >
                    {rowsPerPageOptions.map((option) => (
                        <option key={option} value={option}>
                            {option}
                        </option>
                    ))}
                </select>
            </div>

            {/* Navigation buttons */}
            <div className="flex items-center gap-2">
                <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => onPageChange(page - 1)}
                    disabled={!canPreviousPage}
                >
                    <span className="sm:hidden">←</span>
                    <span className="hidden sm:inline">← Předchozí</span>
                </Button>
                <span className="text-sm text-text-muted px-2 hidden sm:inline">
                    Stránka {page + 1} / {totalPages} ({count})
                </span>
                <span className="text-sm text-text-muted px-1 sm:hidden">
                    {page + 1}/{totalPages}
                </span>
                <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => onPageChange(page + 1)}
                    disabled={!canNextPage}
                >
                    <span className="sm:hidden">→</span>
                    <span className="hidden sm:inline">Další →</span>
                </Button>
            </div>
        </div>
    )
}

Pagination.displayName = 'Pagination'
