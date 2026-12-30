import '@testing-library/jest-dom';
import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import React from 'react';
import {createMockResponse} from '../../__mocks__/mockFetch.ts';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {type Mock, vi} from 'vitest';
import {TransactionsTable} from './TransactionsTable.tsx';
import {labels} from '../../localization';


const mockMemberData = {
    firstName: 'Pavel',
    lastName: 'Procházka',
    registrationNumber: 'ZBM5678',
    _links: {self: {href: 'https://test.com/api/members/99'}},
};

const mockTransactionWithRecordedBy = {
    _embedded: {
        transactions: [
            {
                id: 'tx-1',
                occurredAt: '2025-03-10',
                amount: '500 CZK',
                note: 'Test deposit',
                type: 'DEPOSIT',
                reversesTransactionId: null,
                _links: {
                    self: {href: 'https://test.com/api/members/456/account/transactions/tx-1'},
                    recordedBy: {href: 'https://test.com/api/members/99'},
                },
            },
        ],
    },
    page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
    _links: {self: {href: 'https://test.com/api/members/456/account/transactions'}},
};

const mockTransactionWithoutRecordedBy = {
    _embedded: {
        transactions: [
            {
                id: 'tx-2',
                occurredAt: '2025-03-11',
                amount: '200 CZK',
                note: 'No recorder',
                type: 'DEPOSIT',
                reversesTransactionId: null,
                _links: {
                    self: {href: 'https://test.com/api/members/456/account/transactions/tx-2'},
                },
            },
        ],
    },
    page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
    _links: {self: {href: 'https://test.com/api/members/456/account/transactions'}},
};

const mockAccountData = {
    memberId: 'member-456',
    balance: '750 CZK',
    _links: {
        self: {href: 'https://test.com/api/members/456/account/transactions'},
    },
};

describe('TransactionsTable - Zaznamenal column', () => {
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

    const renderTable = (ui: React.ReactElement, initialRoute = '/members/456/account/transactions') => {
        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={[initialRoute]}>
                    <HalRouteProvider>
                        {ui}
                    </HalRouteProvider>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    it('should render "Zaznamenal" column header', async () => {
        fetchSpy.mockImplementation((url: string) => {
            const baseUrl = url.split('?')[0];
            if (baseUrl.includes('/transactions')) {
                return Promise.resolve(createMockResponse(mockTransactionWithRecordedBy));
            }
            return Promise.resolve(createMockResponse(mockAccountData));
        });

        renderTable(<TransactionsTable />);

        await waitFor(() => {
            expect(screen.getByText(labels.finance.recordedBy)).toBeInTheDocument();
        });
    });

    it('should render member name when recordedBy link is present', async () => {
        fetchSpy.mockImplementation((url: string) => {
            const baseUrl = url.split('?')[0];
            if (baseUrl.endsWith('/members/99')) {
                return Promise.resolve(createMockResponse(mockMemberData));
            }
            if (baseUrl.includes('/transactions')) {
                return Promise.resolve(createMockResponse(mockTransactionWithRecordedBy));
            }
            return Promise.resolve(createMockResponse(mockAccountData));
        });

        renderTable(<TransactionsTable />);

        await waitFor(() => {
            expect(screen.getByText('Pavel Procházka')).toBeInTheDocument();
        });
    });

    it('should render dash "—" when recordedBy link is missing', async () => {
        fetchSpy.mockImplementation((url: string) => {
            const baseUrl = url.split('?')[0];
            if (baseUrl.includes('/transactions')) {
                return Promise.resolve(createMockResponse(mockTransactionWithoutRecordedBy));
            }
            return Promise.resolve(createMockResponse(mockAccountData));
        });

        renderTable(<TransactionsTable />);

        await waitFor(() => {
            expect(screen.getByText('—')).toBeInTheDocument();
        });
    });

    it('should render dash "—" when recordedBy lookup fails with 404', async () => {
        fetchSpy.mockImplementation((url: string) => {
            const baseUrl = url.split('?')[0];
            if (baseUrl.endsWith('/members/99')) {
                return Promise.resolve(createMockResponse(null, 404));
            }
            if (baseUrl.includes('/transactions')) {
                return Promise.resolve(createMockResponse(mockTransactionWithRecordedBy));
            }
            return Promise.resolve(createMockResponse(mockAccountData));
        });

        renderTable(<TransactionsTable />);

        await waitFor(() => {
            expect(screen.getByText('—')).toBeInTheDocument();
        });
    });
});

describe('TransactionsTable - reversal links', () => {
    const transaction = (id: string, links: Record<string, string>, extra: Record<string, unknown> = {}) => ({
        id,
        occurredAt: '2025-03-10',
        amount: '500 CZK',
        note: `Poznámka ${id}`,
        type: 'DEPOSIT',
        _links: Object.fromEntries(Object.entries({self: id, ...links}).map(
            ([rel, txId]) => [rel, {href: `https://test.com/api/members/456/account/transactions/${txId}`}])),
        ...extra,
    });

    const renderRows = (row: unknown, linked: unknown) => {
        (globalThis as typeof globalThis & Record<string, unknown>).fetch = vi.fn((input: unknown) => {
            const url = String(input);
            const path = url.split('?')[0];
            if (path.endsWith('/transactions/tx-9')) {
                return Promise.resolve(createMockResponse(linked));
            }
            return Promise.resolve(createMockResponse({
                _embedded: {transactions: [row]},
                page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
                _links: {self: {href: 'https://test.com/api/members/456/account/transactions'}},
            }));
        });
        render(
            <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
                <MemoryRouter initialEntries={['/members/456/account/transactions']}>
                    <HalRouteProvider>
                        <TransactionsTable/>
                    </HalRouteProvider>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    afterEach(() => {
        Reflect.deleteProperty(globalThis, 'fetch');
    });

    it('marks a reversed transaction and opens its reversal from another page', async () => {
        const user = userEvent.setup();
        renderRows(transaction('tx-1', {reversedBy: 'tx-9'}), transaction('tx-9', {reverses: 'tx-1'}, {note: 'omyl'}));

        expect((await screen.findAllByText(`[${labels.finance.reversed}]`)).length).toBeGreaterThan(0);
        await user.click(screen.getAllByRole('button', {name: labels.finance.navigateToReversal})[0]);

        expect(await within(await screen.findByRole('dialog')).findByText('omyl')).toBeInTheDocument();
    });

    it('offers the original transaction on a reversal', async () => {
        const user = userEvent.setup();
        renderRows(transaction('tx-2', {reverses: 'tx-9'}), transaction('tx-9', {}, {note: 'Startovné'}));

        await user.click((await screen.findAllByRole('button', {name: labels.finance.navigateToOriginal}))[0]);

        expect(await within(await screen.findByRole('dialog')).findByText('Startovné')).toBeInTheDocument();
    });
});

describe('TransactionsTable - reverse action', () => {
    afterEach(() => {
        Reflect.deleteProperty(globalThis, 'fetch');
    });

    const reverseTemplate = {
        method: 'POST',
        target: 'https://test.com/api/members/456/account/transactions/tx-1/reverse',
        properties: [{name: 'note', type: 'text'}, {name: 'occurredAt', type: 'date'}],
    };

    it.each([
        ['exposes', {_templates: {reverse: reverseTemplate}}, 1],
        ['lacks', {}, 0],
    ])('renders the reverse action button iff the transaction %s the reverse affordance', async (_case, affordance, buttons) => {
        (globalThis as typeof globalThis & Record<string, unknown>).fetch = vi.fn(() => Promise.resolve(createMockResponse({
            _embedded: {
                transactions: [{...mockTransactionWithoutRecordedBy._embedded.transactions[0], ...affordance}],
            },
            page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
            _links: {self: {href: 'https://test.com/api/members/456/account/transactions'}},
        })));

        render(
            <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
                <MemoryRouter initialEntries={['/members/456/account/transactions']}>
                    <HalRouteProvider>
                        <TransactionsTable onReverseRequest={vi.fn()}/>
                    </HalRouteProvider>
                </MemoryRouter>
            </QueryClientProvider>
        );

        await screen.findByText('No recorder');
        expect(screen.queryAllByRole('button', {name: labels.finance.reverse})).toHaveLength(buttons);
    });
});
