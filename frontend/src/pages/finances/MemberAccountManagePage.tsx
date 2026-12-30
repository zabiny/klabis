import {type ReactElement, useCallback, useMemo, useState} from "react";
import {useUrlFilters} from "../../hooks/useUrlFilters.ts";
import {Button, PageHeader} from "../../components/UI";
import {labels} from "../../localization";
import {HalSubresourceProvider} from "../../contexts/HalRouteContext.tsx";
import {TransactionsTable, type TransactionReverseRequest} from "../../components/finance/TransactionsTable.tsx";
import {BalanceCard} from "../../components/finance/BalanceCard.tsx";
import {TransactionFilterBar} from "./TransactionFilterBar.tsx";
import {ReverseConfirmModal} from "./ReverseConfirmModal.tsx";
import {Banknote} from "lucide-react";
import {FinanceTransactionDialog} from "../../components/finance/FinanceTransactionDialog.tsx";
import type {Link} from "../../api/types.ts";
import type {GetAccountResource} from "../../api";
import {AccountOwnerHeader} from "./AccountOwnerHeader.tsx";
import {AccountSwitcher} from "./AccountSwitcher.tsx";
import {HalPageGate} from "../HalPageGate.tsx";
import {halResource} from "../../api/halResource";
import {usePageTitle} from '../../hooks/usePageTitle.ts';

/**
 * Account page for finance managers viewing any member's account.
 * Renders deposit and charge buttons driven by HAL+FORMS templates —
 * buttons are hidden automatically when templates are absent in the HAL response
 * (e.g. when a member views their own account without FINANCE:MANAGE authority).
 *
 * Reverse action per transaction row is driven by the transaction's reverse
 * HAL affordance, which the backend exposes only on reversible transactions.
 */
const TRANSACTION_FILTERS = {
    type: {type: 'string'},
    occurredAtFrom: {type: 'string'},
    occurredAtTo: {type: 'string'},
} as const;

const MemberAccountManageContent = ({resourceData}: {resourceData: GetAccountResource}): ReactElement => {
    usePageTitle(labels.finance.memberAccountPageTitle);
    const {values, setValues} = useUrlFilters(TRANSACTION_FILTERS);
    const extraParams = useMemo(
        () => Object.fromEntries(Object.entries(values).filter(([, value]) => value !== '')),
        [values],
    );
    const [reverseTarget, setReverseTarget] = useState<TransactionReverseRequest | null>(null);
    const [isTransactionDialogOpen, setIsTransactionDialogOpen] = useState(false);

    const handleReverseRequest = useCallback((tx: TransactionReverseRequest) => {
        setReverseTarget(tx);
    }, []);

    const actions = halResource(resourceData);
    const hasAnyManagerAffordance = actions.template('deposit') !== undefined || actions.template('charge') !== undefined;

    const selfLink = resourceData._links?.self;
    const accountLink = selfLink && !Array.isArray(selfLink) ? (selfLink as Link) : undefined;

    return (
        <>
            <div className="flex flex-col gap-4">
                <PageHeader
                    title={labels.finance.memberAccountPageTitle}
                    actions={hasAnyManagerAffordance && accountLink && (
                        <Button
                            variant="primary"
                            startIcon={<Banknote className="w-4 h-4" />}
                            aria-label={labels.finance.openTransactionDialogAriaLabel}
                            onClick={() => setIsTransactionDialogOpen(true)}
                        >
                            {labels.finance.transactionDialogTitle}
                        </Button>
                    )}
                />

                <AccountSwitcher />

                <AccountOwnerHeader />

                <BalanceCard balance={resourceData.balance} />

                <div className="flex flex-col gap-4">
                    <h2 className="text-lg font-semibold text-text">{labels.finance.transactionHistory}</h2>

                    <TransactionFilterBar
                        value={{type: values.type, dateFrom: values.occurredAtFrom, dateTo: values.occurredAtTo}}
                        onChange={(next) => setValues({
                            type: next.type,
                            occurredAtFrom: next.dateFrom,
                            occurredAtTo: next.dateTo,
                        })}
                    />

                    <HalSubresourceProvider subresourceLinkName="transactions">
                        <TransactionsTable
                            extraParams={extraParams}
                            onReverseRequest={hasAnyManagerAffordance ? handleReverseRequest : undefined}
                        />
                    </HalSubresourceProvider>
                </div>
            </div>

            {reverseTarget && (
                <ReverseConfirmModal
                    key={reverseTarget.txId}
                    transaction={reverseTarget}
                    onClose={() => setReverseTarget(null)}
                />
            )}

            {isTransactionDialogOpen && accountLink && (
                <FinanceTransactionDialog
                    key={accountLink.href}
                    accountLink={accountLink}
                    onClose={() => setIsTransactionDialogOpen(false)}
                />
            )}
        </>
    );
};

export const MemberAccountManagePage = (): ReactElement => (
    <HalPageGate<GetAccountResource>>
        {(resourceData) => <MemberAccountManageContent resourceData={resourceData}/>}
    </HalPageGate>
);
