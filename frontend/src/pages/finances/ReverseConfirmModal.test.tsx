import '@testing-library/jest-dom';
import {act, render, screen, waitFor} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import type {ComponentProps} from 'react';
import userEvent from '@testing-library/user-event';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {ApiError} from '../../api/apiError';
import {labels} from '../../localization';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {ReverseConfirmModal} from './ReverseConfirmModal';

vi.mock('../../api/authorizedFetch', () => ({
    authorizedFetch: vi.fn(),
}));
const addToast = vi.hoisted(() => vi.fn());
vi.mock('../../contexts/toastContext', () => ({
    useToast: () => ({addToast}),
}));

import {authorizedFetch} from '../../api/authorizedFetch';

const transaction = {
    reverseTarget: 'https://test.com/api/members/1/account/transactions/9/reverse',
    txId: '9',
    amount: '250 CZK',
    occurredAt: '2026-01-05',
    note: null,
    type: 'DEPOSIT',
};

const failWith = (error: Error) => {
    vi.mocked(authorizedFetch).mockRejectedValue(error);
};

const renderModal = (props: Partial<ComponentProps<typeof ReverseConfirmModal>> = {}) => {
    const queryClient = new QueryClient();
    return render(
        <QueryClientProvider client={queryClient}>
            <ReverseConfirmModal transaction={transaction} onClose={vi.fn()} {...props}/>
        </QueryClientProvider>
    );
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
        renderModal();

        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));

        const message = await screen.findByText(/již byla stornována/);
        expect(message.textContent?.replace(/\s/g, ' '))
            .toBe('Transakce ve výši 250 Kč na účtu člena Jan Novák již byla stornována.');
    });

    it('announces a saved reversal also when the modal was closed while the request was running', async () => {
        let finish: () => void = () => undefined;
        vi.mocked(authorizedFetch).mockReturnValue(new Promise<Response>(resolve => {
            finish = () => resolve(createMockResponse(null, 204));
        }));
        const onClose = vi.fn();
        const {unmount} = renderModal({onClose});
        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));
        unmount();

        await act(async () => finish());

        expect(addToast).toHaveBeenCalledWith(expect.stringContaining(labels.finance.reversal), 'success');
        expect(onClose).not.toHaveBeenCalled();
    });

    it('announces the saved reversal and closes the modal', async () => {
        vi.mocked(authorizedFetch).mockResolvedValue(createMockResponse(null, 204));
        const onClose = vi.fn();
        renderModal({onClose});

        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));

        await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1));
        expect(addToast).toHaveBeenCalledTimes(1);
    });

    it('shows the amount of the reversed transaction without its sign', () => {
        failWith(new ApiError(409));
        renderModal({transaction: {...transaction, amount: '-250 CZK'}});

        expect(screen.getByText('250 Kč')).toBeInTheDocument();
    });

    it('shows the generic Czech text instead of the HTTP status for an untyped error', async () => {
        failWith(new ApiError(409));
        renderModal();

        await userEvent.click(screen.getByRole('button', {name: labels.finance.confirmReverse}));

        expect(await screen.findByText(/Akci nelze provést/)).toBeInTheDocument();
        expect(screen.queryByText(/HTTP/)).not.toBeInTheDocument();
    });
});
