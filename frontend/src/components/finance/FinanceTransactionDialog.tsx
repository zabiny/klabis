import {type ReactElement, useState} from 'react';
import {Field, Formik, useFormikContext} from 'formik';
import {Banknote, Check, CircleArrowDown, CircleArrowUp} from 'lucide-react';
import {describeError, labels} from '../../localization';
import {Alert, Button, Modal, Skeleton, TabButton} from '../UI';
import {useAuthorizedMutation, useAuthorizedQuery, type UseAuthorizedQueryOptions} from '../../hooks/useAuthorizedFetch';
import type {HalFormsTemplate, Link} from '../../api/types';
import {toHref} from '../../api/hateoas';
import type {GetAccountResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {formatMoney} from '../../utils/money';
import {MoneyInput} from '../money/MoneyInput';
import {moneyInputError, type MoneyRules} from '../money/moneyInputError';
import {ApiError} from '../../api/apiError';
import {formatPersonName, hasPersonName} from '../members/formatPersonName.ts';

export interface FinanceTransactionDialogProps {
    accountLink: Link;
    onClose: () => void;
    defaultNote?: string;
}

type TabId = 'deposit' | 'charge';

interface TransactionValues {
    amount: string | null;
    occurredAt: string;
    note: string;
}

interface ServerErrors {
    amount?: string;
    submit?: string;
}

const LAST_TAB_KEY = 'klabis.financeDialog.lastTab';

const AMOUNT_RULES: MoneyRules = {positive: true, czkOnly: true, czkOnlyMessage: labels.finance.accountInCzkOnly};

/** Balance and member are read anew on every opening and not kept afterwards. */
const FRESH_QUERY: UseAuthorizedQueryOptions<never> = {staleTime: 0, gcTime: 0, retry: false};

type MemberData = components['schemas']['MemberSummaryResponse'];

const INPUT_CLASS = 'px-3 py-2 rounded border border-border bg-surface text-sm text-text-primary focus:outline-none focus:ring-2 focus:ring-blue-500';

const validate = ({amount}: TransactionValues) => {
    const error = amount ? moneyInputError(amount, AMOUNT_RULES) : labels.validation.requiredField;
    return error ? {amount: error} : {};
};

function resolveTab(
    preferred: string | null,
    hasDeposit: boolean,
    hasCharge: boolean
): TabId {
    if (preferred === 'charge' && hasCharge) return 'charge';
    if (preferred === 'deposit' && hasDeposit) return 'deposit';
    return hasDeposit ? 'deposit' : 'charge';
}

/** Mounted only while open. */
export const FinanceTransactionDialog = ({
    accountLink,
    onClose,
    defaultNote,
}: FinanceTransactionDialogProps): ReactElement => {
    const [preferredTab, setPreferredTab] = useState(() => localStorage.getItem(LAST_TAB_KEY));

    const {data: accountData, isLoading: isAccountLoading, error: accountError} =
        useAuthorizedQuery<GetAccountResource>(accountLink.href, FRESH_QUERY);

    const accountOwnerLink = accountData?._links?.accountOwner;
    const accountOwnerHref = accountOwnerLink ? toHref(accountOwnerLink) : undefined;

    const {data: memberData, isLoading: isMemberLoading} =
        useAuthorizedQuery<MemberData>(accountOwnerHref, FRESH_QUERY);

    const depositTemplate = accountData?._templates?.deposit as HalFormsTemplate | undefined;
    const chargeTemplate = accountData?._templates?.charge as HalFormsTemplate | undefined;
    const hasDeposit = !!depositTemplate;
    const hasCharge = !!chargeTemplate;
    const hasBothTemplates = hasDeposit && hasCharge;
    const hasAnyTemplate = hasDeposit || hasCharge;
    const activeTab = resolveTab(preferredTab, hasDeposit, hasCharge);

    const {mutate: submitTransaction, isPending} = useAuthorizedMutation({method: 'POST'});

    const isLoading = isAccountLoading || isMemberLoading;
    const loadError = accountData ? null : accountError;

    const handleTabChange = (tab: TabId) => {
        setPreferredTab(tab);
        localStorage.setItem(LAST_TAB_KEY, tab);
    };

    const handleSubmit = (
        {amount, occurredAt, note}: TransactionValues,
        {setStatus}: {setStatus: (errors: ServerErrors) => void},
    ) => {
        const template = activeTab === 'deposit' ? depositTemplate : chargeTemplate;
        if (!template?.target) return;

        setStatus({});
        const data: Record<string, unknown> = {amount};
        if (occurredAt) data.occurredAt = occurredAt;
        if (note.trim()) data.note = note.trim();

        submitTransaction(
            {url: template.target, data},
            {
                onSuccess: () => {
                    onClose();
                },
                onError: (error: unknown) => {
                    const fieldErrors = error instanceof ApiError ? error.fieldErrors : {};
                    // The amount's own error is at the field; the alert is for everything else.
                    const showAlert = !fieldErrors.amount || Object.keys(fieldErrors).length > 1;
                    setStatus({amount: fieldErrors.amount, submit: showAlert ? describeError(error) : undefined});
                },
            }
        );
    };

    const memberFullName = hasPersonName(memberData) ? formatPersonName(memberData) : '';

    return (
        <Formik<TransactionValues>
            initialValues={{amount: null, occurredAt: '', note: defaultNote ?? ''}}
            validate={validate}
            onSubmit={handleSubmit}
        >
            {({values, submitForm}) => (
                <Modal
                    isOpen
                    onClose={onClose}
                    size="md"
                    closeButton={false}
                    footer={isLoading ? undefined : (
                        <>
                            <Button variant="secondary" onClick={onClose} disabled={isPending}>
                                {labels.buttons.cancel}
                            </Button>
                            {hasAnyTemplate && (
                                <CtaButton
                                    activeTab={activeTab}
                                    disabled={'amount' in validate(values) || isPending}
                                    onClick={submitForm}
                                />
                            )}
                        </>
                    )}
                >
                    {isLoading ? (
                        <DialogSkeleton />
                    ) : (
                        <>
                            <DialogHeader
                                memberName={memberFullName}
                                registrationNumber={memberData?.registrationNumber}
                                onClose={onClose}
                            />
                            {loadError ? (
                                <Alert severity="error">{describeError(loadError)}</Alert>
                            ) : (
                                <>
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
                                            <TransactionForm/>
                                        ) : (
                                            <p className="text-sm text-text-secondary">
                                                {labels.finance.noOperationAllowed}
                                            </p>
                                        )}
                                    </div>
                                </>
                            )}
                        </>
                    )}
                </Modal>
            )}
        </Formik>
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

function TransactionForm() {
    const {values, setFieldValue, status, setStatus} = useFormikContext<TransactionValues>();
    const serverErrors: ServerErrors = status ?? {};

    return (
        <div className="flex flex-col gap-4">
            <MoneyInput
                label={labels.finance.amountRequired}
                value={values.amount}
                onChange={(amount) => {
                    void setFieldValue('amount', amount);
                    setStatus({...serverErrors, amount: undefined});
                }}
                error={serverErrors.amount}
                {...AMOUNT_RULES}
            />
            <div className="flex flex-col gap-1">
                <label htmlFor="finance-occurredAt" className="text-sm font-medium text-text-primary">
                    {labels.finance.date}
                </label>
                <Field
                    id="finance-occurredAt"
                    name="occurredAt"
                    type="date"
                    className={INPUT_CLASS}
                />
            </div>
            <div className="flex flex-col gap-1">
                <label htmlFor="finance-note" className="text-sm font-medium text-text-primary">
                    {labels.finance.note}
                </label>
                <Field
                    id="finance-note"
                    name="note"
                    type="text"
                    placeholder={labels.finance.notePlaceholder}
                    className={INPUT_CLASS}
                />
            </div>
            {serverErrors.submit && (
                <Alert severity="error">{serverErrors.submit}</Alert>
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
