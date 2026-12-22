import '@testing-library/jest-dom';
import {act, render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {ApiError} from '../../api/apiError';
import {labels} from '../../localization';
import {ReverseConfirmModal} from './ReverseConfirmModal';

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedMutation: vi.fn(),
}));
const addToast = vi.hoisted(() => vi.fn());
vi.mock('../../contexts/toastContext', () => ({
    useToast: () => ({addToast}),
}));

import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';

const transaction = {
    reverseTarget: 'https://test.com/api/members/1/account/transactions/9/reverse',
    txId: '9',
    amount: '250 CZK',
    occurredAt: '2026-01-05',
    note: null,
    type: 'DEPOSIT',
};

const failWith = (error: Error) => {
    vi.mocked(useAuthorizedMutation).mockReturnValue({
        mutateAsync: vi.fn().mockRejectedValue(error),
        isPending: false,
    } as unknown as ReturnType<typeof useAuthorizedMutation>);
};

describe('ReverseConfirmModal', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('shows the Czech text of an already reversed transaction', async () => {
        failWith(new ApiError(409, {
            type: '/errors/transaction-already-reversed',
            detail: 'Transaction already reversed',
            params: {memberName: 'Jan Novák', amount: '250 CZK'},
        }));
        render(<ReverseConfirmModal transaction={transaction} onClose={vi.fn()}/>);

        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));

        const message = await screen.findByText(/již byla stornována/);
        expect(message.textContent?.replace(/\s/g, ' '))
            .toBe('Transakce ve výši 250 Kč na účtu člena Jan Novák již byla stornována.');
    });

    it('announces a saved reversal also when the modal was closed while the request was running', async () => {
        let finish: (value: unknown) => void = () => undefined;
        vi.mocked(useAuthorizedMutation).mockReturnValue({
            mutateAsync: vi.fn().mockReturnValue(new Promise(resolve => { finish = resolve; })),
            isPending: false,
        } as unknown as ReturnType<typeof useAuthorizedMutation>);
        const onClose = vi.fn();
        const {unmount} = render(<ReverseConfirmModal transaction={transaction} onClose={onClose}/>);
        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));
        unmount();

        await act(async () => finish({}));

        expect(addToast).toHaveBeenCalledWith(expect.stringContaining(labels.finance.reversal), 'success');
        expect(onClose).not.toHaveBeenCalled();
    });

    it('shows the amount of the reversed transaction without its sign', () => {
        failWith(new ApiError(409));
        render(<ReverseConfirmModal transaction={{...transaction, amount: '-250 CZK'}} onClose={vi.fn()}/>);

        expect(screen.getByText('250 Kč')).toBeInTheDocument();
    });

    it('shows the generic Czech text instead of the HTTP status for an untyped error', async () => {
        failWith(new ApiError(409));
        render(<ReverseConfirmModal transaction={transaction} onClose={vi.fn()}/>);

        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));

        expect(await screen.findByText(/Akci nelze provést/)).toBeInTheDocument();
        expect(screen.queryByText(/HTTP/)).not.toBeInTheDocument();
    });
});
