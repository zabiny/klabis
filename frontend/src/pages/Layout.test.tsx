import {fireEvent, render, screen, waitFor, within} from '@testing-library/react'
import {MemoryRouter} from 'react-router-dom'
import {QueryClient, QueryClientProvider} from '@tanstack/react-query'
import Layout from './Layout'
import {HalRouteProvider} from '../contexts/HalRouteContext'
import {vi} from 'vitest';
import * as RootNavigationModule from '../hooks/useRootNavigation'
import type {NavigationItem} from '../hooks/useRootNavigation'
import * as AuthContextModule from '../contexts/authContext'
import {AdminModeProvider} from "../contexts/AdminModeContext.tsx";

// Mock useRootNavigation hook to avoid API calls
vi.mock('../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn(),
    useRootLinkHref: vi.fn().mockReturnValue({data: undefined}),
}))

vi.mock('../hooks/useIsAdmin', () => ({
    useIsAdmin: () => ({isAdmin: false, isLoading: false}),
}))

// Mock useAuth hook
vi.mock('../contexts/AuthContext2', async () => {
    const actual = await vi.importActual('../contexts/AuthContext2')
    return {
        ...actual,
    }
})

vi.mock('../contexts/authContext', async () => {
    const actual = await vi.importActual('../contexts/authContext')
    return {
        ...actual,
        useAuth: vi.fn(),
    }
})

// Mock ThemeToggle component
vi.mock('../components/ThemeToggle/ThemeToggle', () => ({
    ThemeToggle: () => <div data-testid="theme-toggle">Theme Toggle</div>,
}))

// Mock useTheme hook
vi.mock('../theme/ThemeContext', () => ({
    useTheme: () => ({theme: 'light', toggleTheme: vi.fn()}),
}))

const mockMatchMedia = (isLargeScreen: boolean) => {
    window.matchMedia = vi.fn().mockImplementation((query: string) => ({
        matches: query === '(min-width: 768px)' ? isLargeScreen : false,
        media: query,
        onchange: null,
        addListener: vi.fn(),
        removeListener: vi.fn(),
        addEventListener: vi.fn(),
        removeEventListener: vi.fn(),
        dispatchEvent: vi.fn(),
    })) as unknown as typeof window.matchMedia
}

const useRootNavigation = vi.mocked(RootNavigationModule.useRootNavigation)
const useRootLinkHref = vi.mocked(RootNavigationModule.useRootLinkHref)
const useAuth = vi.mocked(AuthContextModule.useAuth)

// Helper to create a complete UseQueryResult mock
function createMockQueryResult<T>(data: T | null = null, overrides: Record<string, unknown> = {}) {
    return {
        data,
        isLoading: false,
        isError: false,
        isPending: false,
        error: null,
        status: 'success' as const,
        fetchStatus: 'idle' as const,
        isFetched: true,
        isStale: false,
        isFetching: false,
        isPlaceholderData: false,
        isRefetching: false,
        refetch: vi.fn(),
        failureCount: 0,
        failureReason: null,
        errorUpdateCount: 0,
        errorUpdatedAt: null,
        dataUpdatedAt: Date.now(),
        ...overrides,
    } as unknown as import('@tanstack/react-query').UseQueryResult<T | undefined, import('../api/authorizedFetch').ApiError>;
}

describe('Layout - Responsive Sidebar', () => {
    let queryClient: QueryClient

    beforeEach(() => {
        // Clear mocks first, before setting up new ones
        vi.clearAllMocks()
        useRootLinkHref.mockReturnValue({data: undefined} as never)

        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        })

        // Mock useRootNavigation to return menu items
        useRootNavigation.mockReturnValue(
            createMockQueryResult([
                {rel: 'members', href: '/members', label: 'Members', section: 'main'},
                {rel: 'events', href: '/events', label: 'Events', section: 'main'},
                {rel: 'profile', href: '/members/member-uuid-1', label: 'profile', section: 'personal'},
            ])
        )

        // Mock useAuth
        useAuth.mockReturnValue({
            isAuthenticated: true,
            login: vi.fn(),
            isLoading: false,
            getUser: vi.fn().mockReturnValue({
                id: 'user-1',
                firstName: 'John',
                lastName: 'Doe',
                userName: '12345',
                memberId: 'member-uuid-1',
            }),
            logout: vi.fn(),
        })
    })

    /** A page without a menu destination, on which the mobile bottom navigation shows its default items. */
    const PAGE_WITHOUT_DESTINATION = '/notifications'

    const renderLayout = (path = '/') => {
        return render(
            <QueryClientProvider client={queryClient}>
                <AdminModeProvider>
                <MemoryRouter initialEntries={[path]}>
                    <HalRouteProvider>
                        <Layout/>
                    </HalRouteProvider>
                </MemoryRouter>
                </AdminModeProvider>
            </QueryClientProvider>,
        )
    }

    describe('Desktop sidebar', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('should render sidebar on large screens', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
            })

            const sidebar = screen.getByRole('complementary')
            expect(sidebar).toBeInTheDocument()
        })

        it('should not render bottom navigation on large screens', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
            })

            const bottomNav = screen.queryByRole('navigation', {name: /navigace/i})
            expect(bottomNav).not.toBeInTheDocument()
        })

        it('should render sidebar with menu items', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
                expect(screen.getByText('Events')).toBeInTheDocument()
            })
        })
    })

    describe('Notification bell', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('is shown when the root carries the notification feed', async () => {
            useRootLinkHref.mockImplementation(((rel: string) => ({
                data: rel === 'notificationFeed' ? '/api/notifications/feed' : undefined,
            })) as never)
            renderLayout()

            expect(await screen.findByRole('link', {name: 'Notifikace'})).toHaveAttribute('href', '/notifications')
        })

        it('is hidden without the notification feed link', async () => {
            renderLayout()

            await screen.findByText('Members')
            expect(screen.queryByRole('link', {name: 'Notifikace'})).not.toBeInTheDocument()
        })
    })

    describe('Mobile bottom navigation', () => {
        beforeEach(() => {
            mockMatchMedia(false)
        })

        it('should render bottom navigation on small screens', async () => {
            renderLayout(PAGE_WITHOUT_DESTINATION)

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
            })

            const bottomNav = screen.getByRole('navigation', {name: /navigace/i})
            expect(bottomNav).toBeInTheDocument()
        })

        it('should not render sidebar on small screens', async () => {
            renderLayout(PAGE_WITHOUT_DESTINATION)

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
            })

            const sidebar = screen.queryByRole('complementary')
            expect(sidebar).not.toBeInTheDocument()
        })

        it('leaves administration entries out of the bottom navigation', () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'members', href: '/members', label: 'Members', section: 'main'},
                    {rel: 'application-management', href: '/application-management', label: 'Správa aplikace', section: 'admin'},
                ])
            )

            renderLayout(PAGE_WITHOUT_DESTINATION)

            expect(screen.getByRole('link', {name: 'Members'})).toBeInTheDocument()
            expect(screen.queryByRole('link', {name: 'Správa aplikace'})).not.toBeInTheDocument()
        })

        it('has the theme switch and logout in "Více", not in the top bar', () => {
            renderLayout(PAGE_WITHOUT_DESTINATION)

            expect(screen.queryByTestId('theme-toggle')).not.toBeInTheDocument()
            expect(screen.queryByRole('button', {name: 'Odhlásit'})).not.toBeInTheDocument()

            fireEvent.click(screen.getByRole('button', {name: 'Více'}))

            const panel = within(screen.getByRole('dialog', {name: 'Více'}))
            expect(panel.getByTestId('theme-toggle')).toBeInTheDocument()
            expect(panel.getByRole('button', {name: 'Odhlásit'})).toBeInTheDocument()
        })

        it('should render menu items in bottom navigation', async () => {
            renderLayout(PAGE_WITHOUT_DESTINATION)

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
                expect(screen.getByText('Events')).toBeInTheDocument()
            })
        })
    })

    describe('Sidebar menu items (desktop)', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('should render menu items from useRootNavigation', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Members')).toBeInTheDocument()
                expect(screen.getByText('Events')).toBeInTheDocument()
            })
        })

        it('should display loading state when menu is loading', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([], {isLoading: true, status: 'pending', isPending: true})
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Načítání menu...')).toBeInTheDocument()
            })
        })

        it('should display error state when menu fails to load', async () => {
            const error = new Error('Failed to load menu')
            useRootNavigation.mockReturnValue(
                createMockQueryResult([], {isLoading: false, error: error, status: 'error', isError: true})
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Chyba při načítání menu: Došlo k neočekávané chybě. Zkuste to prosím znovu.')).toBeInTheDocument()
            })
        })

        it('should display no menu items message when list is empty', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([])
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Žádné položky menu nejsou dostupné')).toBeInTheDocument()
            })
        })
    })

    describe('Logo', () => {
        it('changes colour under the mouse pointer', () => {
            mockMatchMedia(true)
            renderLayout()

            expect(screen.getByRole('heading', {name: 'Klabis'}))
                .toHaveClass('group-hover:text-link')
        })
    })

    describe('Header and user info', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('should display user name in header', async () => {
            renderLayout()

            // Wait for user data to be loaded via async getUser call
            await waitFor(() => {
                // Look for the full name text content, not exact match
                const userButton = screen.getByRole('button', {name: /John/i})
                expect(userButton).toBeInTheDocument()
            }, {timeout: 3000})
        })

        it('should render theme toggle', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByTestId('theme-toggle')).toBeInTheDocument()
            })
        })

        it('should render logout button', async () => {
            renderLayout()

            expect(screen.getByRole('button', {name: 'Odhlásit'})).toBeInTheDocument()
        })

        it('should call logout when logout button is clicked', async () => {
            const mockLogout = vi.fn()
            useAuth.mockReturnValue({
                isAuthenticated: true,
                login: vi.fn(),
                isLoading: false,
                getUser: vi.fn().mockReturnValue({
                    id: 'user-1',
                    firstName: 'John',
                    lastName: 'Doe',
                    userName: '12345',
                    memberId: 'member-uuid-1',
                }),
                logout: mockLogout,
            })

            renderLayout()

            // Wait for user details to load
            await waitFor(() => {
                const userButton = screen.getByRole('button', {name: /John/i})
                expect(userButton).toBeInTheDocument()
            }, {timeout: 3000})

            fireEvent.click(screen.getByRole('button', {name: 'Odhlásit'}))

            expect(mockLogout).toHaveBeenCalled()
        })
    })

    describe('Desktop sidebar — two-section rendering', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('renders both main heading and Administrace heading when both sections are present, and groups items correctly', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                    {rel: 'training-groups', href: '/training-groups', label: 'Tréninkové skupiny', section: 'admin'},
                    {rel: 'category-presets', href: '/category-presets', label: 'Šablony', section: 'admin'},
                    {rel: 'legalGuardianGroups', href: '/legal-guardian-groups', label: 'Zákonní zástupci', section: 'admin'},
                ])
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Akce')).toBeInTheDocument()
            })

            expect(screen.getByText('Administrace')).toBeInTheDocument()
            expect(screen.getByText('Akce')).toBeInTheDocument()
            expect(screen.getByText('Tréninkové skupiny')).toBeInTheDocument()
            expect(screen.getByText('Šablony')).toBeInTheDocument()
            expect(screen.getByText('Zákonní zástupci')).toBeInTheDocument()
        })

        it('renders only the main heading and no Administrace heading when there are no admin items', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                    {rel: 'members', href: '/members', label: 'Členové', section: 'main'},
                ])
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Akce')).toBeInTheDocument()
            })

            expect(screen.queryByText('Administrace')).not.toBeInTheDocument()
        })

        it('renders both main heading (empty) and Administrace heading when only admin items are present', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'training-groups', href: '/training-groups', label: 'Tréninkové skupiny', section: 'admin'},
                ])
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Tréninkové skupiny')).toBeInTheDocument()
            })

            expect(screen.getByText('Administrace')).toBeInTheDocument()
        })

        it('renders items within each section in the order they came from the hook', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'members', href: '/members', label: 'Členové', section: 'main'},
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                    {rel: 'legalGuardianGroups', href: '/legal-guardian-groups', label: 'Zákonní zástupci', section: 'admin'},
                    {rel: 'training-groups', href: '/training-groups', label: 'Tréninkové skupiny', section: 'admin'},
                ])
            )

            renderLayout()

            await waitFor(() => {
                expect(screen.getByText('Členové')).toBeInTheDocument()
            })

            const sidebar = screen.getByRole('complementary')
            const navLinks = sidebar.querySelectorAll('a')
            const linkTexts = Array.from(navLinks).map(a => a.textContent?.trim())

            const membersIdx = linkTexts.findIndex(t => t === 'Členové')
            const eventsIdx = linkTexts.findIndex(t => t === 'Akce')
            const familyIdx = linkTexts.findIndex(t => t === 'Zákonní zástupci')
            const trainingIdx = linkTexts.findIndex(t => t === 'Tréninkové skupiny')

            expect(membersIdx).toBeLessThan(eventsIdx)
            expect(familyIdx).toBeLessThan(trainingIdx)
            expect(eventsIdx).toBeLessThan(familyIdx)
        })
    })

    describe('Settings menu entry', () => {
        const settingsItems = () => createMockQueryResult<NavigationItem[]>([
            {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
            {rel: 'settings', href: '/settings/notifications', label: 'Nastavení', section: 'main'},
        ])

        it('is shown in the desktop menu', async () => {
            mockMatchMedia(true)
            useRootNavigation.mockReturnValue(settingsItems())
            renderLayout()

            expect(await screen.findByRole('link', {name: 'Nastavení'})).toHaveAttribute('href', '/settings/notifications')
        })

        it('has no "Domů" beside it, the logo leads home', async () => {
            mockMatchMedia(true)
            useRootNavigation.mockReturnValue(settingsItems())
            renderLayout()

            await screen.findByRole('link', {name: 'Nastavení'})
            expect(screen.queryByRole('link', {name: 'Domů'})).not.toBeInTheDocument()
        })

        it('is not shown in the mobile bottom navigation', async () => {
            mockMatchMedia(false)
            useRootNavigation.mockReturnValue(settingsItems())
            renderLayout(PAGE_WITHOUT_DESTINATION)

            await screen.findByText('Akce')
            expect(screen.queryByRole('link', {name: 'Nastavení'})).not.toBeInTheDocument()
        })
    })

    describe('Mobile bottom nav — main-only filtering', () => {
        beforeEach(() => {
            mockMatchMedia(false)
        })

        it('does not render admin items in the bottom nav when admin items are present', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                    {rel: 'training-groups', href: '/training-groups', label: 'Tréninkové skupiny', section: 'admin'},
                    {rel: 'category-presets', href: '/category-presets', label: 'Šablony', section: 'admin'},
                ])
            )

            renderLayout(PAGE_WITHOUT_DESTINATION)

            await waitFor(() => {
                expect(screen.getByText('Akce')).toBeInTheDocument()
            })

            const bottomNav = screen.getByRole('navigation', {name: /navigace/i})
            expect(bottomNav).not.toHaveTextContent('Tréninkové skupiny')
            expect(bottomNav).not.toHaveTextContent('Šablony')
        })

        it('renders main items exactly in the bottom nav when only main items are present', async () => {
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                    {rel: 'members', href: '/members', label: 'Členové', section: 'main'},
                ])
            )

            renderLayout(PAGE_WITHOUT_DESTINATION)

            await waitFor(() => {
                expect(screen.getByText('Akce')).toBeInTheDocument()
            })

            const bottomNav = screen.getByRole('navigation', {name: /navigace/i})
            expect(bottomNav).toHaveTextContent('Akce')
            expect(bottomNav).toHaveTextContent('Členové')
        })
    })

    describe('Finance entry for a user without member profile', () => {
        beforeEach(() => {
            useAuth.mockReturnValue({
                isAuthenticated: true,
                login: vi.fn(),
                isLoading: false,
                getUser: vi.fn().mockReturnValue({
                    id: 'guardian-1',
                    firstName: 'Petra',
                    lastName: 'Rodicova',
                    userName: 'guardian',
                }),
                logout: vi.fn(),
            })
        })

        it.each([
            ['desktop sidebar', true],
            ['mobile bottom navigation', false],
        ])('links Finance to the child account from the root account link in %s', async (_name, isLarge) => {
            mockMatchMedia(isLarge)
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                    {rel: 'account', href: '/members/child-uuid-1/account', label: 'Finance', section: 'main'},
                ])
            )

            renderLayout(PAGE_WITHOUT_DESTINATION)

            const link = await screen.findByRole('link', {name: /finance/i})
            expect(link).toHaveAttribute('href', '/members/child-uuid-1/account')
        })

        it('shows no Finance entry when the root has no account link', async () => {
            mockMatchMedia(true)
            useRootNavigation.mockReturnValue(
                createMockQueryResult([
                    {rel: 'events', href: '/events', label: 'Akce', section: 'main'},
                ])
            )

            renderLayout()

            await screen.findByText('Akce')
            expect(screen.queryByRole('link', {name: /finance/i})).not.toBeInTheDocument()
        })
    })

    it('keeps a polite live region for toasts mounted before any toast appears', () => {
        mockMatchMedia(true)
        renderLayout()

        const region = screen.getByTestId('toast-region')
        expect(region).toHaveAttribute('role', 'status')
        expect(region).toHaveAttribute('aria-live', 'polite')
        expect(region).toBeEmptyDOMElement()
    })

    it.each([true, false])('names the home link after the application (large screen: %s)', (isLargeScreen) => {
        mockMatchMedia(isLargeScreen)
        renderLayout()

        expect(screen.getByRole('link', {name: 'Klabis'})).toHaveAttribute('href', '/')
    })
})
