import {fireEvent, render, screen, waitFor, within} from '@testing-library/react'
import {MemoryRouter} from 'react-router-dom'
import {QueryClient, QueryClientProvider} from '@tanstack/react-query'
import Layout from './Layout'
import {HalRouteProvider} from '../contexts/HalRouteContext'
import {vi} from 'vitest';
import * as AuthContextModule from '../contexts/authContext'
import {AdminModeProvider} from "../contexts/AdminModeContext.tsx";
import {ThemeProvider} from '../theme/ThemeContext';
import {stubFetch} from '../__mocks__/halDialogTest.tsx';
import {labels} from '../localization';

vi.mock('../contexts/authContext', async () => {
    const actual = await vi.importActual('../contexts/authContext')
    return {
        ...actual,
        useAuth: vi.fn(),
    }
})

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

const useAuth = vi.mocked(AuthContextModule.useAuth)

type RootLinks = Record<string, {href: string}>

// the menu is read from the links of the API root, in their order
const DEFAULT_ROOT_LINKS: RootLinks = {
    members: {href: '/api/members'},
    events: {href: '/api/events'},
    profile: {href: '/api/members/member-uuid-1'},
}

let rootLinks: RootLinks

describe('Layout - Responsive Sidebar', () => {
    let queryClient: QueryClient

    beforeEach(() => {
        // Clear mocks first, before setting up new ones
        vi.clearAllMocks()
        rootLinks = DEFAULT_ROOT_LINKS
        stubFetch(url => url === '/api' ? {_links: rootLinks} : {})

        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        })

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

    afterEach(() => {
        vi.unstubAllGlobals()
    })

    /** A page without a menu destination, on which the mobile bottom navigation shows its default items. */
    const PAGE_WITHOUT_DESTINATION = '/notifications'

    const renderLayout = (path = '/') => {
        return render(
            <QueryClientProvider client={queryClient}>
                <ThemeProvider>
                <AdminModeProvider>
                <MemoryRouter initialEntries={[path]}>
                    <HalRouteProvider>
                        <Layout/>
                    </HalRouteProvider>
                </MemoryRouter>
                </AdminModeProvider>
                </ThemeProvider>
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
                expect(screen.getByText(labels.nav.members)).toBeInTheDocument()
            })

            const sidebar = screen.getByRole('complementary')
            expect(sidebar).toBeInTheDocument()
        })

        it('should not render bottom navigation on large screens', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByText(labels.nav.members)).toBeInTheDocument()
            })

            const bottomNav = screen.queryByRole('navigation', {name: /navigace/i})
            expect(bottomNav).not.toBeInTheDocument()
        })
    })

    describe('Notification bell', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('is shown when the root carries the notification feed', async () => {
            rootLinks = {...DEFAULT_ROOT_LINKS, notificationFeed: {href: '/api/notifications/feed'}}
            renderLayout()

            expect(await screen.findByRole('link', {name: 'Notifikace'})).toHaveAttribute('href', '/notifications')
        })

        it('is hidden without the notification feed link', async () => {
            renderLayout()

            await screen.findByText(labels.nav.members)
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
                expect(screen.getByText(labels.nav.members)).toBeInTheDocument()
            })

            const bottomNav = screen.getByRole('navigation', {name: /navigace/i})
            expect(bottomNav).toBeInTheDocument()
        })

        it('should not render sidebar on small screens', async () => {
            renderLayout(PAGE_WITHOUT_DESTINATION)

            await waitFor(() => {
                expect(screen.getByText(labels.nav.members)).toBeInTheDocument()
            })

            const sidebar = screen.queryByRole('complementary')
            expect(sidebar).not.toBeInTheDocument()
        })

        it('has the theme switch and logout in "Více", not in the top bar', async () => {
            renderLayout(PAGE_WITHOUT_DESTINATION)
            await screen.findByText(labels.nav.members)

            expect(screen.queryByRole('group', {name: labels.ui.themeGroup})).not.toBeInTheDocument()
            expect(screen.queryByRole('button', {name: 'Odhlásit'})).not.toBeInTheDocument()

            fireEvent.click(screen.getByRole('button', {name: 'Více'}))

            const panel = within(screen.getByRole('dialog', {name: 'Více'}))
            expect(panel.getByRole('group', {name: labels.ui.themeGroup})).toBeInTheDocument()
            expect(panel.getByRole('button', {name: 'Odhlásit'})).toBeInTheDocument()
        })
    })

    describe('Sidebar menu items (desktop)', () => {
        beforeEach(() => {
            mockMatchMedia(true)
        })

        it('should render menu items from the links of the API root', async () => {
            renderLayout()

            await waitFor(() => {
                expect(screen.getByText(labels.nav.members)).toBeInTheDocument()
                expect(screen.getByText(labels.nav.events)).toBeInTheDocument()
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
                expect(screen.getByRole('group', {name: labels.ui.themeGroup})).toBeInTheDocument()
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

    describe('Settings menu entry', () => {
        const SETTINGS_ROOT: RootLinks = {
            events: {href: '/api/events'},
            settings: {href: '/api/settings'},
        }

        it('is shown in the desktop menu', async () => {
            mockMatchMedia(true)
            rootLinks = SETTINGS_ROOT
            renderLayout()

            expect(await screen.findByRole('link', {name: 'Nastavení'})).toHaveAttribute('href', '/settings/notifications')
        })

        it('has no "Domů" beside it, the logo leads home', async () => {
            mockMatchMedia(true)
            rootLinks = SETTINGS_ROOT
            renderLayout()

            await screen.findByRole('link', {name: 'Nastavení'})
            expect(screen.queryByRole('link', {name: 'Domů'})).not.toBeInTheDocument()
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
            rootLinks = {
                events: {href: '/api/events'},
                account: {href: '/api/members/child-uuid-1/account'},
            }

            renderLayout(PAGE_WITHOUT_DESTINATION)

            const link = await screen.findByRole('link', {name: /finance/i})
            expect(link).toHaveAttribute('href', '/members/child-uuid-1/account')
        })

        it('shows no Finance entry when the root has no account link', async () => {
            mockMatchMedia(true)
            rootLinks = {events: {href: '/api/events'}}

            renderLayout()

            await screen.findByText(labels.nav.events)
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
