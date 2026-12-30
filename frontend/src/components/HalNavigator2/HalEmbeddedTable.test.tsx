import {HalEmbeddedTable} from './HalEmbeddedTable';
import {useHalPageData} from '../../hooks/useHalPageData';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {TableCell} from '../KlabisTable';
import {createTestQueryClient, stubFetch} from '../../__mocks__/halDialogTest.tsx';
import {type Mock, vi} from 'vitest';

// Mock the useHalPageData hook
vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const ROWS = [{id: 1, name: 'Alice'}, {id: 2, name: 'Bob'}];

const collection = (items: unknown[]) => ({
    _embedded: {items},
    page: {size: 10, totalElements: items.length, totalPages: items.length ? 1 : 0, number: 0},
});

describe('HalEmbeddedTable', () => {
    const mockGetResourceLink = vi.fn();
    let rows: unknown[];
    let fetchSpy: ReturnType<typeof stubFetch>['fetchSpy'];

    beforeEach(() => {
        vi.clearAllMocks();
        localStorage.clear();
        rows = ROWS;
        fetchSpy = stubFetch(() => collection(rows)).fetchSpy;
        mockGetResourceLink.mockReturnValue({href: '/api/test/resource'});
        (useHalPageData as Mock).mockReturnValue({
            isLoading: false,
            getResourceLink: mockGetResourceLink,
            navigateToResource: vi.fn(),
            refetch: vi.fn(),
        });
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    const renderTable = (props: Omit<React.ComponentProps<typeof HalEmbeddedTable>, 'children'> = {}) => render(
        <QueryClientProvider client={createTestQueryClient()}>
            <MemoryRouter>
                <HalEmbeddedTable {...props}>
                    <TableCell column="name">Name</TableCell>
                </HalEmbeddedTable>
            </MemoryRouter>
        </QueryClientProvider>
    );

    // The URL the table asked for, once its rows are on screen
    const requestedUrl = async () => {
        await screen.findByText('Alice');
        return new URL(fetchSpy.mock.calls[0][0], 'http://test');
    };

    const filterParams = (url: URL) => [...url.searchParams].filter(([name]) => name !== 'page' && name !== 'size');

    it('renders the table for the resource self link', async () => {
        renderTable();

        expect((await requestedUrl()).pathname).toBe('/api/test/resource');
        expect(screen.getByRole('table')).toBeInTheDocument();
        expect(screen.getByText('Bob')).toBeInTheDocument();
    });

    it('handles onRowClick callback', async () => {
        const user = userEvent.setup();
        const mockOnRowClick = vi.fn();

        renderTable({onRowClick: mockOnRowClick});
        await user.click(await screen.findByText('Alice'));

        expect(mockOnRowClick).toHaveBeenCalledWith(expect.objectContaining({id: 1, name: 'Alice'}));
    });

    it('displays empty message when collection has no data', async () => {
        rows = [];

        renderTable({emptyMessage: 'No items available'});

        expect(await screen.findByText('No items available')).toBeInTheDocument();
    });

    it('handles sorting when defaultOrderBy is provided', async () => {
        renderTable({defaultOrderBy: 'name', defaultOrderDirection: 'desc'});

        expect((await requestedUrl()).searchParams.getAll('sort')).toEqual(['name,desc']);
    });

    it('should display error message when self link is missing', () => {
        mockGetResourceLink.mockReturnValue(null);

        renderTable();

        const errorBox = screen.getByText('Data se nepodařilo načíst.');
        expect(errorBox).toBeInTheDocument();
        expect(screen.queryByText(/Self link not found/)).not.toBeInTheDocument();
    });

    it('appends extraParams to a relative self link without throwing (regression: Invalid URL)', async () => {
        mockGetResourceLink.mockReturnValue({href: '/api/events'});

        renderTable({extraParams: {year: '2026', when: 'budouci'}});

        const url = await requestedUrl();
        expect(url.pathname).toBe('/api/events');
        expect(filterParams(url)).toEqual([['year', '2026'], ['when', 'budouci']]);
    });

    it('supports multi-value extraParams on a relative self link', async () => {
        mockGetResourceLink.mockReturnValue({href: '/api/events'});

        renderTable({extraParams: {status: ['OPEN', 'CLOSED']}});

        const url = await requestedUrl();
        expect(url.pathname).toBe('/api/events');
        expect(filterParams(url)).toEqual([['status', 'OPEN'], ['status', 'CLOSED']]);
    });

    it('normalises an absolute self link to origin-relative when appending extraParams', async () => {
        mockGetResourceLink.mockReturnValue({href: 'https://api.example.com/api/events'});

        renderTable({extraParams: {year: '2026'}});

        await screen.findByText('Alice');
        expect(fetchSpy.mock.calls[0][0]).toMatch(/^\/api\/events\?/);
        expect(filterParams(await requestedUrl())).toEqual([['year', '2026']]);
    });

    it('drops the self link query when the current extraParams are empty', async () => {
        mockGetResourceLink.mockReturnValue({href: '/api/events?q=old'});

        renderTable({extraParams: {}});

        const url = await requestedUrl();
        expect(url.pathname).toBe('/api/events');
        expect(filterParams(url)).toEqual([]);
    });
});
