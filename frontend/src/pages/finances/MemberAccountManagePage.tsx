import {type ReactElement, useCallback, useMemo, useState} from "react";
import {useUrlFilters} from "../../hooks/useUrlFilters.ts";
import {Button} from "../../components/UI";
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

    const hasDepositTemplate = !!resourceData._templates?.deposit;
    const hasChargeTemplate = !!resourceData._templates?.charge;
    const hasAnyManagerAffordance = hasDepositTemplate || hasChargeTemplate;

    const selfLink = resourceData._links?.self;
    const accountLink = selfLink && !Array.isArray(selfLink) ? (selfLink as Link) : undefined;

    return (
        <>
            <div className="flex flex-col gap-8">
                <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                    <div className="flex items-center gap-3">
                        <Banknote className="w-8 h-8 text-primary" />
                        <h1 className="text-3xl font-bold text-text-primary">{labels.finance.memberAccountPageTitle}</h1>
                    </div>

                    {hasAnyManagerAffordance && accountLink && (
                        <div className="flex flex-wrap gap-2 sm:flex-shrink-0">
                            <Button
                                variant="secondary"
                                startIcon={<Banknote className="w-4 h-4" />}
                                aria-label={labels.finance.openTransactionDialogAriaLabel}
                                onClick={() => setIsTransactionDialogOpen(true)}
                            >
                                {labels.finance.transactionDialogTitle}
                            </Button>
                        </div>
                    )}
                </div>

                <AccountSwitcher />

                <AccountOwnerHeader />

                <BalanceCard balance={resourceData.balance} />

                <div className="flex flex-col gap-4">
                    <h2 className="text-xl font-bold text-text-primary">{labels.finance.transactionHistory}</h2>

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
