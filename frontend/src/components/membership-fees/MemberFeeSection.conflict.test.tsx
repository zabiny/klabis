import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {MemberFeeSection} from './MemberFeeSection';
import {createMockResponse} from '../../__mocks__/mockFetch';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 't', token_type: 'Bearer'})},
}));
vi.mock('../../contexts/toastContext', () => ({useToast: () => ({addToast: vi.fn()})}));

const SUMMARY_PATH = '/api/members/1/fee-summary';
const OPTIONS_PATH = '/api/fee-groups';
const CHOICE_PATH = '/api/members/1/fee-choice';

describe('MemberFeeSection refused with a concurrent update', () => {
    afterEach(() => vi.unstubAllGlobals());

    it('loads the current summary at once, as its form is never closed', async () => {
        let recommendedGroupId = 'g1';
        let summaryReads = 0;
        vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
            const path = url.split('?')[0];
            if (init?.method === 'OPTIONS') return createMockResponse(null, 200, {Allow: 'POST'});
            if (init?.method === 'POST') {
                recommendedGroupId = 'g2';
                return createMockResponse({type: '/errors/concurrent-update'}, 409, {'Content-Type': 'application/problem+json'});
            }
            if (path === OPTIONS_PATH) {
                return createMockResponse({_embedded: {groups: [{id: 'g1', name: 'Základ'}, {id: 'g2', name: 'Plný'}]}});
            }
            summaryReads += 1;
            return createMockResponse({
                votingOpen: true,
                recommendedGroupId,
                _links: {self: {href: SUMMARY_PATH}},
                _templates: {chooseFeeType: {
                    method: 'POST',
                    target: CHOICE_PATH,
                    properties: [{name: 'membershipFeeGroupId', type: 'MembershipFeeGroupChoice', options: {link: {href: OPTIONS_PATH}}}],
                }},
            });
        }));
        render(
            <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
                <MemoryRouter>
                    <MemberFeeSection feeSummaryHref={SUMMARY_PATH}/>
                </MemoryRouter>
            </QueryClientProvider>,
        );
        await screen.findByRole('radio', {name: /Základ/});

        await userEvent.click(screen.getByRole('button', {name: /Zvolit typ/}));

        await waitFor(() => expect(summaryReads).toBe(2));
        expect(screen.getByText(/Data mezitím změnil někdo jiný/)).toBeInTheDocument();
    });
});
