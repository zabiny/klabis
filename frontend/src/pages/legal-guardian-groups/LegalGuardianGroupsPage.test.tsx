import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import {QueryWrapper} from '../../__mocks__/queryWrapper.tsx';
import {stubFetch} from '../../__mocks__/halDialogTest.tsx';
import {labels} from '../../localization';
import {LegalGuardianGroupsPage} from './LegalGuardianGroupsPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));

const resource: HalResponse = {
    _links: {self: {href: 'http://localhost/api/legal-guardian-groups'}},
    _embedded: {legalGuardianGroupSummaryResponseList: [{
        name: 'Rodina Kratochvílových',
        guardians: [{firstName: 'Ondřej', lastName: 'Kratochvíl'}, {firstName: 'Lenka', lastName: 'Kratochvílová'}],
        minorCount: 2,
        _links: {self: {href: 'http://localhost/api/legal-guardian-groups/g-1'}},
    }]},
    page: {size: 10, totalElements: 1, totalPages: 1, number: 0},
};

const renderPage = () => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData: resource,
        getResourceLink: () => ({href: '/api/legal-guardian-groups'}),
    }));
    render(
        <QueryWrapper>
            <MemoryRouter>
                <LegalGuardianGroupsPage/>
            </MemoryRouter>
        </QueryWrapper>
    );
};

describe('LegalGuardianGroupsPage', () => {
    beforeEach(() => {
        // the table loads its rows from the self link of the page resource
        stubFetch(() => resource);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('renders heading and the group table without a create button', async () => {
        renderPage();
        expect(screen.getByRole('heading', {name: 'Zákonní zástupci'})).toBeInTheDocument();
        const table = await screen.findByRole('table');
        expect(await within(table).findByText('Rodina Kratochvílových')).toBeInTheDocument();
        // no button beyond those of the table itself and its pagination
        expect(screen.queryAllByRole('button').filter(button => !table.contains(button)).map(b => b.textContent)).toEqual(['←← Předchozí', '→Další →']);
        expect(screen.queryByRole('button', {name: /přidat|vytvořit|založit|nová/i})).not.toBeInTheDocument();
    });

    it('shows guardian names column between name and minor count', async () => {
        renderPage();
        const table = await screen.findByRole('table');
        await within(table).findByText('Rodina Kratochvílových');
        // the default sort marks its column with an arrow
        const headers = within(table).getAllByRole('columnheader').map(header => header.textContent?.replace('↑', ''));
        expect(headers).toEqual([labels.fields.name, 'Zástupci', labels.fields.minorCount]);
        expect(within(table).getByRole('cell', {name: 'Ondřej Kratochvíl, Lenka Kratochvílová'})).toBeInTheDocument();
    });
});
