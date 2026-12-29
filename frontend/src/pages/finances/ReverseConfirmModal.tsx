import {type ReactElement, useState} from 'react';
import {Alert, Button, Modal} from '../../components/UI';
import {TextField} from '../../components/UI/forms';
import {describeError, labels, savedMessage} from '../../localization';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch.ts';
import {useToast} from '../../contexts/toastContext';
import type {TransactionReverseRequest} from '../../components/finance/TransactionsTable.tsx';
import {formatDate} from '../../utils/dateUtils.ts';
import {formatMoney} from '../../utils/money.ts';
import {transactionTypeLabel} from '../../components/finance/transactionTypeLabel.ts';

interface ReverseConfirmModalProps {
    transaction: TransactionReverseRequest;
    onClose: () => void;
}

function toPathname(href: string): string {
    try {
        return new URL(href).pathname;
    } catch {
        return href;
    }
}

/**
 * Mounted only while a reversal is being confirmed.
 * Confirmation modal for reversing a finance transaction.
 * POSTs to the transaction's `reverse` HAL affordance target with optional note and occurredAt.
 * Bypasses the overdraft limit by design (backend rule).
 */
export const ReverseConfirmModal = ({transaction, onClose}: ReverseConfirmModalProps): ReactElement => {
    const [note, setNote] = useState('');
    const [occurredAt, setOccurredAt] = useState('');
    const [submitError, setSubmitError] = useState<string | null>(null);

    const {addToast} = useToast();

    const {mutate: submitReverse, isPending} = useAuthorizedMutation({
        method: 'POST',
        // Not a mutate() callback: those are dropped once the modal is closed, and the success must still be announced.
        onResponse: () => addToast(savedMessage({title: labels.finance.reversal}), 'success'),
    });

    const handleConfirm = () => {
        setSubmitError(null);

        const url = toPathname(transaction.reverseTarget);
        const data: Record<string, unknown> = {};
        if (note.trim()) data.note = note.trim();
        if (occurredAt) data.occurredAt = occurredAt;

        submitReverse({url, data}, {
            onSuccess: onClose,
            onError: (error) => setSubmitError(describeError(error)),
        });
    };

    return (
        <Modal
            isOpen
            onClose={onClose}
            title={labels.finance.reverseConfirmTitle}
            size="md"
            footer={
                <>
                    <Button variant="secondary" onClick={onClose} disabled={isPending}>
                        {labels.finance.cancelReverse}
                    </Button>
                    <Button variant="danger" onClick={handleConfirm} disabled={isPending}>
                        {isPending ? labels.buttons.submitting : labels.finance.confirmReverse}
                    </Button>
                </>
            }
        >
            <div className="flex flex-col gap-4">
                <Alert severity="warning">{labels.finance.reverseConfirmDescription}</Alert>

                <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
                    <dt className="text-text-muted">{labels.finance.type}:</dt>
                    <dd className="m-0 font-medium">{transactionTypeLabel(transaction.type)}</dd>
                    <dt className="text-text-muted">{labels.finance.amount}:</dt>
                    <dd className="num m-0 font-medium">{formatMoney(transaction.amount, {absolute: true})}</dd>
                    <dt className="text-text-muted">{labels.finance.date}:</dt>
                    <dd className="num m-0 font-medium">{formatDate(transaction.occurredAt)}</dd>
                    {transaction.note && (
                        <>
                            <dt className="text-text-muted">{labels.finance.description}:</dt>
                            <dd className="m-0 font-medium [overflow-wrap:anywhere]">{transaction.note}</dd>
                        </>
                    )}
                </dl>

                <TextField
                    id="reverse-note"
                    label={`${labels.finance.description} ${labels.ui.optional}`}
                    value={note}
                    onChange={(e) => setNote(e.target.value)}
                    placeholder={labels.finance.reverseNotePlaceholder}
                />
                <TextField
                    id="reverse-date"
                    type="date"
                    label={`${labels.finance.date} ${labels.ui.optional}`}
                    value={occurredAt}
                    onChange={(e) => setOccurredAt(e.target.value)}
                />

                {submitError && <Alert severity="error">{submitError}</Alert>}
            </div>
        </Modal>
    );
};
