import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useHalPageData} from '../../hooks/useHalPageData';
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
