import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {HalRouteContext, type HalRouteContextValue} from '../../contexts/halRouteContext.ts';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {MembershipFeeGroupDetailPage} from './MembershipFeeGroupDetailPage';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {
    halRouteValue,
    stubFetch,
    ToastProbe,
    createTestQueryClient,
} from '../../__mocks__/halDialogTest.tsx';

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

const buildGroupDetail = (overrides?: Partial<HalResponse>): HalResponse => ({
    id: 'group-1',
    name: 'Základní členství',
    yearlyFee: '1200 CZK',
    status: 'EDITABLE',
    _embedded: {
        members: [
            {
                memberId: 'member-1',
                firstName: 'Jan',
                lastName: 'Novák',
                registrationNumber: 'ZBM1234',
                joinedAt: '2025-01-15',
                source: 'MEMBER_CHOICE',
            },
            {
                memberId: 'member-2',
                firstName: 'Petra',
                lastName: 'Svobodová',
                registrationNumber: 'ZBM5678',
                joinedAt: '2025-02-10',
                source: 'ADMIN_ASSIGNMENT',
            },
        ],
    },
    _links: {self: {href: '/api/membership-fee-groups/group-1'}},
    ...overrides,
});

type RouteOverrides = Partial<Pick<HalRouteContextValue, 'isLoading' | 'error'>>;

const createMockPageData = (resourceData: HalResponse | null, overrides?: RouteOverrides): HalRouteContextValue => ({
    ...halRouteValue(resourceData, '/administration/membership-fee-groups/group-1'),
    ...overrides,
});

// The rules subresource is a separate HAL route; an empty HAL collection has no `_embedded` block.
const createMockRulesPageData = (): HalRouteContextValue =>
    halRouteValue(
        {_links: {self: {href: '/api/membership-fee-groups/group-1/rules'}}},
        '/administration/membership-fee-groups/group-1/rules',
    );

const renderPage = (pageData: HalRouteContextValue) => {
    rulesRoute = createMockRulesPageData();
    const queryClient = createTestQueryClient();
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/administration/membership-fee-groups/group-1']}>
                <ToastProvider>
                    <HalRouteContext.Provider value={pageData}>
                        <MembershipFeeGroupDetailPage/>
                    </HalRouteContext.Provider>
                    <ToastProbe/>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('MembershipFeeGroupDetailPage', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('back link leads to the membership fees page', () => {
        renderPage(createMockPageData(buildGroupDetail()));
        expect(screen.getByRole('link', {name: '← Členské příspěvky'})).toHaveAttribute('href', '/membership-fee-types');
    });

    it('renders group name as heading', () => {
        renderPage(createMockPageData(buildGroupDetail()));
        expect(screen.getByRole('heading', {name: /základní členství/i})).toBeInTheDocument();
    });

    it('renders the yearly fee of the published group', () => {
        renderPage(createMockPageData(buildGroupDetail()));
        expect(screen.getByText('Roční poplatek').nextElementSibling).toHaveTextContent('1 200 Kč');
    });

    it.each([
        ['EDITABLE', 'Editovatelná'],
        ['FROZEN', 'Zmrazená'],
    ])('renders %s status as "%s"', (status, label) => {
        renderPage(createMockPageData(buildGroupDetail({status})));
        expect(screen.getByText(label)).toBeInTheDocument();
    });

    it('renders members section', () => {
        renderPage(createMockPageData(buildGroupDetail()));
        expect(screen.getByText(/členové/i)).toBeInTheDocument();
    });

    it('renders member full name from embedded members', () => {
        renderPage(createMockPageData(buildGroupDetail()));
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
        expect(screen.getByText('Petra Svobodová')).toBeInTheDocument();
    });

    it('renders member registration number from embedded members', () => {
        renderPage(createMockPageData(buildGroupDetail()));
        expect(screen.getByText('ZBM1234')).toBeInTheDocument();
        expect(screen.getByText('ZBM5678')).toBeInTheDocument();
    });

    it.each([
        ['MEMBER_CHOICE', 'Vlastní volba'],
        ['ADMIN_ASSIGNMENT', 'Přiřazeno adminem'],
    ])('renders %s source as "%s"', (source, label) => {
        renderPage(createMockPageData(buildGroupDetail({
            _embedded: {members: [{memberId: 'member-1', firstName: 'Jan', lastName: 'Novák', joinedAt: '2025-01-15', source}]},
        })));
        expect(screen.getByText(label)).toBeInTheDocument();
    });

    it.each([
        ['has no members', {members: []}],
        ['is absent', undefined],
    ])('shows empty state when embedded %s', (_title, embedded) => {
        renderPage(createMockPageData(buildGroupDetail({_embedded: embedded})));
        expect(screen.getByText(/žádní členové ve skupině/i)).toBeInTheDocument();
    });

    it('renders edit snapshot button when editSnapshot template exists', () => {
        const resourceData = buildGroupDetail({
            _templates: {
                editSnapshot: mockHalFormsTemplate({title: 'Upravit skupinu', method: 'PATCH'}),
            },
        });
        renderPage(createMockPageData(resourceData));
        expect(screen.getByRole('button', {name: /upravit/i})).toBeInTheDocument();
    });

    it('does not render edit button when the server offers no editSnapshot', () => {
        renderPage(createMockPageData(buildGroupDetail({status: 'EDITABLE'})));
        expect(screen.queryByRole('button', {name: /upravit/i})).not.toBeInTheDocument();
    });

    it('offers the edit whenever the server sends editSnapshot, whatever the status says', () => {
        renderPage(createMockPageData(buildGroupDetail({
            status: 'FROZEN',
            _templates: {editSnapshot: mockHalFormsTemplate({title: 'Upravit skupinu', method: 'PATCH'})},
        })));
        expect(screen.getByRole('button', {name: 'Upravit'})).toBeInTheDocument();
    });

    describe('assign member dialog', () => {
        const assignMemberGroup = () => buildGroupDetail({
            _templates: {
                assignMember: mockHalFormsTemplate({
                    title: 'Přiřadit člena',
                    method: 'POST',
                    target: '/api/membership-fee-groups/group-1/members',
                    properties: [],
                }),
            },
        });

        it('submits to the template target, shows the saved toast and closes the dialog', async () => {
            const user = userEvent.setup();
            renderPage(createMockPageData(assignMemberGroup()));

            await user.click(screen.getByRole('button', {name: /přiřadit člena/i}));
            await user.click(await screen.findByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe('/api/membership-fee-groups/group-1/members');
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            expect(screen.getByTestId('toast')).toHaveTextContent('Úspěšně uloženo');
        });
    });
});

describe('MembershipFeeGroupDetailPage edit form', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    const openEditForm = async (user: ReturnType<typeof userEvent.setup>) => {
        renderPage(createMockPageData(buildGroupDetail({
            rulesSnapshot: [{eventTypeId: 'type-1', rankingShortName: 'A', ruleType: 'PERCENTAGE', percentage: 50}],
            _templates: {editSnapshot: mockHalFormsTemplate({
                method: 'PATCH',
                target: '/api/membership-fee-groups/group-1',
                properties: [
                    {name: 'yearlyFee', type: 'Money'},
                    {name: 'rules', type: 'PaymentRuleRequest', multi: true},
                ],
            })},
        })));
        await user.click(screen.getByRole('button', {name: 'Upravit'}));
    };

    const save = async (user: ReturnType<typeof userEvent.setup>) => {
        await user.click(screen.getByRole('button', {name: 'Uložit změny'}));
        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        return JSON.parse(writeCalls()[0][1]!.body as string);
    };

    it('leaves the rules out of the request when they were not touched', async () => {
        const user = userEvent.setup();
        await openEditForm(user);

        expect(screen.getByDisplayValue('A')).toBeInTheDocument();
        expect(await save(user)).not.toHaveProperty('rules');
    });

    it('sends the prefilled rules with the change', async () => {
        const user = userEvent.setup();
        await openEditForm(user);

        await user.type(screen.getByDisplayValue('A'), 'B');

        expect((await save(user)).rules).toEqual(
            [{eventTypeId: 'type-1', rankingShortName: 'AB', ruleType: 'PERCENTAGE', percent: 50}]);
    });
});
