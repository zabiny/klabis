import {type ReactElement, useCallback, useMemo, useState} from "react";
import type {HalResourceLinks, ListTransactionsItemResource} from "../../api";
import {KlabisTable, TableCell} from "../KlabisTable";
import {useHalPageData} from "../../hooks/useHalPageData.ts";
import {useHalTableQuery} from "../../hooks/useHalTableQuery.ts";
import {useTableSort} from "../../hooks/useTableSort.ts";
import {labels} from "../../localization";
import {ArrowLeftRight, ArrowUpCircle, ArrowDownCircle, RotateCcw} from "lucide-react";
import type {TableCellRenderProps} from "../KlabisTable/types.ts";
import {RowActionButton} from "../UI";
import {formatDate} from "../../utils/dateUtils.ts";
import {formatMoney, parseMoney} from "../../utils/money.ts";
import {parseHalHref, serializeHalHref, toHref} from "../../api/hateoas.ts";
import {type LinkedTransaction, LinkedTransactionDialog} from "./LinkedTransactionDialog.tsx";
import {transactionTypeLabel} from "./transactionTypeLabel.ts";
import {halResource} from "../../api/halResource.ts";
import {MemberDisplay} from "../members/MemberDisplay.tsx";

type TransactionItem = ListTransactionsItemResource;

const TypeCell = ({type}: {type: string}): ReactElement => {
    if (type === 'DEPOSIT') {
        return (
            <span className="flex items-center gap-1 text-success font-medium">
                <ArrowUpCircle className="w-4 h-4" />
                {transactionTypeLabel(type)}
            </span>
        );
    }
    return (
        <span className="flex items-center gap-1 text-danger font-medium">
            <ArrowDownCircle className="w-4 h-4" />
            {transactionTypeLabel(type)}
        </span>
    );
};

export type TransactionReverseRequest = {
    reverseTarget: string;
    txId: string;
    amount: string;
    occurredAt: string;
    note: string | null;
    type: string;
};

const reversalState = (tx: TransactionItem) => ({
    isReversal: !!(tx.reversesTransactionId || tx._links?.reverses),
    isReversed: !!tx._links?.reversedBy,
});

const toReverseRequest = (tx: TransactionItem, reverseTarget: string): TransactionReverseRequest => ({
    reverseTarget,
    txId: tx.id ?? '',
    amount: tx.amount ?? '',
    occurredAt: tx.occurredAt as string,
    note: tx.note as string | null,
    type: tx.type as string,
});

const TRANSACTIONS_TABLE_ID = 'finance-transactions';

const TransactionsTableContent = ({
    selfHref,
    extraParams,
    onReverseRequest,
}: {
    selfHref: string;
    extraParams?: Record<string, string>;
    onReverseRequest?: (tx: TransactionReverseRequest) => void;
}): ReactElement => {
    const defaultSort = useMemo(() => ({by: 'occurredAt', direction: 'desc' as const}), []);
    const {sort, setSort, reset} = useTableSort(TRANSACTIONS_TABLE_ID, defaultSort);

    const link = useMemo(() => {
        const url = parseHalHref(selfHref);
        if (extraParams) {
            Object.entries(extraParams).forEach(([key, value]) => {
                url.searchParams.set(key, value);
            });
        }
        return {href: serializeHalHref(url)};
    }, [selfHref, extraParams]);

    const {items: tableData, pageMetadata, error, currentPage, setPage, rowsPerPage, setRowsPerPage} =
        useHalTableQuery<TransactionItem>(link, sort);

    const [linkedTransaction, setLinkedTransaction] = useState<LinkedTransaction | null>(null);

    const renderTypeCell = useCallback(({item: tx}: TableCellRenderProps<TransactionItem>): ReactElement => {
        return <TypeCell type={tx.type as string} />;
    }, []);

    const renderAmountCell = useCallback(({item: tx}: TableCellRenderProps<TransactionItem>): ReactElement => {
        const isNegative = !!parseMoney(tx.amount)?.amount.startsWith('-');
        const {isReversal, isReversed} = reversalState(tx);

        return (
            <span className={`num whitespace-nowrap font-semibold ${isNegative ? 'text-danger' : 'text-success'} ${(isReversal || isReversed) ? 'line-through opacity-60' : ''}`}>
                {formatMoney(tx.amount)}
            </span>
        );
    }, []);

    const renderDateCell = useCallback(({item}: TableCellRenderProps<TransactionItem>): string => {
        return formatDate(item.occurredAt as string);
    }, []);

    const renderNoteCell = useCallback(({item: tx}: TableCellRenderProps<TransactionItem>): ReactElement => {
        const {isReversal, isReversed} = reversalState(tx);

        const linkTo = (link: HalResourceLinks | undefined, label: string, title: string) => link && (
            <button
                type="button"
                className="block text-sm font-medium text-link hover:underline"
                onClick={() => setLinkedTransaction({href: toHref(link), title})}
            >
                {label}
            </button>
        );

        return (
            <div>
                <span className={`${(isReversal || isReversed) ? 'line-through opacity-60' : ''}`}>
                    {isReversal && (
                        <span className="inline-flex items-center gap-1 text-warning text-xs font-medium mr-1">
                            <ArrowLeftRight className="w-3 h-3 flex-shrink-0" />
                            {labels.finance.reversal}
                        </span>
                    )}
                    {isReversed && (
                        <span className="text-xs text-text-muted font-medium mr-1">
                            [{labels.finance.reversed}]
                        </span>
                    )}
                    {(tx.note as string | null) ?? ''}
                </span>
                {linkTo(tx._links?.reversedBy, labels.finance.navigateToReversal, labels.finance.reversalDetailTitle)}
                {linkTo(tx._links?.reverses, labels.finance.navigateToOriginal, labels.finance.originalDetailTitle)}
            </div>
        );
    }, []);

    const renderActionsCell = useCallback(({item: tx}: TableCellRenderProps<TransactionItem>): ReactElement | null => {
        if (!onReverseRequest) return null;
        const reverseTarget = halResource(tx).template('reverse')?.template.target;
        if (!reverseTarget) return null;

        return (
            <RowActionButton
                icon={RotateCcw}
                label={labels.finance.reverse}
                className="text-warning hover:text-warning"
                onClick={() => onReverseRequest(toReverseRequest(tx, reverseTarget))}
            />
        );
    }, [onReverseRequest]);

    const renderRecordedByCell = useCallback(({item: tx}: TableCellRenderProps<TransactionItem>): ReactElement => {
        return <MemberDisplay link={tx._links?.recordedBy} />;
    }, []);

    const renderMobileItem = (tx: TransactionItem): ReactElement => {
        const cell = (column: string): TableCellRenderProps<TransactionItem> => ({item: tx, column, value: undefined});

        return (
            <div className="flex flex-col gap-1">
                <div className="flex items-start justify-between gap-3 text-[15px] text-text">
                    <div className="min-w-0 [overflow-wrap:anywhere]">{renderNoteCell(cell('note'))}</div>
                    {renderAmountCell(cell('amount'))}
                </div>
                <div className="flex flex-wrap items-center gap-x-2 text-[13px] text-text-muted">
                    <span className="num">{renderDateCell(cell('occurredAt'))}</span>
                    {renderTypeCell(cell('type'))}
                    {tx._links?.recordedBy && (
                        <span>{labels.finance.recordedBy}: {renderRecordedByCell(cell('_recordedBy'))}</span>
                    )}
                </div>
                <div className="self-end empty:hidden">{renderActionsCell(cell('_actions'))}</div>
            </div>
        );
    };

    return (
        <>
            <KlabisTable<TransactionItem>
                data={tableData}
                page={pageMetadata}
                error={error}
                onSortChange={(column, direction) => {
                    setSort({by: column, direction});
                    setPage(0);
                }}
                onSortReset={reset}
                onPageChange={setPage}
                onRowsPerPageChange={setRowsPerPage}
                currentPage={currentPage}
                rowsPerPage={rowsPerPage}
                currentSort={sort}
                emptyMessage={labels.finance.noTransactions}
                renderMobileItem={renderMobileItem}
            >
                <TableCell sortable column="occurredAt" dataRender={renderDateCell}>
                    {labels.finance.date}
                </TableCell>
                <TableCell sortable column="type" dataRender={renderTypeCell}>
                    {labels.finance.type}
                </TableCell>
                <TableCell sortable column="amount" dataRender={renderAmountCell}>
                    {labels.finance.amount}
                </TableCell>
                <TableCell column="note" dataRender={renderNoteCell}>
                    {labels.finance.description}
                </TableCell>
                <TableCell column="_recordedBy" dataRender={renderRecordedByCell}>
                    {labels.finance.recordedBy}
                </TableCell>
                {onReverseRequest && (
                    <TableCell column="_actions" dataRender={renderActionsCell}>
                        {labels.tables.actions}
                    </TableCell>
                )}
            </KlabisTable>
            {linkedTransaction && (
                <LinkedTransactionDialog
                    key={linkedTransaction.href}
                    transaction={linkedTransaction}
                    onClose={() => setLinkedTransaction(null)}
                />
            )}
        </>
    );
};

export const TransactionsTable = ({
    extraParams,
    onReverseRequest,
}: {
    extraParams?: Record<string, string>;
    onReverseRequest?: (tx: TransactionReverseRequest) => void;
}): ReactElement => {
    const {getResourceLink} = useHalPageData();
    const selfLink = getResourceLink();

    if (!selfLink?.href) {
        return <div className="text-sm text-text-muted py-4">{labels.finance.noTransactions}</div>;
    }

    return <TransactionsTableContent selfHref={selfLink.href} extraParams={extraParams} onReverseRequest={onReverseRequest} />;
};
