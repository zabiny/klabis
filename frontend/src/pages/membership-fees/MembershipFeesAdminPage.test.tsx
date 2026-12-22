import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {MembershipFeesAdminPage} from './MembershipFeesAdminPage';
import {HalRouteContext} from '../../contexts/halRouteContext.ts';
import {HalFormProvider} from '../../contexts/HalFormContext.tsx';
import {halRouteValue, stubFetch, createTestQueryClient} from '../../__mocks__/halDialogTest.tsx';
import type {HalResponse} from '../../api';

const selfLink = {href: '/api/membership-fee-types'};
const activeCampaignLink = {href: '/api/fee-selection-campaigns/campaign-1'};
const pastCampaignsLink = {href: '/api/fee-selection-campaigns?status=closed'};

const publishYearTemplate = {
    method: 'POST' as const,
    target: '/api/fee-selection-campaigns',
    properties: [{name: 'year', type: 'number', required: true}],
};

const campaignDetail = {
    year: 2025,
    votingDeadline: '2025-03-31',
    _links: {self: activeCampaignLink},
};

const activeCampaignHeading = 'Aktivní kampaň';
const campaignGroupsHeading = 'Skupiny';
const typeCatalogHeading = 'Katalog typů členského příspěvku';
const pastCampaignsHeading = 'Minulé kampaně';
const allSectionHeadings = [activeCampaignHeading, campaignGroupsHeading, typeCatalogHeading, pastCampaignsHeading];

const renderPage = (resourceData: HalResponse) =>
    render(
        <QueryClientProvider client={createTestQueryClient()}>
            <MemoryRouter initialEntries={['/membership-fee-types']}>
                <HalFormProvider>
                    <HalRouteContext.Provider value={{
                        ...halRouteValue(resourceData, '/membership-fee-types'),
                        getResourceLink: () => selfLink,
                    }}>
                        <MembershipFeesAdminPage/>
                    </HalRouteContext.Provider>
                </HalFormProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );

describe('MembershipFeesAdminPage', () => {
    beforeEach(() => {
        stubFetch(url => url.endsWith('/campaign-1') ? campaignDetail : {});
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('renders page heading "Členské příspěvky"', () => {
        renderPage({_links: {self: selfLink}});
        expect(screen.getByRole('heading', {level: 1, name: /členské příspěvky/i})).toBeInTheDocument();
    });

    it.each<[string, HalResponse['_links'], string[]]>([
        ['no campaign links', {self: selfLink}, [typeCatalogHeading]],
        ['the pastCampaigns link', {self: selfLink, pastCampaigns: pastCampaignsLink},
            [typeCatalogHeading, pastCampaignsHeading]],
        ['the activeCampaign and pastCampaigns links',
            {self: selfLink, activeCampaign: activeCampaignLink, pastCampaigns: pastCampaignsLink},
            allSectionHeadings],
    ])('renders the sections offered by %s', async (_title, links, expected) => {
        renderPage({_links: links});

        for (const name of expected) {
            expect(await screen.findByRole('heading', {name})).toBeInTheDocument();
        }
        for (const name of allSectionHeadings.filter(heading => !expected.includes(heading))) {
            expect(screen.queryByRole('heading', {name})).not.toBeInTheDocument();
        }
    });

    it('renders publishYear button when there is no active campaign', () => {
        renderPage({_links: {self: selfLink}, _templates: {publishYear: publishYearTemplate}});
        expect(screen.getByRole('button', {name: /vypsat kampaň/i})).toBeInTheDocument();
    });

    it('does not render publishYear button when activeCampaign link exists', async () => {
        renderPage({
            _links: {self: selfLink, activeCampaign: activeCampaignLink},
            _templates: {publishYear: publishYearTemplate},
        });

        expect(await screen.findByRole('heading', {name: campaignGroupsHeading})).toBeInTheDocument();
        expect(screen.queryByRole('button', {name: /vypsat kampaň/i})).not.toBeInTheDocument();
    });
});
