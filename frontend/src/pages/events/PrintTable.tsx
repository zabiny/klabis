import type {Key, ReactElement, ReactNode} from 'react';

const CELL = 'border border-border px-3 py-2 print:border-black';
const HEAD = `${CELL} text-left font-semibold`;

export interface PrintTableRow {
    key: Key;
    cells: ReactNode[];
}

export const PrintTable = ({headers, rows}: { headers: string[]; rows: PrintTableRow[] }): ReactElement => (
    <div className="overflow-x-auto">
        <table className="w-full border-collapse text-sm print:text-xs print:text-black">
            <thead>
                <tr className="bg-bg-secondary print:bg-white print:border-b-2 print:border-black">
                    {headers.map(header => <th key={header} className={HEAD}>{header}</th>)}
                </tr>
            </thead>
            <tbody>
                {rows.map(row => (
                    <tr key={row.key} className="even:bg-bg-secondary print:even:bg-white print:border-b print:border-black">
                        {row.cells.map((cell, column) => <td key={headers[column]} className={CELL}>{cell}</td>)}
                    </tr>
                ))}
            </tbody>
        </table>
    </div>
);
