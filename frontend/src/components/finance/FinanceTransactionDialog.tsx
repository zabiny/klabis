import {type ReactElement, useEffect, useState} from 'react';
import {useQuery} from '@tanstack/react-query';
import {Banknote, Check, CircleArrowDown, CircleArrowUp} from 'lucide-react';
import {describeError, labels} from '../../localization';
import {Alert, Button, Modal, Skeleton, TabButton} from '../UI';
import {authorizedFetch} from '../../api/authorizedFetch';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import type {HalFormsTemplate, Link} from '../../api/types';
import type {GetAccountResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {formatMoney} from '../../utils/money';
import {MoneyInput} from '../money/MoneyInput';
import {moneyInputError, type MoneyRules} from '../money/moneyInputError';
import {ApiError} from '../../api/apiError';
import {formatPersonName, hasPersonName} from '../members/formatPersonName.ts';

export interface FinanceTransactionDialogProps {
    accountLink: Link;
    isOpen: boolean;
    onClose: () => void;
    defaultNote?: string;
}

type TabId = 'deposit' | 'charge';

const LAST_TAB_KEY = 'klabis.financeDialog.lastTab';

const AMOUNT_RULES: MoneyRules = {positive: true, czkOnly: true, czkOnlyMessage: labels.finance.accountInCzkOnly};

type AccountData = GetAccountResource;

type MemberData = components['schemas']['MemberSummaryResponse'];

function resolveInitialTab(
    storedTab: string | null,
    hasDeposit: boolean,
    hasCharge: boolean
): TabId {
    if (storedTab === 'charge' && hasCharge) return 'charge';
    if (storedTab === 'deposit' && hasDeposit) return 'deposit';
    return hasDeposit ? 'deposit' : 'charge';
}

export const FinanceTransactionDialog = ({
    accountLink,
    isOpen,
    onClose,
    defaultNote,
}: FinanceTransactionDialogProps): ReactElement | null => {

    const [activeTab, setActiveTab] = useState<TabId>('deposit');
    const [amount, setAmount] = useState<string | null>(null);
    const [amountServerError, setAmountServerError] = useState<string>();
    const [note, setNote] = useState(defaultNote ?? '');
    const [occurredAt, setOccurredAt] = useState('');
    const [submitError, setSubmitError] = useState<string | null>(null);

    const {data: accountData, isLoading: isAccountLoading} = useQuery<AccountData>({
        queryKey: ['member-account', accountLink.href],
        queryFn: async () => {
            // accountLink.href is guaranteed by the parent passing a valid account self-link
            const response = await authorizedFetch(accountLink.href!);
            return response.json();
        },
        enabled: isOpen,
        staleTime: 0,
        gcTime: 0,
        retry: false,
    });

    const accountOwnerLink = accountData?._links?.accountOwner;
    const accountOwnerHref =
        accountOwnerLink && !Array.isArray(accountOwnerLink)
            ? (accountOwnerLink as Link).href
            : undefined;

    const {data: memberData, isLoading: isMemberLoading} = useQuery<MemberData>({
        queryKey: ['member', accountOwnerHref ?? ''],
        queryFn: async () => {
            const response = await authorizedFetch(accountOwnerHref!);
            return response.json();
        },
        enabled: isOpen && !!accountOwnerHref,
        staleTime: 0,
        gcTime: 0,
        retry: false,
    });

    const depositTemplate = accountData?._templates?.deposit as HalFormsTemplate | undefined;
    const chargeTemplate = accountData?._templates?.charge as HalFormsTemplate | undefined;
    const hasDeposit = !!depositTemplate;
    const hasCharge = !!chargeTemplate;
    const hasBothTemplates = hasDeposit && hasCharge;
    const hasAnyTemplate = hasDeposit || hasCharge;

    useEffect(() => {
        if (isOpen && hasAnyTemplate) {
            const stored = localStorage.getItem(LAST_TAB_KEY);
            setActiveTab(resolveInitialTab(stored, hasDeposit, hasCharge));
        }
    }, [isOpen, hasDeposit, hasCharge, hasAnyTemplate]);

    useEffect(() => {
        if (isOpen) {
            setNote(defaultNote ?? '');
        }
    }, [isOpen, defaultNote]);

    const {mutate: submitTransaction, isPending} = useAuthorizedMutation({method: 'POST'});

    const isLoading = isAccountLoading || (!!accountOwnerHref && isMemberLoading);

    const handleTabChange = (tab: TabId) => {
        setActiveTab(tab);
        localStorage.setItem(LAST_TAB_KEY, tab);
    };

    const handleClose = () => {
        setAmount(null);
        setAmountServerError(undefined);
        setNote(defaultNote ?? '');
        setOccurredAt('');
        setSubmitError(null);
        onClose();
    };

    const handleAmountChange = (value: string | null) => {
        setAmount(value);
        setAmountServerError(undefined);
    };

    const handleSubmit = () => {
        const template = activeTab === 'deposit' ? depositTemplate : chargeTemplate;
        if (!template?.target) return;

        setSubmitError(null);
        setAmountServerError(undefined);
        const data: Record<string, unknown> = {amount};
        if (occurredAt) data.occurredAt = occurredAt;
        if (note.trim()) data.note = note.trim();

        submitTransaction(
            {url: template.target, data},
            {
                onSuccess: () => {
                    handleClose();
                },
                onError: (error: unknown) => {
                    const fieldErrors = error instanceof ApiError ? error.fieldErrors : {};
                    setAmountServerError(fieldErrors.amount);
                    // The amount's own error is at the field; the alert is for everything else.
                    if (!fieldErrors.amount || Object.keys(fieldErrors).length > 1) {
                        setSubmitError(describeError(error));
                    }
                },
            }
        );
    };

    const isSubmitDisabled = !amount || !!moneyInputError(amount, AMOUNT_RULES) || isPending || !hasAnyTemplate;

    const memberFullName = hasPersonName(memberData) ? formatPersonName(memberData) : '';

    const footer = (
        <>
            <Button variant="secondary" onClick={handleClose} disabled={isPending}>
                {labels.buttons.cancel}
            </Button>
            {hasAnyTemplate && (
                <CtaButton
                    activeTab={activeTab}
                    disabled={isSubmitDisabled}
                    onClick={handleSubmit}
                />
            )}
        </>
    );

    return (
        <Modal
            isOpen={isOpen}
            onClose={handleClose}
            size="md"
            closeButton={false}
            footer={isLoading ? undefined : footer}
        >
            {isLoading ? (
                <DialogSkeleton />
            ) : (
                <>
                    <DialogHeader
                        memberName={memberFullName}
                        registrationNumber={memberData?.registrationNumber}
                        onClose={handleClose}
                    />
                    <BalanceStrip balance={accountData?.balance}/>
                    {hasBothTemplates && (
                        <div role="tablist" className="flex border-b border-border">
                            <TabButton
                                active={activeTab === 'deposit'}
                                label={labels.finance.tabDeposit}
                                icon={<CircleArrowDown className="w-4 h-4" />}
                                onClick={() => handleTabChange('deposit')}
                            />
                            <TabButton
                                active={activeTab === 'charge'}
                                label={labels.finance.tabCharge}
                                icon={<CircleArrowUp className="w-4 h-4" />}
                                onClick={() => handleTabChange('charge')}
                            />
                        </div>
                    )}
                    <div className="pt-4">
                        {hasAnyTemplate ? (
                            <TransactionForm
                                amount={amount}
                                amountError={amountServerError}
                                note={note}
                                occurredAt={occurredAt}
                                onAmountChange={handleAmountChange}
                                onNoteChange={setNote}
                                onOccurredAtChange={setOccurredAt}
                                submitError={submitError}
                            />
                        ) : (
                            <p className="text-sm text-text-secondary">
                                {labels.finance.noOperationAllowed}
                            </p>
                        )}
                    </div>
                </>
            )}
        </Modal>
    );
};

function DialogSkeleton() {
    return (
        <div data-testid="finance-dialog-skeleton" className="py-4 flex flex-col gap-4">
            <Skeleton height="1.5rem" width="66%" />
            <Skeleton height="1rem" width="50%" />
            <Skeleton height="2.5rem" />
            <Skeleton height="2.5rem" />
        </div>
    );
}

function DialogHeader({
    memberName,
    registrationNumber,
    onClose,
}: {
    memberName: string;
    registrationNumber?: string;
    onClose: () => void;
}) {
    return (
        <div
            className="flex items-center justify-between border-b border-border -mx-6 -mt-4 px-6 py-4 mb-4 bg-surface-base rounded-t-md"
            data-testid="modal-header"
        >
            <div className="flex items-center gap-3">
                <Banknote className="w-5 h-5 text-primary" />
                <div className="flex flex-col">
                    <h2
                        id="finance-dialog-title"
                        className="text-lg font-semibold text-text-primary font-display"
                    >
                        {labels.finance.transactionDialogTitle}
                    </h2>
                    {memberName && (
                        <p className="text-sm text-text-secondary">
                            {memberName}
                            {registrationNumber && <> · {registrationNumber}</>}
                        </p>
                    )}
                </div>
            </div>
            <button
                onClick={onClose}
                className="ml-auto text-text-secondary hover:text-text-primary transition-colors"
                aria-label={labels.buttons.close}
            >
                <span className="text-2xl leading-none">×</span>
            </button>
        </div>
    );
}

function BalanceStrip({balance}: {balance?: string}) {
    return (
        <div className="-mx-6 px-6 py-3 bg-surface-raised border-b border-border mb-4">
            <div className="flex items-center justify-between">
                <span className="text-sm text-text-secondary">{labels.finance.balance}</span>
                <span className="text-lg font-semibold text-text-primary">
                    {formatMoney(balance)}
                </span>
            </div>
        </div>
    );
}

function TransactionForm({
    amount,
    amountError,
    note,
    occurredAt,
    onAmountChange,
    onNoteChange,
    onOccurredAtChange,
    submitError,
}: {
    amount: string | null;
    amountError?: string;
    note: string;
    occurredAt: string;
    onAmountChange: (v: string | null) => void;
    onNoteChange: (v: string) => void;
    onOccurredAtChange: (v: string) => void;
    submitError: string | null;
}) {
    return (
        <div className="flex flex-col gap-4">
            <MoneyInput
                label={labels.finance.amountRequired}
                value={amount}
                onChange={onAmountChange}
                error={amountError}
                {...AMOUNT_RULES}
            />
            <div className="flex flex-col gap-1">
                <label htmlFor="finance-occurredAt" className="text-sm font-medium text-text-primary">
                    {labels.finance.date}
                </label>
                <input
                    id="finance-occurredAt"
                    type="date"
                    value={occurredAt}
                    onChange={(e) => onOccurredAtChange(e.target.value)}
                    className="px-3 py-2 rounded border border-border bg-surface text-sm text-text-primary focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
            </div>
            <div className="flex flex-col gap-1">
                <label htmlFor="finance-note" className="text-sm font-medium text-text-primary">
                    {labels.finance.note}
                </label>
                <input
                    id="finance-note"
                    type="text"
                    value={note}
                    onChange={(e) => onNoteChange(e.target.value)}
                    placeholder={labels.finance.notePlaceholder}
                    className="px-3 py-2 rounded border border-border bg-surface text-sm text-text-primary focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
            </div>
            {submitError && (
                <Alert severity="error">{submitError}</Alert>
            )}
        </div>
    );
}

function CtaButton({
    activeTab,
    disabled,
    onClick,
}: {
    activeTab: TabId;
    disabled: boolean;
    onClick: () => void;
}) {
    const isDeposit = activeTab === 'deposit';
    const label = isDeposit ? labels.finance.tabDeposit : labels.finance.tabCharge;
    const colorClass = isDeposit ? 'bg-emerald-600 hover:bg-emerald-700' : 'bg-red-600 hover:bg-red-700';

    return (
        <Button
            variant="primary"
            className={colorClass}
            startIcon={<Check className="w-4 h-4" />}
            disabled={disabled}
            onClick={onClick}
        >
            {label}
        </Button>
    );
}
