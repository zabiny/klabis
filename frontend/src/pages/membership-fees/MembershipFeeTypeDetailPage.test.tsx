import '@testing-library/jest-dom';
import {render, screen, fireEvent, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {MembershipFeeTypeDetailPage} from './MembershipFeeTypeDetailPage';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {HalRouteContext, type HalRouteContextValue} from '../../contexts/halRouteContext.ts';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {halRouteValue, stubFetch, ToastProbe, createTestQueryClient, LocationProbe} from '../../__mocks__/halDialogTest.tsx';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

let rulesRoute: HalRouteContextValue;

vi.mock('../../contexts/HalRouteContext.tsx', () => ({
    HalSubresourceProvider: ({subresourceLinkName, children}: {subresourceLinkName: string; children: React.ReactNode}) => (
        <div data-testid={`subresource-${subresourceLinkName}`}>
            <HalRouteContext.Provider value={rulesRoute}>{children}</HalRouteContext.Provider>
        </div>
    ),
}));

interface PaymentRuleItem {
    eventTypeId: string;
    rankingShortName: string;
    ruleType: 'PERCENTAGE' | 'FIXED_AMOUNT';
    percentage?: number;
    fixedAmount?: number;
    fixedCurrency?: string;
    _links?: Record<string, {href: string}>;
    _templates?: Record<string, unknown>;
}

const buildRulesCollection = (rules: PaymentRuleItem[]): HalResponse => ({
    _embedded: {
        paymentRuleResponseList: rules.map(rule => ({
            ...rule,
            _links: rule._links ?? {self: {href: `/api/membership-fee-types/type-1/rules/${rule.eventTypeId}/${rule.rankingShortName}`}},
            _templates: rule._templates ?? {},
        })),
    },
    _links: {self: {href: '/api/membership-fee-types/type-1/rules'}},
});

const buildFeeTypeDetail = (overrides?: Partial<HalResponse>): HalResponse => ({
    id: 'type-1',
    name: 'Základní členství',
    yearlyFeeAmount: 500,
    yearlyFeeCurrency: 'CZK',
    _links: {
        self: {href: '/api/membership-fee-types/type-1'},
        rules: {href: '/api/membership-fee-types/type-1/rules'},
    },
    ...overrides,
});

type RouteOverrides = Partial<Pick<HalRouteContextValue, 'isLoading' | 'error'>>;

const createMockPageData = (resourceData: HalResponse | null, overrides?: RouteOverrides): HalRouteContextValue => ({
    ...halRouteValue(resourceData, '/administration/membership-fee-types/type-1'),
    ...overrides,
});

const createMockRulesPageData = (rulesCollection: HalResponse | null, overrides?: RouteOverrides): HalRouteContextValue => ({
    ...halRouteValue(rulesCollection, '/administration/membership-fee-types/type-1/rules'),
    ...overrides,
});

const renderPage = (typeData: HalRouteContextValue, rulesData?: HalRouteContextValue) => {
    rulesRoute = rulesData ?? createMockRulesPageData(buildRulesCollection([]));
    const queryClient = createTestQueryClient();
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/administration/membership-fee-types/type-1']}>
                <ToastProvider>
                    <HalRouteContext.Provider value={typeData}>
                        <MembershipFeeTypeDetailPage/>
                    </HalRouteContext.Provider>
                    <ToastProbe/>
                    <LocationProbe/>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('MembershipFeeTypeDetailPage', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('renders the basic information section heading', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByRole('heading', {name: /základní informace/i})).toBeInTheDocument();
    });

    it('shows the fee type name in the breadcrumb and in the basic information', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(within(screen.getByRole('navigation')).getByText('Základní členství')).toBeInTheDocument();
        expect(screen.getByText('Název typu příspěvku').nextElementSibling).toHaveTextContent('Základní členství');
    });

    it('renders annual fee value', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByText(/500/)).toBeInTheDocument();
    });

    it('renders "Roční poplatek" label', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByText('Roční poplatek (Kč)')).toBeInTheDocument();
    });

    it('renders breadcrumb with link back to merged fees page', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByRole('link', {name: 'Členské příspěvky'})).toBeInTheDocument();
        expect(screen.getByRole('link', {name: 'Členské příspěvky'})).toHaveAttribute('href', '/membership-fee-types');
    });

    it('shows the rules from the rules link', () => {
        renderPage(
            createMockPageData(buildFeeTypeDetail()),
            createMockRulesPageData(buildRulesCollection([
                {eventTypeId: 'sprint', rankingShortName: 'A', ruleType: 'PERCENTAGE', percentage: 50},
            ])),
        );
        expect(within(screen.getByTestId('subresource-rules')).getByText('sprint')).toBeInTheDocument();
    });

    it('renders save button inside basic info card when editFeeType template exists (after clicking edit)', async () => {
        const resourceData = buildFeeTypeDetail({
            _templates: {
                editFeeType: mockHalFormsTemplate({title: 'Upravit typ členského příspěvku', method: 'PATCH'}),
            },
        });
        renderPage(createMockPageData(resourceData));
        fireEvent.click(screen.getByRole('button', {name: /upravit/i}));
        expect(await screen.findByRole('button', {name: /uložit změny/i})).toBeInTheDocument();
    });

    it('does not offer "Upravit" when editFeeType template is absent', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.queryByRole('button', {name: 'Upravit'})).not.toBeInTheDocument();
    });

    describe('dialog submits', () => {
        it('deleting the type opens the template title dialog and navigates to the type list', async () => {
            const user = userEvent.setup();
            renderPage(createMockPageData(buildFeeTypeDetail({
                _templates: {
                    deleteFeeType: mockHalFormsTemplate({title: 'Smazat typ členského příspěvku', method: 'DELETE', target: undefined, properties: []}),
                },
            })));

            await user.click(screen.getByRole('button', {name: /smazat typ členského příspěvku/i}));
            expect(await screen.findByTestId('modal-title')).toHaveTextContent('Smazat typ členského příspěvku');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe('/api/membership-fee-types/type-1');
            await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/membership-fee-types'));
        });
    });
});
