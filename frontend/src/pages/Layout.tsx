import {useContext} from 'react'
import {NavLink, Outlet, useNavigate} from 'react-router-dom'
import {MD_AND_UP_QUERY, useMediaQuery} from '../hooks'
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
import {brand} from '../theme/brand.ts'
import {NavigationOriginContext} from '../contexts/navigationOriginContext'
import {LogOut} from 'lucide-react'
import {Sidebar} from '../components/navigation/Sidebar.tsx'
import {BottomNavigation} from '../components/navigation/BottomNavigation.tsx'

const LayoutToasts = () => {
    const {toasts, removeToast} = useToast();
    return (
        <AboveModals>
            {/* Mounted before the first toast, so that screen readers announce it. */}
            <div role="status" aria-live="polite" data-testid="toast-region"
                 className="fixed top-[72px] right-4 z-[60] flex flex-col gap-2 max-w-sm pointer-events-none">
                {toasts.map(toast => (
                    <div key={toast.id} className="pointer-events-auto">
                        <Toast toast={toast} onClose={removeToast}/>
                    </div>
                ))}
            </div>
        </AboveModals>
    );
};

/** Sign of the club and name of the displayed page; on desktop the sidebar carries the logo instead. */
const MobileTitle = () => {
    const {title} = useContext(NavigationOriginContext);
    return (
        <div className="flex min-w-0 flex-1 items-center gap-2">
            <NavLink to="/" aria-label={labels.ui.appShortName} className="flex-shrink-0">
                <img src={brand.markSrc} alt={brand.clubName} className="h-7 w-auto"/>
            </NavLink>
            <span className="truncate text-[17px] font-semibold text-text">{title ?? labels.ui.appShortName}</span>
        </div>
    );
};

const Layout = () => {
    const navigate = useNavigate()
    const {logout, getUser, isAuthenticated} = useAuth()
    const userDetails = isAuthenticated ? getUser() : null
    const isLargeScreen = useMediaQuery(MD_AND_UP_QUERY)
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
        <NavigationOriginProvider>
            <div className="flex flex-col min-h-screen bg-bg">
                <header className="fixed top-0 left-0 md:left-[var(--sidebar-width)] right-0 z-50 bg-surface border-b border-border">
                    <div className="flex items-center gap-1 sm:gap-2 h-[var(--topbar-height)] pl-4 pr-2 md:px-8">
                        {!isLargeScreen && <MobileTitle/>}

                        {/* Application time (time travel) */}
                        <div className={`flex min-w-0 justify-center ${isLargeScreen ? 'flex-1' : ''}`}>
                            <TimeTravelIndicator/>
                        </div>

                        <div className="flex items-center gap-1 sm:gap-2">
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
                                            <span className="ml-2 font-normal text-text-muted num">[{userDetails.userName}]</span>
                                        </Button>
                                    ) : (
                                        <div className="hidden sm:flex px-3 py-2 text-sm text-text-muted">
                                            <span className="font-medium">{userDetails.firstName} {userDetails.lastName}</span>
                                            <span className="ml-2 num">[{userDetails.userName}]</span>
                                        </div>
                                    )
                                ) : (
                                    <span className="hidden sm:inline-flex px-3 py-2 text-sm text-text-muted">
                                        [{userDetails.userName}]
                                    </span>
                                )
                            )}

                            {notificationFeedHref && <NotificationBell/>}

                            <ThemeToggle variant={isLargeScreen ? 'segmented' : 'icon'}/>

                            <RawDataViewToggle />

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

                            <div className="sm:hidden flex items-center">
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

                {!isLargeScreen && <BottomNavigation menuItems={menuItems} isLoading={menuLoading} error={menuError}/>}

                {isLargeScreen && <Sidebar menuItems={menuItems} isLoading={menuLoading} error={menuError}/>}

                <ToastProvider>
                    <LayoutToasts />
                    <main className="flex-1 min-h-screen overflow-auto px-4 md:pr-8 md:pl-[calc(var(--sidebar-width)+2rem)] pt-[calc(var(--topbar-height)+1rem)] md:pt-[calc(var(--topbar-height)+2rem)] pb-[calc(var(--bottomnav-height)+1.5rem+env(safe-area-inset-bottom))] md:pb-8">
                        <div className="max-w-[var(--content-max)]">
                            <HalFormProvider>
                                <HalFormsPageLayout>
                                    <Outlet />
                                </HalFormsPageLayout>
                            </HalFormProvider>
                        </div>
                    </main>
                </ToastProvider>
            </div>
        </NavigationOriginProvider>
    )
}

export default Layout
