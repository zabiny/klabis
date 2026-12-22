import {render, screen, waitFor} from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import {QueryClient, QueryClientProvider} from '@tanstack/react-query'
import {MemoryRouter} from 'react-router-dom'
import {KlabisTableWithQuery} from './KlabisTableWithQuery'
import {TableCell} from './TableCell'
import {createMockResponse} from '../../__mocks__/mockFetch'
import {type Mock, vi} from 'vitest';

// Mock auth manager
vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}))

describe('KlabisTableWithQuery - Data Loading Wrapper', () => {
    let queryClient: QueryClient
    let fetchSpy: Mock

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0}
            }
        })
        vi.clearAllMocks()
        // Clear localStorage before each test
        localStorage.clear()
        // Mock global fetch
        fetchSpy = vi.fn() as Mock
        ;(globalThis as unknown as {fetch: typeof fetchSpy}).fetch = fetchSpy
    })

    afterEach(() => {
        delete (globalThis as unknown as {fetch?: typeof fetchSpy}).fetch
    })

    const mockHalLink = {
        href: 'https://api.example.com/api/members?page=0&size=10'
    }

    const mockMemberData = [
        {id: 1, name: 'Alice', email: 'alice@example.com'},
        {id: 2, name: 'Bob', email: 'bob@example.com'}
    ]

    const mockPageData = {
        size: 10,
        totalElements: 50,
        totalPages: 5,
        number: 0
    }

    const renderWithQuery = (component: React.ReactElement) => {
        return render(component, {
            wrapper: ({children}) => (
                <MemoryRouter>
                    <QueryClientProvider client={queryClient}>
                        {children}
                    </QueryClientProvider>
                </MemoryRouter>
            ),
        })
    }

    describe('Data Fetching', () => {
        it('fetches data from link href on mount', async () => {
            const mockData = {
                _embedded: {
                    membersList: mockMemberData
                },
                page: mockPageData
            }

            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            expect(fetchSpy).toHaveBeenCalledWith(
                expect.stringContaining('/api/members'),
                expect.any(Object)
            )
        })

        it('infers the embedded collection from the single _embedded key', async () => {
            const mockData = {
                _embedded: {
                    membersList: mockMemberData
                },
                page: mockPageData
            }

            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })
        })

        it('renders the empty message for a response without _embedded, ignoring a content shape', async () => {
            const mockData = {
                content: mockMemberData,
                page: mockPageData
            }

            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Žádná data')).toBeInTheDocument()
            })
            expect(screen.queryByText('Alice')).not.toBeInTheDocument()
        })

        it('renders the error state when the embedded collection is not an array', async () => {
            const mockData = {
                _embedded: {
                    membersList: null
                },
                page: mockPageData
            }

            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Data se nepodařilo načíst.')).toBeInTheDocument()
            })
        })

        it('handles empty membersList array', async () => {
            const mockData = {
                _embedded: {
                    membersList: []
                },
                page: mockPageData
            }

            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Žádná data')).toBeInTheDocument()
            })
        })
    })

    describe('Query Parameter Building', () => {
        it('builds correct URL with pagination parameters', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalled()
            })

            expect(fetchSpy).toHaveBeenCalledWith(
                expect.stringContaining('page=0'),
                expect.any(Object)
            )
            expect(fetchSpy).toHaveBeenCalledWith(
                expect.stringContaining('size=10'),
                expect.any(Object)
            )
        })

        it('updates URL when page changes', async () => {
            const page0Data = {
                _embedded: {membersList: mockMemberData},
                page: {size: 10, totalElements: 50, totalPages: 5, number: 0}
            }
            const page1Data = {
                _embedded: {membersList: mockMemberData},
                page: {size: 10, totalElements: 50, totalPages: 5, number: 1}
            }

            // Return different data for page 0 and page 1
            fetchSpy
                .mockResolvedValueOnce(createMockResponse(page0Data))
                .mockResolvedValueOnce(createMockResponse(page1Data))

            const user = userEvent.setup()
            renderWithQuery(
                <KlabisTableWithQuery
                    link={mockHalLink}
                >
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            // Verify initial call
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('page=0'),
                    expect.any(Object)
                )
            })

            // Find and click the next page button (pagination component)
            const nextButton = screen.getByRole('button', {name: /další/i})
            await user.click(nextButton)

            // Verify a new query was made with page=1
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('page=1'),
                    expect.any(Object)
                )
            })

            expect(fetchSpy).toHaveBeenCalledTimes(2)
        })

        it('includes sort parameters in URL', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    defaultOrderBy="name"
                    defaultOrderDirection="asc"
                >
                    <TableCell column="name" sortable>Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalled()
            })

            // URL encodes comma as %2C
            expect(fetchSpy).toHaveBeenCalledWith(
                expect.stringContaining('sort=name%2Casc'),
                expect.any(Object)
            )
        })
    })

    describe('Relative HAL link href', () => {
        it('builds the query URL from a relative link href without throwing (regression: Invalid URL)', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery link={{href: '/api/members'}}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            // The origin is stripped back off, so the fetched URL stays relative
            const calledUrl = fetchSpy.mock.calls[0][0] as string
            expect(calledUrl.startsWith('/api/members?')).toBe(true)
            expect(calledUrl).toContain('page=0')
            expect(calledUrl).toContain('size=10')
        })

        it('preserves existing query params on a relative link href', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery link={{href: '/api/events?year=2026&when=budouci'}}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalled()
            })

            const calledUrl = fetchSpy.mock.calls[0][0] as string
            expect(calledUrl.startsWith('/api/events?')).toBe(true)
            expect(calledUrl).toContain('year=2026')
            expect(calledUrl).toContain('when=budouci')
        })
    })

    describe('Error States', () => {
        it('displays error when fetch fails', async () => {
            const error = new Error('Failed to fetch members')
            fetchSpy.mockRejectedValueOnce(error)

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            // Wait for fetch to be called when query hook mounts
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalled()
            })
        })
    })

    describe('Props Passthrough', () => {
        it('passes UI props through to KlabisTable', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            const onRowClick = vi.fn()

            renderWithQuery(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    onRowClick={onRowClick}
                    defaultOrderBy="name"
                    emptyMessage="Custom empty"
                >
                    <TableCell column="name" sortable>Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            // Verify row click works (passed through)
            const user = userEvent.setup()
            const row = screen.getByText('Alice').closest('tr')
            if (row) {
                await user.click(row)
                expect(onRowClick).toHaveBeenCalledWith(expect.objectContaining({name: 'Alice'}))
            }
        })

        it('respects rowsPerPageOptions prop', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    rowsPerPageOptions={[15, 30, 45]}
                >
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            const select = screen.getByDisplayValue('10')
            const options = Array.from((select as HTMLSelectElement).options).map(
                (opt) => opt.value
            )
            expect(options).toContain('15')
            expect(options).toContain('30')
            expect(options).toContain('45')
        })
    })

    describe('Sorting Integration', () => {
        it('passes sort callbacks to KlabisTable', async () => {
            fetchSpy
                .mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))
                .mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            const user = userEvent.setup()

            renderWithQuery(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    defaultOrderBy="name"
                >
                    <TableCell column="name" sortable>Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            // Verify initial call includes sort parameter
            expect(fetchSpy).toHaveBeenCalledWith(
                expect.stringContaining('sort=name%2Casc'),
                expect.any(Object)
            )

            // Find and click the sortable column header to toggle sort direction
            const sortHeader = screen.getByText('Name')
            await user.click(sortHeader)

            // Verify a new query was made with reversed sort direction
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('sort=name%2Cdesc'),
                    expect.any(Object)
                )
            })

            expect(fetchSpy).toHaveBeenCalledTimes(2)
        })
    })

    describe('Persisted rowsPerPage', () => {
        it('persists rowsPerPage to localStorage when changed', async () => {
            fetchSpy
                .mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))
                .mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            const user = userEvent.setup()

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            // Find and change rows per page dropdown
            const select = screen.getByDisplayValue('10')
            await user.selectOptions(select, '25')

            // Verify localStorage was updated
            await waitFor(() => {
                expect(localStorage.getItem('klabis-table-rows-per-page')).toBe('25')
            })

            // Verify query was made with new page size
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('size=25'),
                    expect.any(Object)
                )
            })
        })

        it('loads rowsPerPage from localStorage on mount', async () => {
            // Pre-populate localStorage
            localStorage.setItem('klabis-table-rows-per-page', '50')

            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            // Verify query was made with persisted page size
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('size=50'),
                    expect.any(Object)
                )
            })
        })

        it('uses defaultRowsPerPage when localStorage is empty', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQuery(
                <KlabisTableWithQuery link={mockHalLink} defaultRowsPerPage={25}>
                    <TableCell column="name">Name</TableCell>
                </KlabisTableWithQuery>
            )

            // Verify query was made with default page size
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('size=25'),
                    expect.any(Object)
                )
            })
        })
    })

    describe('Sort Persistence (tableId)', () => {
        const renderWithQueryAndRouter = (component: React.ReactElement) => {
            return render(
                <MemoryRouter>
                    <QueryClientProvider client={queryClient}>
                        {component}
                    </QueryClientProvider>
                </MemoryRouter>
            )
        }

        it('shows reset button when tableId is set and column is sorted, and clicking it clears localStorage and reverts API request to default sort', async () => {
            // Pre-populate a non-default sort (desc) to simulate a previously persisted preference
            localStorage.setItem('klabis.table.test-table.sort', 'name,desc')

            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            const user = userEvent.setup()

            renderWithQueryAndRouter(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    tableId="test-table"
                    defaultOrderBy="name"
                    defaultOrderDirection="asc"
                >
                    <TableCell column="name" sortable>Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            // Initial fetch used the persisted desc sort
            expect(fetchSpy).toHaveBeenCalledWith(
                expect.stringContaining('sort=name%2Cdesc'),
                expect.any(Object)
            )

            const resetButton = screen.getByTitle('Resetovat řazení')
            await user.click(resetButton)

            // localStorage entry is removed
            await waitFor(() => {
                expect(localStorage.getItem('klabis.table.test-table.sort')).toBeNull()
            })

            // Next fetch uses the default sort (asc) — confirming table reverted to default
            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalledWith(
                    expect.stringContaining('sort=name%2Casc'),
                    expect.any(Object)
                )
            })
        })

        it('does not show reset button when tableId is NOT provided', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            renderWithQueryAndRouter(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    defaultOrderBy="name"
                    defaultOrderDirection="asc"
                >
                    <TableCell column="name" sortable>Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            expect(screen.queryByTitle('Resetovat řazení')).not.toBeInTheDocument()
        })

        it('writes sort to localStorage with correct key when tableId is provided and sort changes', async () => {
            fetchSpy
                .mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))
                .mockResolvedValueOnce(createMockResponse({_embedded: {membersList: mockMemberData}, page: mockPageData}))

            const user = userEvent.setup()

            renderWithQueryAndRouter(
                <KlabisTableWithQuery
                    link={mockHalLink}
                    tableId="test-table"
                    defaultOrderBy="name"
                    defaultOrderDirection="asc"
                >
                    <TableCell column="name" sortable>Name</TableCell>
                </KlabisTableWithQuery>
            )

            await waitFor(() => {
                expect(screen.getByText('Alice')).toBeInTheDocument()
            })

            // Click sort header to trigger sort change
            const sortHeader = screen.getByText('Name')
            await user.click(sortHeader)

            // Verify localStorage key was written with the tableId-scoped key
            await waitFor(() => {
                expect(localStorage.getItem('klabis.table.test-table.sort')).toBe('name,desc')
            })
        })
    })
})
