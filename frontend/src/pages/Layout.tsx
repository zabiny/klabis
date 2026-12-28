import {NavLink, Outlet, useNavigate} from 'react-router-dom'
import {useMediaQuery} from '../hooks'
import {Button, Toast} from '../components/UI'
import {AboveModals} from '../components/UI/AboveModals.tsx'
import {ThemeToggle} from '../components/ThemeToggle/ThemeToggle'
import {RawDataViewToggle} from '../components/AdminToggle/RawDataViewToggle.tsx'
import {useAuth} from '../contexts/authContext'
import {useRootLinkHref, useRootNavigation} from '../hooks/useRootNavigation'
import {NotificationBell} from '../components/notifications/NotificationBell'
import {TimeTravelIndicator} from '../components/time-travel/TimeTravelIndicator'
import {usePushReregistration} from '../pwa/usePushReregistration'
import {HalFormsPageLayout} from "../components/HalNavigator2/HalFormsPageLayout.tsx"
import {HalFormProvider} from '../contexts/HalFormContext.tsx'
import {ToastProvider} from '../contexts/ToastContext.tsx'
import {NavigationOriginProvider} from '../contexts/NavigationOriginProvider.tsx'
import {MENU_NAVIGATION_STATE} from '../contexts/navigationOrigin'
import {useToast} from '../contexts/toastContext'
import {labels} from '../localization'
import {LogOut} from 'lucide-react'
import {Sidebar} from '../components/navigation/Sidebar.tsx'
import {BottomNavigation} from '../components/navigation/BottomNavigation.tsx'

const LayoutToasts = () => {
    const {toasts, removeToast} = useToast();
    if (toasts.length === 0) return null;
    return (
        <AboveModals>
            <div className="fixed top-20 right-4 z-[60] flex flex-col gap-2 max-w-sm pointer-events-none">
                {toasts.map(toast => (
                    <div key={toast.id} className="pointer-events-auto">
                        <Toast toast={toast} onClose={removeToast}/>
                    </div>
                ))}
            </div>
        </AboveModals>
    );
};

const Layout = () => {
    const navigate = useNavigate()
    const {logout, getUser, isAuthenticated} = useAuth()
    const userDetails = isAuthenticated ? getUser() : null
    const isLargeScreen = useMediaQuery('(min-width: 768px)')
    const {data: menuItems = [], isLoading: menuLoading, error: menuError} = useRootNavigation()
    const profileHref = menuItems.find(item => item.rel === 'profile')?.href
    const {data: notificationFeedHref} = useRootLinkHref('notificationFeed')
    const {data: settingsApiHref} = useRootLinkHref('settings')
    usePushReregistration(settingsApiHref)

    const handleLogout = () => {
        logout()
    }

    const handleUserNameClick = () => {
        if (profileHref) {
            navigate(profileHref, {state: MENU_NAVIGATION_STATE})
        }
    }

    return (
        <div className="flex flex-col min-h-screen bg-slate-100 dark:bg-zinc-950">
            {/* ==========================================
                PREMIUM HEADER - ELEVATED, GLASS EFFECT
                ========================================== */}
            <header className="fixed top-0 left-0 right-0 z-50 bg-white dark:bg-zinc-900 border-b border-zinc-200 dark:border-zinc-800">
                <div className="flex items-center justify-between h-16 px-4 sm:px-6 lg:px-6">
                    {/* Left side: Logo */}
                    <div className="flex items-center gap-3 sm:gap-4">
                        {/* Logo/Title */}
                        <NavLink to="/" className="flex items-center gap-3 group">
                            {/* Logo icon - solid blue square with compass */}
                            <div className="flex-shrink-0 w-9 h-9 rounded-lg bg-blue-600 flex items-center justify-center">
                                <svg className="w-5 h-5 text-white" xmlns="http://www.w3.org/2000/svg"
                                     fill="none" stroke="currentColor" strokeWidth="2"
                                     strokeLinecap="round" strokeLinejoin="round" viewBox="0 0 24 24">
                                    <circle cx="12" cy="12" r="10"/>
                                    <polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>
                                </svg>
                            </div>

                            <h1 className="text-lg font-bold text-zinc-900 dark:text-zinc-50 group-hover:text-primary dark:group-hover:text-primary">
                                Klabis
                            </h1>
                        </NavLink>
                    </div>

                    {/* Middle: application time (time travel) */}
                    <div className="flex flex-1 min-w-0 justify-center px-2">
                        <TimeTravelIndicator/>
                    </div>

                    {/* Right side: User info, theme, admin, logout */}
                    <div className="flex items-center gap-2 sm:gap-3">
                        {/* User name/info */}
                        {userDetails && (
                            userDetails.firstName && userDetails.lastName ? (
                                profileHref ? (
                                    <Button
                                        variant="ghost"
                                        size="sm"
                                        onClick={handleUserNameClick}
                                        className="hidden sm:inline-flex"
                                        title={labels.ui.showMemberDetails}
                                    >
                                        {userDetails.firstName} {userDetails.lastName}
                                        <span className="ml-2 font-normal text-zinc-400 dark:text-zinc-500">[{userDetails.userName}]</span>
                                    </Button>
                                ) : (
                                    <div className="hidden sm:flex px-3 py-2 text-sm text-zinc-500">
                                        <span className="font-medium">{userDetails.firstName} {userDetails.lastName}</span>
                                        <span className="ml-2">[{userDetails.userName}]</span>
                                    </div>
                                )
                            ) : (
                                <span className="hidden sm:inline-flex px-3 py-2 text-sm text-zinc-500">
                                    [{userDetails.userName}]
                                </span>
                            )
                        )}

                        {notificationFeedHref && <NotificationBell/>}

                        {/* Theme toggle */}
                        <ThemeToggle className="border border-zinc-200 dark:border-zinc-700 bg-slate-50 dark:bg-zinc-800" />

                        {/* Raw data view toggle */}
                        <RawDataViewToggle />

                        {/* Logout button */}
                        <Button
                            variant="danger-ghost"
                            size="sm"
                            onClick={handleLogout}
                            title={labels.buttons.logout}
                            className="hidden sm:inline-flex"
                            startIcon={<LogOut size={16}/>}
                        >
                            <span className="hidden lg:inline">{labels.buttons.logout}</span>
                        </Button>

                        {/* Mobile menu - show all in dropdown */}
                        <div className="sm:hidden flex items-center gap-2">
                            <Button
                                variant="danger-ghost"
                                size="sm"
                                onClick={handleLogout}
                                aria-label={labels.buttons.logout}
                            >
                                <LogOut size={18}/>
                            </Button>
                        </div>
                    </div>
                </div>
            </header>

            {/* ==========================================
                BOTTOM NAVIGATION (mobile only)
                ========================================== */}
            {!isLargeScreen && <BottomNavigation menuItems={menuItems} isLoading={menuLoading} error={menuError}/>}

            {/* ==========================================
                SIDEBAR - NAVIGAČNÍ MENU (desktop only)
                ========================================== */}
            {isLargeScreen && <Sidebar menuItems={menuItems} isLoading={menuLoading} error={menuError}/>}

            {/* ==========================================
                MAIN CONTENT AREA
                ========================================== */}
            <NavigationOriginProvider>
                <ToastProvider>
                    <LayoutToasts />
                    {/* lg:pl-[17rem] = sidebar w-60 (15rem) + 2rem gap */}
                    <main className="flex-1 pt-20 px-4 sm:px-6 md:px-8 pb-20 md:pb-6 md:pl-[17rem] overflow-auto bg-slate-100 dark:bg-zinc-950 min-h-screen">
                        <HalFormProvider>
                            <HalFormsPageLayout>
                                <Outlet />
                            </HalFormsPageLayout>
                        </HalFormProvider>
                    </main>
                </ToastProvider>
            </NavigationOriginProvider>
        </div>
    )
}

export default Layout
