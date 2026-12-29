import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {makePageData} from '../../__mocks__/pageData';
import {HalFormProvider} from '../../contexts/HalFormContext.tsx';
import {TrainingGroupsPage} from './TrainingGroupsPage';
import type {HalResponse} from '../../api';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn().mockReturnValue({data: undefined, error: null}),
}));

const renderPage = (resourceData: HalResponse) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData,
        getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost/api/training-groups'}),
    }));
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/training-groups']}>
                <HalFormProvider>
                    <TrainingGroupsPage/>
                </HalFormProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('TrainingGroupsPage', () => {
    it('renders the group list for a loaded resource', () => {
        renderPage({_links: {self: {href: 'http://localhost/api/training-groups'}}});

        expect(screen.getByRole('heading', {name: 'Tréninkové skupiny', level: 1})).toBeInTheDocument();
        expect(screen.getByText('Název')).toBeInTheDocument();
    });

    it.each([
        {
            title: 'shows',
            state: 'present',
            expected: true,
            extra: {_templates: {createTrainingGroup: {method: 'POST', properties: []}}},
        },
        {
            title: 'hides',
            state: 'absent',
            expected: false,
            extra: {_embedded: {trainingGroupSummaryResponseList: [{id: 'g1', name: 'Žáci', _links: {self: {href: '/api/training-groups/g1'}}}]}},
        },
    ])('$title the create action when the createTrainingGroup template is $state', ({expected, extra}) => {
        renderPage({_links: {self: {href: 'http://localhost/api/training-groups'}}, ...extra} as HalResponse);

        expect(screen.queryByRole('button', {name: 'Vytvořit tréninkovou skupinu'}) !== null).toBe(expected);
    });
});

describe('TrainingGroupsPage trainers', () => {
    it('names the trainers of each group from their member links', () => {
        const self = {href: 'http://localhost/api/training-groups'};
        const groups = {
            _embedded: {trainingGroupSummaryResponseList: [{
                id: 'g1',
                name: 'Žáci',
                trainers: [
                    {memberId: 'm1', _links: {member: {href: '/api/members/m1'}}},
                    {memberId: 'm2', _links: {member: {href: '/api/members/m2'}}},
                ],
                _links: {self: {href: '/api/training-groups/g1'}},
            }]},
            page: {totalElements: 1, totalPages: 1, size: 20, number: 0},
            _links: {self},
        };
        const members: Record<string, object> = {
            m1: {firstName: 'Jan', lastName: 'Novák'},
            m2: {firstName: 'Eva', lastName: 'Svobodová'},
        };
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string) => ({
            data: members[url?.match(/members\/(\w+)/)?.[1] ?? ''] ?? groups,
            error: null,
        })) as unknown as typeof useAuthorizedQuery);

        renderPage({_links: {self}});

        expect(screen.getByRole('columnheader', {name: 'Trenéři'})).toBeInTheDocument();
        expect(screen.getAllByRole('link', {name: 'Jan Novák'})[0]).toHaveAttribute('href', '/members/m1');
        expect(screen.getAllByRole('link', {name: 'Eva Svobodová'})[0]).toHaveAttribute('href', '/members/m2');
    });
});
