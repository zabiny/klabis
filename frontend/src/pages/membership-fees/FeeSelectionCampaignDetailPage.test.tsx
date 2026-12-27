import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {useHalPageData} from '../../hooks/useHalPageData';
import {FeeSelectionCampaignDetailPage} from './FeeSelectionCampaignDetailPage';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {makePageData} from '../../__mocks__/pageData';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn().mockReturnValue({data: undefined, error: null}),
}));

const campaignDetail: HalResponse = {
    id: 'campaign-1',
    year: 2025,
    votingDeadline: '2025-03-31',
    _links: {
        self: {href: '/api/fee-selection-campaigns/campaign-1'},
        levels: {href: '/api/fee-selection-campaigns/campaign-1/groups'},
    },
};

describe('FeeSelectionCampaignDetailPage', () => {
    it('renders the year heading, the back link and the campaign groups section', () => {
        vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: campaignDetail}));
        render(
            <MemoryRouter initialEntries={['/administration/fee-selection-campaigns/campaign-1']}>
                <FeeSelectionCampaignDetailPage/>
            </MemoryRouter>
        );

        expect(screen.getByRole('heading', {name: /2025/i})).toBeInTheDocument();
        expect(screen.getByRole('link', {name: '← Členské příspěvky'})).toHaveAttribute('href', '/membership-fee-types');
        expect(screen.getByRole('heading', {name: /skupiny/i})).toBeInTheDocument();
    });
});
