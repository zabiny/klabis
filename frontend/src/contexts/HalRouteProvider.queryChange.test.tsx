import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {Link, MemoryRouter, Route, Routes, useSearchParams} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {type Mock, vi} from 'vitest';
import {HalRouteProvider} from './HalRouteContext';
import {HalPageGate} from '../pages/HalPageGate';
import {FulltextSearchInput} from '../components/UI/FulltextSearchInput';
import {createMockResponse} from '../__mocks__/mockFetch';
import {mockHalResponse} from '../__mocks__/halData';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const FilteredPage = () => {
    const [searchParams, setSearchParams] = useSearchParams();

    return (
        <HalPageGate<{name: string}> loading={<div>Loading</div>}>
            {resource => (
                <>
                    <h1>{resource.name}</h1>
                    <FulltextSearchInput
                        value={searchParams.get('q') ?? ''}
                        onChange={q => setSearchParams({q})}
                        placeholder="Search"
                        ariaLabel="Search"
                    />
                    <Link to="/events">To events</Link>
                </>
            )}
        </HalPageGate>
    );
};

describe('HalRouteProvider while the URL query changes', () => {
    let fetchSpy: Mock;

    const renderApp = () => render(
        <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}})}>
            <MemoryRouter initialEntries={['/members']}>
                <HalRouteProvider>
                    <Routes>
                        <Route path="/members" element={<FilteredPage/>}/>
                        <Route path="/events" element={<FilteredPage/>}/>
                    </Routes>
                </HalRouteProvider>
            </MemoryRouter>
        </QueryClientProvider>,
    );

    const typeFilterAndAwaitRequest = async (text: string) => {
        const input = await screen.findByRole('textbox', {name: 'Search'});
        await userEvent.type(input, text);
        await waitFor(() => expect(fetchSpy).toHaveBeenCalledTimes(2));
        return input;
    };

    beforeEach(() => {
        fetchSpy = vi.fn()
            .mockResolvedValueOnce(createMockResponse(mockHalResponse({name: 'Members list'})))
            .mockReturnValue(new Promise(() => {}));
        vi.stubGlobal('fetch', fetchSpy);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('keeps the page content and the filter input mounted with its value and focus', async () => {
        renderApp();

        const input = await typeFilterAndAwaitRequest('nov');

        expect(screen.getByRole('heading', {name: 'Members list'})).toBeInTheDocument();
        expect(screen.getByRole('textbox', {name: 'Search'})).toBe(input);
        expect(input).toHaveValue('nov');
        expect(input).toHaveFocus();
    });

    it('shows the loading state, not the previous page, when another path is opened during a filter request', async () => {
        renderApp();
        await typeFilterAndAwaitRequest('nov');

        await userEvent.click(screen.getByRole('link', {name: 'To events'}));

        expect(screen.getByText('Loading')).toBeInTheDocument();
        expect(screen.queryByRole('heading', {name: 'Members list'})).not.toBeInTheDocument();
    });
});
