import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React from 'react';
import {FinanceTransactionDialog} from './FinanceTransactionDialog.tsx';
import {createMockResponse, createDelayedMockResponse} from '../../__mocks__/mockFetch.ts';
import {type Mock, vi} from 'vitest';
import type {Link} from '../../api/types.ts';
import {describeError, labels} from '../../localization';
import {ApiError} from '../../api/apiError.ts';

const ACCOUNT_LINK: Link = {href: 'https://test.com/api/members/456/account'};
const ACCOUNT_OWNER_HREF = 'https://test.com/api/members/456';

const mockAccountBothTemplates = {
    balance: '750 CZK',
    _links: {
        self: {href: ACCOUNT_LINK.href},
        transactions: {href: 'https://test.com/api/members/456/account/transactions'},
        accountOwner: {href: ACCOUNT_OWNER_HREF},
    },
    _templates: {
        deposit: {
            method: 'POST',
            target: 'https://test.com/api/members/456/account/transactions',
            title: 'Vklad',
            properties: [
                {name: 'amount', type: 'Money', required: true},
                {name: 'occurredAt', type: 'date'},
                {name: 'note', type: 'text'},
            ],
        },
        charge: {
            method: 'POST',
            target: 'https://test.com/api/members/456/account/transactions/charge',
            title: 'Platba',
            properties: [
                {name: 'amount', type: 'Money', required: true},
                {name: 'occurredAt', type: 'date'},
                {name: 'note', type: 'text'},
            ],
        },
    },
};

const mockAccountDepositOnly = {
    ...mockAccountBothTemplates,
    _templates: {
        deposit: mockAccountBothTemplates._templates.deposit,
    },
};

const mockAccountNoTemplates = {
    balance: '750 CZK',
    _links: {
        self: {href: ACCOUNT_LINK.href},
        accountOwner: {href: ACCOUNT_OWNER_HREF},
    },
};

const mockMember = {
    firstName: 'Jan',
    lastName: 'Novák',
    registrationNumber: 'ZBM8102',
    _links: {
        self: {href: ACCOUNT_OWNER_HREF},
    },
};

describe('FinanceTransactionDialog', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {queries: {retry: false, gcTime: 0}},
        });
        fetchSpy = vi.fn() as Mock;
        (globalThis as typeof globalThis & Record<string, unknown>).fetch = fetchSpy;
        localStorage.clear();
    });

    afterEach(() => {
        Reflect.deleteProperty(globalThis, 'fetch');
    });

    const renderDialog = (props: Partial<React.ComponentProps<typeof FinanceTransactionDialog>> = {}) => {
        const defaultProps = {
            accountLink: ACCOUNT_LINK,
            onClose: vi.fn(),
        };
        return render(
            <QueryClientProvider client={queryClient}>
                <FinanceTransactionDialog {...defaultProps} {...props} />
            </QueryClientProvider>
        );
    };

    const setupFetch = (accountData: Record<string, unknown> = mockAccountBothTemplates, memberData: Record<string, unknown> = mockMember) => {
        fetchSpy.mockImplementation((url: string) => {
            if (url.includes('/members/456/account') && !url.includes('/transactions')) {
                return Promise.resolve(createMockResponse(accountData));
            }
            if (url.includes('/members/456') && !url.includes('/account')) {
                return Promise.resolve(createMockResponse(memberData));
            }
            return Promise.resolve(createMockResponse({}));
        });
    };

    // 3.1a: Skeleton shown while both fetches are pending
    it('3.1a: shows skeleton while both fetches are pending', async () => {
        fetchSpy.mockImplementation(() => createDelayedMockResponse(mockAccountBothTemplates, 200));
        renderDialog();

        expect(screen.getByTestId('finance-dialog-skeleton')).toBeInTheDocument();
    });

    // 3.1b: After resolve shows header with member name, registration number, balance
    it('3.1b: renders header with firstName, lastName, registrationNumber, and balance after both fetches resolve', async () => {
        setupFetch();
        renderDialog();

        await waitFor(() => {
            expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
        });
        expect(screen.getByText(/Jan/)).toBeInTheDocument();
        expect(screen.getByText(/Novák/)).toBeInTheDocument();
        expect(screen.getByText(/ZBM8102/)).toBeInTheDocument();
        expect(screen.getByText('750 Kč')).toBeInTheDocument();
    });

    // 3.1c: Both templates → both tabs shown
    it('3.1c: shows both tabs when both deposit and charge templates are present', async () => {
        setupFetch(mockAccountBothTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Vklad$/})).toBeInTheDocument();
        });
        expect(screen.getByRole('tab', {name: /^Platba$/})).toBeInTheDocument();
    });

    // 3.1d: Only deposit template → no tabs, just form
    it('3.1d: hides tabs and shows only deposit form when only deposit template is present', async () => {
        setupFetch(mockAccountDepositOnly);
        renderDialog();

        // Wait for skeleton to disappear (both fetches resolved)
        await waitFor(() => {
            expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
        });
        // No tabs shown when only one template present
        expect(screen.queryByRole('tab')).not.toBeInTheDocument();
        // Form for deposit should still be rendered
        expect(screen.getByLabelText(/Částka/i)).toBeInTheDocument();
    });

    // 3.1e: No templates → fallback message
    it('3.1e: shows fallback message when no templates are present', async () => {
        setupFetch(mockAccountNoTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByText(/Žádná operace není povolena/i)).toBeInTheDocument();
        });
        expect(screen.queryByRole('tab')).not.toBeInTheDocument();
    });

    // 3.2: Shared state — values preserved when switching tabs
    it('3.2: preserves amount and note values when switching between tabs', async () => {
        setupFetch(mockAccountBothTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Vklad$/})).toBeInTheDocument();
        });

        const amountInput = screen.getByLabelText(/Částka/i);
        const noteInput = screen.getByLabelText(/Poznámka/i);

        await userEvent.clear(amountInput);
        await userEvent.type(amountInput, '500');
        await userEvent.clear(noteInput);
        await userEvent.type(noteInput, 'Test note');

        // Switch to charge tab
        await userEvent.click(screen.getByRole('tab', {name: /^Platba$/}));

        // Values should be preserved
        expect(screen.getByLabelText(/Částka/i)).toHaveValue('500 Kč');
        expect(screen.getByLabelText(/Poznámka/i)).toHaveValue('Test note');
    });

    describe('amount validation', () => {
        const confirmButton = () => screen.getByRole('button', {name: /^Vklad$/});

        it.each([
            ['empty', ''],
            ['zero', '0'],
            ['negative', '-5'],
        ])('keeps confirm disabled when amount is %s', async (_label, value) => {
            setupFetch(mockAccountDepositOnly);
            renderDialog();
            const amountInput = await screen.findByLabelText(/Částka/i);

            if (value) await userEvent.type(amountInput, value);

            expect(confirmButton()).toBeDisabled();
        });

        it('enables confirm for a positive amount and disables it again when changed to non-positive', async () => {
            setupFetch(mockAccountDepositOnly);
            renderDialog();
            const amountInput = await screen.findByLabelText(/Částka/i);

            await userEvent.type(amountInput, '100');
            expect(confirmButton()).toBeEnabled();

            await userEvent.clear(amountInput);
            await userEvent.type(amountInput, '-1');
            expect(confirmButton()).toBeDisabled();
        });

        it('does not submit anything when confirm is blocked by a non-positive amount', async () => {
            setupFetch(mockAccountDepositOnly);
            renderDialog();
            await userEvent.type(await screen.findByLabelText(/Částka/i), '-10');

            await userEvent.click(confirmButton());

            expect(fetchSpy.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
        });

        it.each([
            ['another currency', '20 EUR', 'Účet je veden v Kč.'],
            ['not an amount', 'abc', labels.moneyInput.invalid],
        ])('refuses %s at the field and sends nothing, also on Enter', async (_label, value, message) => {
            setupFetch(mockAccountDepositOnly);
            renderDialog();
            const amountInput = await screen.findByLabelText(/Částka/i);

            await userEvent.type(amountInput, `${value}{Enter}`);
            expect(confirmButton()).toBeDisabled();
            await userEvent.tab();

            expect(screen.getByText(message)).toBeInTheDocument();
            expect(fetchSpy.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
        });

        it('shows the server error of the amount at the field until the amount is edited', async () => {
            fetchSpy.mockImplementation((url: string, options?: RequestInit) => {
                if (options?.method === 'POST') {
                    return Promise.resolve(createMockResponse({
                        type: '/errors/validation-failed',
                        fieldErrors: {amount: 'Částka je příliš vysoká.'},
                    }, 400, {'Content-Type': 'application/problem+json'}));
                }
                if (url.includes('/members/456/account')) {
                    return Promise.resolve(createMockResponse(mockAccountDepositOnly));
                }
                return Promise.resolve(createMockResponse(mockMember));
            });
            renderDialog();
            const amountInput = await screen.findByLabelText(/Částka/i);
            await userEvent.type(amountInput, '100');

            await userEvent.click(confirmButton());

            expect(await screen.findByText('Částka je příliš vysoká.')).toBeInTheDocument();
            expect(amountInput).toHaveAttribute('aria-invalid', 'true');
            expect(screen.queryByRole('alert')).not.toBeInTheDocument();

            await userEvent.type(amountInput, '0');

            expect(screen.queryByText('Částka je příliš vysoká.')).not.toBeInTheDocument();
        });
    });

    // 3.3: localStorage persistence of active tab
    it('3.3: restores last selected tab from localStorage on open', async () => {
        localStorage.setItem('klabis.financeDialog.lastTab', 'charge');
        setupFetch(mockAccountBothTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Platba$/})).toBeInTheDocument();
        });

        // Charge tab should be active (has active styling indicator)
        const chargeTab = screen.getByRole('tab', {name: /^Platba$/});
        expect(chargeTab).toHaveAttribute('aria-selected', 'true');
    });

    it('3.3b: saves selected tab to localStorage when switching', async () => {
        setupFetch(mockAccountBothTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Platba$/})).toBeInTheDocument();
        });

        await userEvent.click(screen.getByRole('tab', {name: /^Platba$/}));

        expect(localStorage.getItem('klabis.financeDialog.lastTab')).toBe('charge');
    });

    it('3.3c: defaults to deposit tab when no localStorage value is set', async () => {
        setupFetch(mockAccountBothTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Vklad$/})).toBeInTheDocument();
        });

        const depositTab = screen.getByRole('tab', {name: /^Vklad$/});
        expect(depositTab).toHaveAttribute('aria-selected', 'true');
    });

    // 3.4: Submit posts to correct template endpoint, invokes onClose, invalidates queries
    it('3.4: submits POST to deposit template target and invokes onClose on success', async () => {
        setupFetch(mockAccountBothTemplates);
        fetchSpy.mockImplementation((url: string, options?: RequestInit) => {
            if (url.includes('/members/456/account') && !url.includes('/transactions') && options?.method === undefined) {
                return Promise.resolve(createMockResponse(mockAccountBothTemplates));
            }
            if (url.includes('/members/456') && !url.includes('/account') && options?.method === undefined) {
                return Promise.resolve(createMockResponse(mockMember));
            }
            // POST to deposit endpoint
            if (url.includes('/transactions') && options?.method === 'POST') {
                return Promise.resolve(createMockResponse({}, 200));
            }
            return Promise.resolve(createMockResponse({}));
        });

        const onClose = vi.fn();
        renderDialog({onClose});

        await waitFor(() => {
            expect(screen.getByLabelText(/Částka/i)).toBeInTheDocument();
        });

        const amountInput = screen.getByLabelText(/Částka/i);
        await userEvent.clear(amountInput);
        await userEvent.type(amountInput, '100');

        const submitBtn = screen.getByRole('button', {name: /^Vklad$/});
        await userEvent.click(submitBtn);

        await waitFor(() => {
            expect(onClose).toHaveBeenCalled();
        });

        // Verify POST was made to the deposit target
        const postCalls = (fetchSpy.mock.calls as [string, RequestInit?][]).filter(
            ([, options]) => options?.method === 'POST'
        );
        expect(postCalls.length).toBeGreaterThan(0);
        expect(postCalls[0][0]).toContain('/transactions');
        expect(JSON.parse(postCalls[0][1]!.body as string)).toEqual({amount: '100 CZK'});
    });

    it('submits to the self link of the account when the template has no target', async () => {
        const deposit = {...mockAccountBothTemplates._templates.deposit, target: undefined};
        setupFetch({...mockAccountDepositOnly, _templates: {deposit}});
        const onClose = vi.fn();
        renderDialog({onClose});
        await userEvent.type(await screen.findByLabelText(/Částka/i), '100');

        await userEvent.click(screen.getByRole('button', {name: /^Vklad$/}));

        await waitFor(() => expect(onClose).toHaveBeenCalled());
        const postCalls = (fetchSpy.mock.calls as [string, RequestInit?][])
            .filter(([, options]) => options?.method === 'POST');
        expect(postCalls.map(([url]) => url)).toEqual([expect.stringMatching(/\/api\/members\/456\/account$/)]);
    });

    it('3.4b: submits POST to charge template target when charge tab is active', async () => {
        fetchSpy.mockImplementation((url: string, options?: RequestInit) => {
            if (url.includes('/members/456/account') && !url.includes('/transactions') && !options?.method) {
                return Promise.resolve(createMockResponse(mockAccountBothTemplates));
            }
            if (url.includes('/members/456') && !url.includes('/account') && !options?.method) {
                return Promise.resolve(createMockResponse(mockMember));
            }
            if (options?.method === 'POST') {
                return Promise.resolve(createMockResponse({}, 200));
            }
            return Promise.resolve(createMockResponse({}));
        });

        const onClose = vi.fn();
        renderDialog({onClose});

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Platba$/})).toBeInTheDocument();
        });

        // Switch to charge tab
        await userEvent.click(screen.getByRole('tab', {name: /^Platba$/}));

        const amountInput = screen.getByLabelText(/Částka/i);
        await userEvent.clear(amountInput);
        await userEvent.type(amountInput, '200');

        const submitBtn = screen.getByRole('button', {name: /^Platba$/});
        await userEvent.click(submitBtn);

        await waitFor(() => {
            expect(onClose).toHaveBeenCalled();
        });

        const postCalls = (fetchSpy.mock.calls as [string, RequestInit?][]).filter(
            ([, options]) => options?.method === 'POST'
        );
        expect(postCalls.length).toBeGreaterThan(0);
        expect(postCalls[0][0]).toContain('/transactions/charge');
    });

    it('shows the Czech text of an overdraft refusal instead of the HTTP status', async () => {
        fetchSpy.mockImplementation((url: string, options?: RequestInit) => {
            if (options?.method === 'POST') {
                return Promise.resolve(createMockResponse({
                    type: '/errors/overdraft-limit-exceeded',
                    detail: 'Overdraft limit exceeded',
                    chargeAmount: '5000 CZK',
                    currentBalance: '750 CZK',
                    overdraftLimit: '1000 CZK',
                    memberName: 'Jan Novák',
                }, 422, {'Content-Type': 'application/problem+json'}));
            }
            if (url.includes('/members/456/account')) {
                return Promise.resolve(createMockResponse(mockAccountBothTemplates));
            }
            return Promise.resolve(createMockResponse(mockMember));
        });

        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Platba$/})).toBeInTheDocument();
        });
        await userEvent.click(screen.getByRole('tab', {name: /^Platba$/}));
        await userEvent.type(screen.getByLabelText(/Částka/i), '5000');
        await userEvent.click(screen.getByRole('button', {name: /^Platba$/}));

        const alert = await screen.findByRole('alert');
        expect(alert.textContent?.replace(/\s/g, ' ')).toBe(
            'Platbu 5 000 Kč nelze zaznamenat na účet člena Jan Novák, protože by byl překročen povolený debet 1 000 Kč (aktuální zůstatek 750 Kč).');
        expect(alert).not.toHaveTextContent('HTTP');
    });

    it('shows the failure of the account load instead of the form, and can still be closed', async () => {
        fetchSpy.mockImplementation(() => Promise.resolve(createMockResponse({}, 500)));
        const onClose = vi.fn();
        renderDialog({onClose});

        expect(await screen.findByRole('alert')).toHaveTextContent(describeError(new ApiError(500)));
        expect(screen.queryByText(labels.finance.noOperationAllowed)).not.toBeInTheDocument();
        expect(screen.queryByText(labels.finance.balance)).not.toBeInTheDocument();
        await userEvent.click(screen.getByRole('button', {name: labels.buttons.close}));
        expect(onClose).toHaveBeenCalled();
    });

    // CTA button label and variant
    it('shows green CTA button for deposit tab and red CTA for charge tab', async () => {
        setupFetch(mockAccountBothTemplates);
        renderDialog();

        await waitFor(() => {
            expect(screen.getByRole('tab', {name: /^Vklad$/})).toBeInTheDocument();
        });

        // Check deposit CTA
        const depositCta = screen.getByRole('button', {name: /^Vklad$/});
        expect(depositCta).toHaveClass('bg-success');

        // Switch to charge
        await userEvent.click(screen.getByRole('tab', {name: /^Platba$/}));

        const chargeCta = screen.getByRole('button', {name: /^Platba$/});
        expect(chargeCta).toHaveClass('bg-danger');
    });

    describe('defaultNote prop (tasks 3.1/3.2)', () => {
        it('3.1: note field is prefilled with defaultNote when dialog is opened from event registrations list', async () => {
            setupFetch();
            renderDialog({defaultNote: 'Jarní závod 2025'});

            await waitFor(() => {
                expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
            });

            const noteInput = screen.getByLabelText(/Poznámka/i);
            expect(noteInput).toHaveValue('Jarní závod 2025');
        });

        it('3.2: note field is empty when defaultNote prop is not provided (member-accounts contexts)', async () => {
            setupFetch();
            renderDialog(); // no defaultNote

            await waitFor(() => {
                expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
            });

            const noteInput = screen.getByLabelText(/Poznámka/i);
            expect(noteInput).toHaveValue('');
        });

        it('3.1b: user can edit the prefilled note before submitting', async () => {
            setupFetch();
            renderDialog({defaultNote: 'Jarní závod 2025'});

            await waitFor(() => {
                expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
            });

            const noteInput = screen.getByLabelText(/Poznámka/i);
            await userEvent.clear(noteInput);
            await userEvent.type(noteInput, 'Upravená poznámka');

            expect(noteInput).toHaveValue('Upravená poznámka');
        });

        it('3.1c: note field is reset to defaultNote when dialog is reopened', async () => {
            setupFetch();
            const onClose = vi.fn();
            const {rerender} = renderDialog({defaultNote: 'Jarní závod 2025', onClose});

            await waitFor(() => {
                expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
            });

            // User edits the note
            const noteInput = screen.getByLabelText(/Poznámka/i);
            await userEvent.clear(noteInput);
            await userEvent.type(noteInput, 'Jiná poznámka');
            expect(noteInput).toHaveValue('Jiná poznámka');

            // Close and reopen the dialog — state resets to defaultNote because component is remounted
            rerender(
                <QueryClientProvider client={queryClient}>{null}</QueryClientProvider>
            );
            rerender(
                <QueryClientProvider client={queryClient}>
                    <FinanceTransactionDialog accountLink={ACCOUNT_LINK} onClose={onClose} defaultNote="Jarní závod 2025"/>
                </QueryClientProvider>
            );

            await waitFor(() => {
                expect(screen.queryByTestId('finance-dialog-skeleton')).not.toBeInTheDocument();
            });

            expect(screen.getByLabelText(/Poznámka/i)).toHaveValue('Jarní závod 2025');
        });
    });

    // Cancel button invokes onClose
    it('invokes onClose when Cancel button is clicked', async () => {
        setupFetch();
        const onClose = vi.fn();
        renderDialog({onClose});

        await waitFor(() => {
            expect(screen.getByRole('button', {name: /Zrušit/i})).toBeInTheDocument();
        });

        await userEvent.click(screen.getByRole('button', {name: /Zrušit/i}));
        expect(onClose).toHaveBeenCalled();
    });
});
