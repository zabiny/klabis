import type {Key, ReactElement, ReactNode} from 'react';
import clsx from 'clsx';
import {useMediaQuery} from '../../hooks/useMediaQuery.ts';
import {TableEmpty} from '../../components/KlabisTable/TableEmpty.tsx';
import {labels} from '../../localization';

const CELL = 'border-b border-border px-3 py-2 print:border print:border-text';
const HEAD = `${CELL} text-left text-[13px] font-semibold text-text-muted print:text-text`;

export interface PrintTableRow {
    key: Key;
    /** One cell per header; the first two are the person's first and last name. */
    cells: ReactNode[];
}

interface PrintTableProps {
    headers: string[];
    rows: PrintTableRow[];
    /** Columns of each line of a list item on a small screen. */
    mobileLines: number[][];
    /** Columns whose header is repeated in the list item, as the value alone would not say what it is. */
    labelledColumns?: number[];
}

const hasContent = (value: ReactNode): boolean => value !== null && value !== undefined && value !== '';

/** A table; on a small screen a list instead, while printing always gets the table. */
export const PrintTable = ({headers, rows, mobileLines, labelledColumns = []}: PrintTableProps): ReactElement => {
    const isMobile = useMediaQuery('(max-width: 639px)');

    return (
        <>
            {isMobile && rows.length === 0 && (
                <div className="rounded-lg border border-border bg-surface shadow-sm print:hidden">
                    <TableEmpty message={labels.tables.empty}/>
                </div>
            )}
            {isMobile && rows.length > 0 && (
                <ul className="divide-y divide-border overflow-hidden rounded-lg border border-border bg-surface shadow-sm print:hidden">
                    {rows.map(row => (
                        <li key={row.key} className="px-4 py-3">
                            <div className="text-[15px] font-medium text-text">{row.cells[0]} {row.cells[1]}</div>
                            {mobileLines.map(columns => {
                                const parts = columns.filter(column => hasContent(row.cells[column]));
                                return parts.length > 0 && (
                                    <div key={columns.join()} className="num text-[13px] text-text-muted">
                                        {parts.map((column, index) => (
                                            <span key={column}>
                                                {index > 0 && ' · '}
                                                {labelledColumns.includes(column) && `${headers[column]}: `}
                                                {row.cells[column]}
                                            </span>
                                        ))}
                                    </div>
                                );
                            })}
                        </li>
                    ))}
                </ul>
            )}
            <div className={clsx(
                'overflow-x-auto rounded-lg border border-border bg-surface shadow-sm print:overflow-visible print:rounded-none print:border-0 print:shadow-none',
                isMobile && 'hidden print:block',
            )}>
                <table className="w-full border-collapse text-sm print:text-xs print:text-text">
                    <thead className="bg-surface-sunken print:bg-surface">
                        <tr>
                            {headers.map(header => <th key={header} className={HEAD}>{header}</th>)}
                        </tr>
                    </thead>
                    <tbody className="num">
                        {rows.map(row => (
                            <tr key={row.key}>
                                {row.cells.map((cell, column) => <td key={headers[column]} className={CELL}>{cell}</td>)}
                            </tr>
                        ))}
                    </tbody>
                </table>
            </div>
        </>
    );
};
