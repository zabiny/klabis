import '@testing-library/jest-dom';
import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {useHalPageData} from '../../hooks/useHalPageData';
import {CampaignDetail} from './CampaignDetail';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {stubFetch, ToastProbe, createTestQueryClient} from '../../__mocks__/halDialogTest.tsx';
import {ToastProvider} from '../../contexts/ToastContext.tsx';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const mockGroups = [
    {
        id: 'group-1',
        name: 'Základní členství',
        memberCount: 10,
        status: 'EDITABLE' as const,
        _links: {self: {href: '/api/membership-fee-groups/group-1'}},
    },
];

const buildCampaignDetail = (overrides?: Partial<HalResponse>): HalResponse => ({
    id: 'campaign-1',
    year: 2025,
    votingDeadline: '2025-03-31',
    _links: {
        self: {href: '/api/fee-selection-campaigns/campaign-1'},
        levels: {href: '/api/fee-selection-campaigns/campaign-1/groups'},
    },
    ...overrides,
});

const createMockPageData = (resourceData: HalResponse | null) =>
    makePageData({
        resourceData,
        getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost/api/fee-selection-campaigns/campaign-1'}),
    });

const renderComponent = (pageData: ReturnType<typeof createMockPageData>) => {
    vi.mocked(useHalPageData).mockReturnValue(pageData);
    const queryClient = createTestQueryClient();
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter>
                <ToastProvider>
                    <CampaignDetail/>
                    <ToastProbe/>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('CampaignDetail', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch(url => url.endsWith('/groups')
            ? {_embedded: {membershipFeeGroupResponseList: mockGroups}}
            : {}));
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('renders campaign year', () => {
        renderComponent(createMockPageData(buildCampaignDetail()));
        expect(screen.getByText('2025')).toBeInTheDocument();
    });

    it('renders voting deadline label', () => {
        renderComponent(createMockPageData(buildCampaignDetail()));
        expect(screen.getByText('Uzávěrka výběru')).toBeInTheDocument();
    });

    it('renders fee groups section heading', () => {
        renderComponent(createMockPageData(buildCampaignDetail()));
        expect(screen.getByRole('heading', {name: /skupiny/i})).toBeInTheDocument();
    });

    it.each([
        ['no', {changeDeadline: false, closeCampaign: false}],
        ['only the change-deadline', {changeDeadline: true, closeCampaign: false}],
        ['only the close-campaign', {changeDeadline: false, closeCampaign: true}],
        ['both', {changeDeadline: true, closeCampaign: true}],
    ])('renders %s buttons according to the templates', (_title, offered) => {
        renderComponent(createMockPageData(buildCampaignDetail({
            _templates: {
                ...(offered.changeDeadline && {
                    changeDeadline: mockHalFormsTemplate({title: 'Změnit uzávěrku', method: 'PATCH'}),
                }),
                ...(offered.closeCampaign && {
                    closeCampaign: mockHalFormsTemplate({title: 'Uzavřít kampaň', method: 'POST', properties: []}),
                }),
            },
        })));
        expect(screen.queryAllByRole('button', {name: /změnit uzávěrku/i})).toHaveLength(offered.changeDeadline ? 1 : 0);
        expect(screen.queryAllByRole('button', {name: /uzavřít kampaň/i})).toHaveLength(offered.closeCampaign ? 1 : 0);
    });

    it('renders fee groups when groups data is available', async () => {
        renderComponent(createMockPageData(buildCampaignDetail()));
        expect(await screen.findByText('Základní členství')).toBeInTheDocument();
    });

    it('changes the background of the change deadline button under the mouse pointer', () => {
        renderComponent(createMockPageData(buildCampaignDetail({
            _templates: {changeDeadline: mockHalFormsTemplate({title: 'Změnit uzávěrku', method: 'PATCH'})},
        })));

        expect(screen.getByRole('button', {name: /změnit uzávěrku/i})).toHaveClass('hover:bg-surface-hover');
    });

    it('darkens the close campaign button under the mouse pointer', () => {
        renderComponent(createMockPageData(buildCampaignDetail({
            _templates: {closeCampaign: mockHalFormsTemplate({title: 'Uzavřít kampaň', method: 'POST'})},
        })));

        expect(screen.getByRole('button', {name: /uzavřít kampaň/i})).toHaveClass('hover:bg-danger-subtle');
    });

    it('opens the change deadline dialog and submits to the template target', async () => {
        const user = userEvent.setup();
        renderComponent(createMockPageData(buildCampaignDetail({
            _templates: {
                changeDeadline: mockHalFormsTemplate({
                    title: 'Změnit uzávěrku', method: 'PATCH', target: '/api/fee-selection-campaigns/campaign-1', properties: [],
                }),
            },
        })));

        await user.click(screen.getByRole('button', {name: /změnit uzávěrku/i}));
        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Změnit uzávěrku');
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/fee-selection-campaigns/campaign-1');
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        expect(screen.getByTestId('toast')).toHaveTextContent('Změnit uzávěrku — úspěšně uloženo');
    });

    it('opens the close campaign dialog and submits to the template target on confirm', async () => {
        const user = userEvent.setup();
        renderComponent(createMockPageData(buildCampaignDetail({
            _templates: {
                closeCampaign: mockHalFormsTemplate({
                    title: 'Uzavřít kampaň', method: 'POST', target: '/api/fee-selection-campaigns/campaign-1/close', properties: [],
                }),
            },
        })));

        await user.click(screen.getByRole('button', {name: /uzavřít kampaň/i}));
        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Uzavřít kampaň');
        await user.click(within(screen.getByRole('dialog')).getByRole('button', {name: 'Uzavřít kampaň'}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/fee-selection-campaigns/campaign-1/close');
        expect((writeCalls()[0][1] as RequestInit).method).toBe('POST');
        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    });
});
