import '@testing-library/jest-dom';
import {render, screen, fireEvent, waitFor} from '@testing-library/react';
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

vi.mock('../../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn().mockReturnValue({data: [], isLoading: false, error: null}),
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

    it('renders the fee type name as page heading', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByRole('heading', {name: /základní informace/i})).toBeInTheDocument();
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

    it('renders co-participation rules section heading always', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByText('PRAVIDLA SPOLUÚČASTI')).toBeInTheDocument();
    });

    it('renders co-participation rules table headers', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByText('Typ závodu')).toBeInTheDocument();
        expect(screen.getByText('Žebříček')).toBeInTheDocument();
        expect(screen.getByText('Typ pravidla')).toBeInTheDocument();
    });

    it('renders rules subresource provider with correct link name', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.getByTestId('subresource-rules')).toBeInTheDocument();
    });

    it('renders PERCENTAGE rule with eventTypeId and rankingShortName', () => {
        const rules: PaymentRuleItem[] = [{
            eventTypeId: 'sprint',
            rankingShortName: 'A',
            ruleType: 'PERCENTAGE',
            percentage: 50,
        }];
        renderPage(
            createMockPageData(buildFeeTypeDetail()),
            createMockRulesPageData(buildRulesCollection(rules)),
        );
        expect(screen.getByText('sprint')).toBeInTheDocument();
        expect(screen.getByText('A')).toBeInTheDocument();
        expect(screen.getByText('50 %')).toBeInTheDocument();
    });

    it('translates rankingShortName code to label using addRule template options', () => {
        const addRuleTemplate = mockHalFormsTemplate({
            title: 'Přidat pravidlo',
            method: 'POST',
            properties: [
                {
                    name: 'rankingShortName',
                    prompt: 'Žebříček',
                    type: 'text',
                    options: {
                        inline: [
                            {value: 'ŽA', prompt: 'Žebříček A'},
                            {value: 'ŽB', prompt: 'Žebříček B'},
                        ],
                    },
                },
            ],
        });
        const rules: PaymentRuleItem[] = [{
            eventTypeId: 'sprint',
            rankingShortName: 'ŽA',
            ruleType: 'PERCENTAGE',
            percentage: 50,
        }];
        const rulesCollection = buildRulesCollection(rules);
        const rulesCollectionWithTemplate = {...rulesCollection, _templates: {addRule: addRuleTemplate}};
        renderPage(
            createMockPageData(buildFeeTypeDetail()),
            createMockRulesPageData(rulesCollectionWithTemplate),
        );
        expect(screen.getByText('Žebříček A')).toBeInTheDocument();
        expect(screen.queryByText('ŽA')).not.toBeInTheDocument();
    });

    it('falls back to raw rankingShortName code when no matching option exists', () => {
        const typeData = buildFeeTypeDetail({
            _templates: {
                addRule: mockHalFormsTemplate({
                    title: 'Přidat pravidlo',
                    method: 'POST',
                    properties: [
                        {
                            name: 'rankingShortName',
                            prompt: 'Žebříček',
                            type: 'text',
                            options: {
                                inline: [
                                    {value: 'ŽA', prompt: 'Žebříček A'},
                                ],
                            },
                        },
                    ],
                }),
            },
        });
        const rules: PaymentRuleItem[] = [{
            eventTypeId: 'sprint',
            rankingShortName: 'unknown',
            ruleType: 'PERCENTAGE',
            percentage: 50,
        }];
        renderPage(
            createMockPageData(typeData),
            createMockRulesPageData(buildRulesCollection(rules)),
        );
        expect(screen.getByText('unknown')).toBeInTheDocument();
    });

    it('renders FIXED_AMOUNT rule with fixedAmount and currency', () => {
        const rules: PaymentRuleItem[] = [{
            eventTypeId: 'relay',
            rankingShortName: 'B',
            ruleType: 'FIXED_AMOUNT',
            fixedAmount: 200,
            fixedCurrency: 'CZK',
        }];
        renderPage(
            createMockPageData(buildFeeTypeDetail()),
            createMockRulesPageData(buildRulesCollection(rules)),
        );
        expect(screen.getByText('relay')).toBeInTheDocument();
        expect(screen.getByText('B')).toBeInTheDocument();
        expect(screen.getByText('200 CZK')).toBeInTheDocument();
    });

    it('renders multiple rules', () => {
        const rules: PaymentRuleItem[] = [
            {eventTypeId: 'sprint', rankingShortName: 'A', ruleType: 'PERCENTAGE', percentage: 50},
            {eventTypeId: 'relay', rankingShortName: 'B', ruleType: 'FIXED_AMOUNT', fixedAmount: 100, fixedCurrency: 'CZK'},
        ];
        renderPage(
            createMockPageData(buildFeeTypeDetail()),
            createMockRulesPageData(buildRulesCollection(rules)),
        );
        expect(screen.getByText('sprint')).toBeInTheDocument();
        expect(screen.getByText('relay')).toBeInTheDocument();
        expect(screen.getByText('50 %')).toBeInTheDocument();
        expect(screen.getByText('100 CZK')).toBeInTheDocument();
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

    it('does not render save button when editFeeType template is absent', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.queryByRole('button', {name: /uložit změny/i})).not.toBeInTheDocument();
    });

    it('renders delete type button when deleteFeeType template exists', () => {
        const resourceData = buildFeeTypeDetail({
            _templates: {
                deleteFeeType: mockHalFormsTemplate({title: 'Smazat typ členského příspěvku', method: 'DELETE'}),
            },
        });
        renderPage(createMockPageData(resourceData));
        expect(screen.getByRole('button', {name: /smazat typ členského příspěvku/i})).toBeInTheDocument();
    });

    it('renders add rule footer button when addRule template exists', () => {
        const rulesCollection = buildRulesCollection([]);
        const rulesCollectionWithTemplate = {
            ...rulesCollection,
            _templates: {addRule: mockHalFormsTemplate({title: 'Přidat pravidlo', method: 'POST'})},
        };
        renderPage(
            createMockPageData(buildFeeTypeDetail()),
            createMockRulesPageData(rulesCollectionWithTemplate),
        );
        expect(screen.getByText(/přidat pravidlo/i)).toBeInTheDocument();
    });

    it('does not render add rule footer when addRule template is absent', () => {
        renderPage(createMockPageData(buildFeeTypeDetail()));
        expect(screen.queryByText(/přidat pravidlo/i)).not.toBeInTheDocument();
    });

    describe('per-rule edit button', () => {
        it('renders edit button for each rule row when editRule template is present in rule item', () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
                _templates: {
                    editRule: mockHalFormsTemplate({title: 'Upravit pravidlo', method: 'PATCH'}),
                },
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            expect(screen.getByRole('button', {name: /upravit pravidlo/i})).toBeInTheDocument();
        });

        it('does not render edit button when rule item has no editRule template', () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            expect(screen.queryByRole('button', {name: /upravit pravidlo/i})).not.toBeInTheDocument();
        });

        it('renders edit buttons for multiple rules', () => {
            const rules: PaymentRuleItem[] = [
                {
                    eventTypeId: 'sprint',
                    rankingShortName: 'A',
                    ruleType: 'PERCENTAGE',
                    percentage: 50,
                    _templates: {
                        editRule: mockHalFormsTemplate({title: 'Upravit pravidlo', method: 'PATCH'}),
                    },
                },
                {
                    eventTypeId: 'relay',
                    rankingShortName: 'B',
                    ruleType: 'FIXED_AMOUNT',
                    fixedAmount: 100,
                    fixedCurrency: 'CZK',
                    _templates: {
                        editRule: mockHalFormsTemplate({title: 'Upravit pravidlo', method: 'PATCH'}),
                    },
                },
            ];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            expect(screen.getAllByRole('button', {name: /upravit pravidlo/i})).toHaveLength(2);
        });

        it('opens editRule modal when edit button is clicked', async () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
                _templates: {
                    editRule: mockHalFormsTemplate({title: 'Upravit pravidlo', method: 'PATCH'}),
                },
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            fireEvent.click(screen.getByRole('button', {name: /upravit pravidlo/i}));
            expect(await screen.findByTestId('modal-title')).toHaveTextContent('Upravit pravidlo');
        });

        it('closes editRule modal when cancel is clicked', async () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
                _templates: {
                    editRule: mockHalFormsTemplate({title: 'Upravit pravidlo', method: 'PATCH'}),
                },
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            fireEvent.click(screen.getByRole('button', {name: /upravit pravidlo/i}));
            fireEvent.click(await screen.findByRole('button', {name: /zrušit/i}));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        });
    });

    describe('per-rule delete button', () => {
        it('renders delete button for each rule row when removeRule template is present', () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
                _templates: {
                    removeRule: mockHalFormsTemplate({title: 'Smazat pravidlo', method: 'DELETE'}),
                },
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            expect(screen.getByRole('button', {name: /smazat pravidlo/i})).toBeInTheDocument();
        });

        it('does not render delete button when rule item has no removeRule template', () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            expect(screen.queryByRole('button', {name: /smazat pravidlo/i})).not.toBeInTheDocument();
        });

        it('opens removeRule modal when delete button is clicked', async () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
                _templates: {
                    removeRule: mockHalFormsTemplate({title: 'Smazat pravidlo', method: 'DELETE'}),
                },
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            fireEvent.click(screen.getByRole('button', {name: /smazat pravidlo/i}));
            expect(await screen.findByTestId('modal-title')).toHaveTextContent('Smazat pravidlo');
        });

        it('closes removeRule modal when cancel is clicked', async () => {
            const rules: PaymentRuleItem[] = [{
                eventTypeId: 'sprint',
                rankingShortName: 'A',
                ruleType: 'PERCENTAGE',
                percentage: 50,
                _templates: {
                    removeRule: mockHalFormsTemplate({title: 'Smazat pravidlo', method: 'DELETE'}),
                },
            }];
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection(rules)),
            );
            fireEvent.click(screen.getByRole('button', {name: /smazat pravidlo/i}));
            fireEvent.click(await screen.findByRole('button', {name: /zrušit/i}));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        });
    });

    describe('dialog submits', () => {
        const ruleWith = (templates: Record<string, unknown>): PaymentRuleItem => ({
            eventTypeId: 'sprint',
            rankingShortName: 'A',
            ruleType: 'PERCENTAGE',
            percentage: 50,
            _templates: templates,
        });

        it('submits editRule to the rule self link and shows the default toast', async () => {
            const user = userEvent.setup();
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection([ruleWith({
                    editRule: mockHalFormsTemplate({title: 'Upravit pravidlo', method: 'PATCH', target: undefined, properties: []}),
                })])),
            );

            await user.click(screen.getByRole('button', {name: /upravit pravidlo/i}));
            await user.click(await screen.findByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe('/api/membership-fee-types/type-1/rules/sprint/A');
            expect((writeCalls()[0][1] as RequestInit).method).toBe('PATCH');
            await waitFor(() => expect(screen.getByTestId('toast')).toHaveTextContent('Upravit pravidlo — úspěšně uloženo'));
            expect(screen.getByTestId('location')).toHaveTextContent('/administration/membership-fee-types/type-1');
        });

        it('submits removeRule to the rule self link', async () => {
            const user = userEvent.setup();
            renderPage(
                createMockPageData(buildFeeTypeDetail()),
                createMockRulesPageData(buildRulesCollection([ruleWith({
                    removeRule: mockHalFormsTemplate({title: 'Smazat pravidlo', method: 'DELETE', target: undefined, properties: []}),
                })])),
            );

            await user.click(screen.getByRole('button', {name: /smazat pravidlo/i}));
            await user.click(await screen.findByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe('/api/membership-fee-types/type-1/rules/sprint/A');
            expect((writeCalls()[0][1] as RequestInit).method).toBe('DELETE');
        });

        it('opens addRule with the template title and submits to the collection', async () => {
            const user = userEvent.setup();
            const collection = {
                ...buildRulesCollection([]),
                _templates: {
                    addRule: mockHalFormsTemplate({title: 'Přidat pravidlo', method: 'POST', target: undefined, properties: []}),
                },
            };
            renderPage(createMockPageData(buildFeeTypeDetail()), createMockRulesPageData(collection));

            await user.click(screen.getByRole('button', {name: /přidat pravidlo/i}));
            expect(await screen.findByTestId('modal-title')).toHaveTextContent('Přidat pravidlo');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe('/api/membership-fee-types/type-1/rules');
        });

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
