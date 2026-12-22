import '@testing-library/jest-dom';
import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {MemoryRouter, useLocation} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React from 'react';
import {MemberAccountManagePage} from './MemberAccountManagePage.tsx';
import {createMockResponse} from '../../__mocks__/mockFetch.ts';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {type Mock, vi} from 'vitest';
import {HalFormProvider} from '../../contexts/HalFormContext.tsx';
import type {Link} from '../../api/types.ts';
import {labels} from '../../localization';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

vi.mock('../../components/finance/FinanceTransactionDialog.tsx', () => ({
    FinanceTransactionDialog: ({
        accountLink,
        isOpen,
        onClose,
    }: {
        accountLink: Link;
        isOpen: boolean;
        onClose: () => void;
    }) => {
        if (!isOpen) return null;
        return (
            <div data-testid="finance-transaction-dialog">
                <span data-testid="dialog-account-href">{accountLink.href}</span>
                <button onClick={onClose}>Close dialog</button>
            </div>
        );
    },
}));

const mockOwnerData = {
    firstName: 'Jan',
    lastName: 'Novák',
    registrationNumber: 'ZBM1234',
    _links: {self: {href: 'https://test.com/api/members/456'}},
};

const mockAccountDataWithAffordances = {
    memberId: 'member-456',
    balance: '750 CZK',
    _links: {
        self: {href: 'https://test.com/api/members/456/account'},
        transactions: {href: 'https://test.com/api/members/456/account/transactions'},
        member: {href: 'https://test.com/api/members/456'},
        accountOwner: {href: 'https://test.com/api/members/456'},
    },
    _templates: {
        deposit: {
            method: 'POST',
            target: 'https://test.com/api/members/456/account/transactions',
            title: 'Vložit',
            properties: [
                {name: 'amount', type: 'Money', required: true},
                {name: 'occurredAt', type: 'date'},
                {name: 'note', type: 'text'},
            ],
        },
        charge: {
            method: 'POST',
            target: 'https://test.com/api/members/456/account/transactions/charge',
            title: 'Strhnout',
            properties: [
                {name: 'amount', type: 'Money', required: true},
                {name: 'occurredAt', type: 'date'},
                {name: 'note', type: 'text'},
            ],
        },
    },
};

const mockAccountDataWithoutAffordances = {
    memberId: 'member-789',
    balance: '200 CZK',
    _links: {
        self: {href: 'https://test.com/api/members/789/account'},
        transactions: {href: 'https://test.com/api/members/789/account/transactions'},
        member: {href: 'https://test.com/api/members/789'},
    },
};

const mockTransactionData = {
    _embedded: {
        transactions: [
            {
                id: 'tx-1',
                occurredAt: '2025-03-10',
                amount: '500 CZK',
                note: 'Initial deposit',
                type: 'DEPOSIT',
                reversesTransactionId: null,
                _links: {
                    self: {href: 'https://test.com/api/members/456/account/transactions/tx-1'},
                },
                _templates: {
                    reverse: {
                        method: 'POST',
                        target: 'https://test.com/api/members/456/account/transactions/tx-1/reverse',
                        properties: [
                            {name: 'note', type: 'text'},
                            {name: 'occurredAt', type: 'date'},
                        ],
                    },
                },
            },
        ],
    },
    page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
    _links: {self: {href: 'https://test.com/api/members/456/account/transactions'}},
};

const mockTransactionDataWithoutReverseAffordance = {
    _embedded: {
        transactions: [
            {
                id: 'tx-1',
                occurredAt: '2025-03-10',
                amount: '500 CZK',
                note: 'Initial deposit',
                type: 'DEPOSIT',
                reversesTransactionId: null,
                _links: {
                    self: {href: 'https://test.com/api/members/456/account/transactions/tx-1'},
                },
            },
        ],
    },
    page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
    _links: {self: {href: 'https://test.com/api/members/456/account/transactions'}},
};

describe('MemberAccountManagePage', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {queries: {retry: false, gcTime: 0}},
        });
        vi.clearAllMocks();
        fetchSpy = vi.fn() as Mock;
        (globalThis as typeof globalThis & Record<string, unknown>).fetch = fetchSpy;
    });

    afterEach(() => {
        Reflect.deleteProperty(globalThis, 'fetch');
    });

    const renderPage = (ui: React.ReactElement, initialRoute = '/members/456/account') => {
        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[initialRoute]}>
                    <HalFormProvider>
                        <HalRouteProvider>
                            {ui}
                        </HalRouteProvider>
                    </HalFormProvider>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    describe('Account owner header', () => {
        it('shows the owner name with the registration number as plain text', async () => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.includes('/transactions')) {
                    return Promise.resolve(createMockResponse(mockTransactionData));
                }
                if (baseUrl.endsWith('/api/members/456')) {
                    return Promise.resolve(createMockResponse(mockOwnerData));
                }
                return Promise.resolve(createMockResponse(mockAccountDataWithAffordances));
            });

            renderPage(<MemberAccountManagePage/>);

            const header = await screen.findByTestId('account-owner-header');
            await waitFor(() => expect(header).toHaveTextContent('Jan Novák (ZBM1234)'));
            expect(within(header).queryByRole('link')).not.toBeInTheDocument();
            expect(within(header).queryByRole('button')).not.toBeInTheDocument();
        });
    });

    describe('Account switcher', () => {
        const LocationProbe = () => <div data-testid="location">{useLocation().pathname}</div>;

        const viewable = [
            {href: 'https://test.com/api/members/111/account', title: 'Eva Svobodová'},
            {href: 'https://test.com/api/members/456/account', title: 'Jan Novák'},
            {href: 'https://test.com/api/members/222/account', title: 'Petr Novák'},
        ];

        const mockAccount = (viewableAccount?: unknown) => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.endsWith('/transactions') || baseUrl.includes('/transactions/')) {
                    return Promise.resolve(createMockResponse(mockTransactionData));
                }
                if (baseUrl.endsWith('/api/members/456')) {
                    return Promise.resolve(createMockResponse(mockOwnerData));
                }
                return Promise.resolve(createMockResponse({
                    ...mockAccountDataWithoutAffordances,
                    _links: {
                        ...mockAccountDataWithoutAffordances._links,
                        self: {href: 'https://test.com/api/members/456/account'},
                        ...(viewableAccount ? {viewableAccount} : {}),
                    },
                }));
            });
        };

        it('lists options in link order with the current account selected', async () => {
            mockAccount(viewable);
            renderPage(<MemberAccountManagePage/>);

            const select = await screen.findByLabelText(labels.finance.accountSwitcher) as HTMLSelectElement;
            expect(Array.from(select.options).map(o => o.textContent))
                .toEqual(['Eva Svobodová', 'Jan Novák', 'Petr Novák']);
            expect(select.options[select.selectedIndex].textContent).toBe('Jan Novák');
        });

        it('navigates to the chosen account', async () => {
            mockAccount(viewable);
            renderPage(<><MemberAccountManagePage/><LocationProbe/></>);

            const select = await screen.findByLabelText(labels.finance.accountSwitcher);
            fireEvent.change(select, {target: {value: '/members/222/account'}});

            await waitFor(() => {
                expect(screen.getByTestId('location')).toHaveTextContent('/members/222/account');
            });
        });

        it('is absent without viewableAccount links', async () => {
            mockAccount();
            renderPage(<MemberAccountManagePage/>);

            await screen.findByRole('heading', {name: /^Finance$/i, level: 1});
            expect(screen.queryByTestId('account-switcher')).not.toBeInTheDocument();
        });

        it('is absent with a single viewable account', async () => {
            mockAccount(viewable[1]);
            renderPage(<MemberAccountManagePage/>);

            await screen.findByRole('heading', {name: /^Finance$/i, level: 1});
            expect(screen.queryByTestId('account-switcher')).not.toBeInTheDocument();
        });
    });

    describe('With FINANCE:MANAGE affordances', () => {
        beforeEach(() => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.endsWith('/transactions') || baseUrl.includes('/transactions/')) {
                    return Promise.resolve(createMockResponse(mockTransactionData));
                }
                if (baseUrl.endsWith('/api/members/456') || baseUrl === 'https://test.com/api/members/456') {
                    return Promise.resolve(createMockResponse(mockOwnerData));
                }
                return Promise.resolve(createMockResponse(mockAccountDataWithAffordances));
            });
        });

        it('should render page heading "Finance"', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.getByRole('heading', {name: /^Finance$/i, level: 1})).toBeInTheDocument();
            });
        });

        it('should display balance value', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.getByText(/750/)).toBeInTheDocument();
            });
        });

        it('should render a single "Vložit / Vybrat" action button when manager affordances are present', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.getByRole('button', {name: /Provést finanční transakci/i})).toBeInTheDocument();
            });
        });

        it('should render action button with visible label text "Vložit / Vybrat"', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.getByText('Vložit / Vybrat')).toBeInTheDocument();
            });
        });

        it('should render action button with correct aria-label', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                const button = screen.getByRole('button', {name: /Provést finanční transakci/i});
                expect(button).toHaveAttribute('aria-label', 'Provést finanční transakci');
            });
        });

        it('should NOT render separate Deposit or Charge buttons', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.queryByRole('button', {name: /^Vložit$/i})).not.toBeInTheDocument();
                expect(screen.queryByRole('button', {name: /^Strhnout$/i})).not.toBeInTheDocument();
            });
        });

        it('should open FinanceTransactionDialog with account self link when action button is clicked', async () => {
            renderPage(<MemberAccountManagePage/>);

            const button = await screen.findByRole('button', {name: /Provést finanční transakci/i});
            fireEvent.click(button);

            await waitFor(() => {
                expect(screen.getByTestId('finance-transaction-dialog')).toBeInTheDocument();
                expect(screen.getByTestId('dialog-account-href')).toHaveTextContent(
                    'https://test.com/api/members/456/account'
                );
            });
        });

        it('should display account owner name and registration number above balance card', async () => {
            renderPage(<MemberAccountManagePage/>);

            await waitFor(() => {
                expect(screen.getByText('Jan Novák (ZBM1234)')).toBeInTheDocument();
            });
        });

        it('should render reverse action button when transaction exposes a reverse affordance', async () => {
            renderPage(<MemberAccountManagePage/>);

            await waitFor(() => {
                expect(screen.getByText('Initial deposit')).toBeInTheDocument();
            });
            expect(screen.getByRole('button', {name: labels.finance.reverse})).toBeInTheDocument();
        });

        it('should open reverse confirm modal when reverse action button is clicked', async () => {
            renderPage(<MemberAccountManagePage/>);

            const reverseButton = await screen.findByRole('button', {name: labels.finance.reverse});
            fireEvent.click(reverseButton);

            await waitFor(() => {
                expect(screen.getByText(labels.finance.reverseConfirmTitle)).toBeInTheDocument();
            });
        });

        it('should NOT render reverse action button when transaction lacks a reverse affordance', async () => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.endsWith('/transactions') || baseUrl.includes('/transactions/')) {
                    return Promise.resolve(createMockResponse(mockTransactionDataWithoutReverseAffordance));
                }
                if (baseUrl.endsWith('/api/members/456') || baseUrl === 'https://test.com/api/members/456') {
                    return Promise.resolve(createMockResponse(mockOwnerData));
                }
                return Promise.resolve(createMockResponse(mockAccountDataWithAffordances));
            });

            renderPage(<MemberAccountManagePage/>);

            await waitFor(() => {
                expect(screen.getByText('Initial deposit')).toBeInTheDocument();
            });
            expect(screen.queryByRole('button', {name: labels.finance.reverse})).not.toBeInTheDocument();
        });
    });

    describe('Without FINANCE:MANAGE affordances (own account view)', () => {
        beforeEach(() => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.endsWith('/transactions') || baseUrl.includes('/transactions/')) {
                    return Promise.resolve(createMockResponse(mockTransactionData));
                }
                return Promise.resolve(createMockResponse(mockAccountDataWithoutAffordances));
            });
        });

        it('should NOT render account owner section when accountOwner link is missing', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.queryByTestId('account-owner-header')).not.toBeInTheDocument();
            });
        });

        it('should NOT render "Vložit / Vybrat" button when no manager affordances are present', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.queryByRole('button', {name: /Provést finanční transakci/i})).not.toBeInTheDocument();
            });
        });

        it('shows a negative balance with its currency in red', async () => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.endsWith('/transactions') || baseUrl.includes('/transactions/')) {
                    return Promise.resolve(createMockResponse(mockTransactionData));
                }
                return Promise.resolve(createMockResponse({...mockAccountDataWithoutAffordances, balance: '-200.5 CZK'}));
            });
            renderPage(<MemberAccountManagePage/>);

            expect(await screen.findByText('-200,50 Kč')).toHaveClass('text-red-600');
        });

        it('should still render balance', async () => {
            renderPage(<MemberAccountManagePage/>);
            await waitFor(() => {
                expect(screen.getByText(/200/)).toBeInTheDocument();
            });
        });

        it('should NOT render reverse action button even when transaction exposes a reverse affordance', async () => {
            renderPage(<MemberAccountManagePage/>);

            await waitFor(() => {
                expect(screen.getByText('Initial deposit')).toBeInTheDocument();
            });
            expect(screen.queryByRole('button', {name: labels.finance.reverse})).not.toBeInTheDocument();
        });
    });

    describe('Guardian view of a minor account (read-only)', () => {
        const minorOwner = {
            firstName: 'Sofie',
            lastName: 'Svobodová',
            registrationNumber: 'ZBM2015',
            _links: {self: {href: 'https://test.com/api/members/456'}},
        };

        beforeEach(() => {
            fetchSpy.mockImplementation((url: string) => {
                const baseUrl = url.split('?')[0];
                if (baseUrl.endsWith('/transactions') || baseUrl.includes('/transactions/')) {
                    return Promise.resolve(createMockResponse(mockTransactionDataWithoutReverseAffordance));
                }
                if (baseUrl.endsWith('/api/members/456')) {
                    return Promise.resolve(createMockResponse(minorOwner));
                }
                return Promise.resolve(createMockResponse({
                    ...mockAccountDataWithoutAffordances,
                    _links: {
                        ...mockAccountDataWithoutAffordances._links,
                        accountOwner: {href: 'https://test.com/api/members/456'},
                    },
                }));
            });
        });

        it('shows the minor as account owner, the balance and the transaction', async () => {
            renderPage(<MemberAccountManagePage/>);

            expect(await screen.findByText('Sofie Svobodová (ZBM2015)')).toBeInTheDocument();
            expect(screen.getByText('200 Kč')).toBeInTheDocument();
            expect(await screen.findByText('Initial deposit')).toBeInTheDocument();
        });

        it('offers no transaction dialog button and no reverse action', async () => {
            renderPage(<MemberAccountManagePage/>);

            await screen.findByTestId('account-owner-header');
            await screen.findByText('Initial deposit');
            expect(screen.queryByRole('button', {name: /Provést finanční transakci/i})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: labels.finance.reverse})).not.toBeInTheDocument();
            expect(screen.queryByTestId('finance-transaction-dialog')).not.toBeInTheDocument();
        });
    });
});
