import type {ReactElement} from 'react';
import type {ListTransactionsItemResource} from '../../api';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {describeError, labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';
import {formatMoney} from '../../utils/money.ts';
import {MemberDisplay} from '../members/MemberDisplay.tsx';
import {Alert, DetailRow, Modal, Skeleton} from '../UI';
import {transactionTypeLabel} from './transactionTypeLabel.ts';

export interface LinkedTransaction {
    href: string;
    title: string;
}

/** Shows the other side of a reversal, which may sit on another page of the history. Mounted only while open. */
export const LinkedTransactionDialog = ({transaction, onClose}: {
    transaction: LinkedTransaction;
    onClose: () => void;
}): ReactElement => {
    const {data, error} = useAuthorizedQuery<ListTransactionsItemResource>(transaction.href);

    const renderBody = (): ReactElement => {
        if (error) return <Alert severity="error">{describeError(error)}</Alert>;
        if (!data) return <Skeleton height="6rem"/>;
        return (
            <dl>
                <DetailRow label={labels.finance.type}>{transactionTypeLabel(data.type)}</DetailRow>
                <DetailRow label={labels.finance.amount}><span className="num">{formatMoney(data.amount)}</span></DetailRow>
                <DetailRow label={labels.finance.date}><span className="num">{formatDate(data.occurredAt)}</span></DetailRow>
                {data.note && <DetailRow label={labels.finance.description}>{data.note}</DetailRow>}
                {data._links?.recordedBy && (
                    <DetailRow label={labels.finance.recordedBy}><MemberDisplay link={data._links.recordedBy}/></DetailRow>
                )}
            </dl>
        );
    };

    return (
        <Modal isOpen onClose={onClose} title={transaction.title} size="md">
            {renderBody()}
        </Modal>
    );
};
