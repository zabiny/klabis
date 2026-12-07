import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {makePageData} from '../../__mocks__/pageData';
import type {HalResponse} from '../../api';
import {TagsPage} from './TagsPage';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn().mockReturnValue({data: undefined, error: null}),
    useAuthorizedMutation: vi.fn().mockReturnValue({mutate: vi.fn(), isPending: false, error: null}),
}));

const tag = (overrides?: Record<string, unknown>) => ({
    id: 'tag-1',
    name: 'Dorost',
    sourceKind: 'TRAINING_GROUP',
    objectTypes: ['EVENT', 'CALENDAR_ITEM'],
    ...overrides,
});

const renderPage = (tags: unknown[]) => {
    const resourceData: HalResponse = {
        _links: {self: {href: 'http://localhost/api/tags'}},
        _embedded: {tagResponseList: tags},
    };
    vi.mocked(useAuthorizedQuery).mockReturnValue({data: resourceData, error: null} as unknown as ReturnType<typeof useAuthorizedQuery>);
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData,
        getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost/api/tags'}),
    }));
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/tags']}>
                <TagsPage/>
            </MemoryRouter>
        </QueryClientProvider>,
    );
};

describe('TagsPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('renders page title and column headers', () => {
        renderPage([]);

        expect(screen.getByRole('heading', {name: 'Štítky'})).toBeInTheDocument();
        expect(screen.getByText('Název')).toBeInTheDocument();
        expect(screen.getByText('Zdroj')).toBeInTheDocument();
        expect(screen.getByText('Lze přiřadit k')).toBeInTheDocument();
    });

    it('lists tags with source and object types worded in Czech', () => {
        renderPage([tag(), tag({id: 'tag-2', name: 'Žáci', objectTypes: ['EVENT']})]);

        expect(screen.getByText('Dorost')).toBeInTheDocument();
        expect(screen.getByText('Žáci')).toBeInTheDocument();
        expect(screen.getAllByText('Tréninková skupina')).toHaveLength(2);
        expect(screen.getByText('Akce, Kalendář')).toBeInTheDocument();
        expect(screen.getByText('Akce')).toBeInTheDocument();
    });

    it('offers no create, rename or delete action', () => {
        renderPage([tag()]);

        expect(screen.queryByRole('button', {name: /přidat|vytvořit|přejmenovat|upravit|smazat|odstranit/i})).not.toBeInTheDocument();
    });
});
