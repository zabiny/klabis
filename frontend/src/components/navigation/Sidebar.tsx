import {NavLink} from 'react-router-dom'
import {Alert, Spinner} from '../UI'
import {describeError, labels} from '../../localization'
import {brand} from '../../theme/brand.ts'
import {SidebarLink} from './SidebarLink.tsx'
import {useActiveMenuHref} from './useActiveMenuHref.ts'
import type {NavigationMenuProps} from './types.ts'

export const Sidebar = ({menuItems, isLoading, error}: NavigationMenuProps) => {
    const mainItems = menuItems.filter(item => item.section === 'main')
    const adminItems = menuItems.filter(item => item.section === 'admin')
    const activeHref = useActiveMenuHref(menuItems)

    return (
        <aside className="fixed left-0 top-0 h-screen w-[var(--sidebar-width)] bg-surface border-r border-border z-30 flex flex-col">
            <div className="h-[72px] flex-shrink-0 flex items-center px-5 border-b border-border">
                <NavLink to="/" aria-label={labels.ui.appShortName} className="flex items-center gap-3 group hover:no-underline">
                    <img src={brand.logoSrc} alt={brand.clubName} className="h-11 w-auto"/>
                    <h1 className="text-lg lg:text-lg font-bold text-text group-hover:text-primary dark:group-hover:text-primary">
                        {labels.ui.appShortName}
                    </h1>
                </NavLink>
            </div>
            <nav className="flex flex-col px-3 py-3 gap-0.5 overflow-y-auto flex-1">
                <p className="px-3 py-2 text-xs font-semibold text-text-muted uppercase tracking-wide">{labels.ui.navigation}</p>
                {isLoading ? (
                    <div className="flex items-center gap-3 px-4 py-3 text-text-muted text-sm">
                        <Spinner size="sm"/>
                        {labels.errors.loadingMenu}
                    </div>
                ) : error ? (
                    <Alert severity="error" className="m-3 text-sm">
                        {labels.ui.menuLoadError}: {describeError(error)}
                    </Alert>
                ) : menuItems.length > 0 ? (
                    <>
                        {mainItems.map((item) => <SidebarLink key={item.rel} item={item} end={item.href !== activeHref}/>)}
                        {adminItems.length > 0 && (
                            <>
                                <p className="px-3 pt-4 pb-2 text-xs font-semibold text-text-muted uppercase tracking-wide">{labels.ui.navAdminSection}</p>
                                {adminItems.map((item) => <SidebarLink key={item.rel} item={item} end={item.href !== activeHref}/>)}
                            </>
                        )}
                    </>
                ) : (
                    <div className="text-text-muted text-sm px-4 py-3">
                        {labels.ui.noMenuAvailable}
                    </div>
                )}
            </nav>

            <div className="p-4 border-t border-border">
                <div className="text-xs">
                    <div className="font-semibold text-text-muted mb-0.5">{labels.ui.appName}</div>
                    <div className="text-text-muted">{labels.ui.appVersion}</div>
                </div>
            </div>
        </aside>
    )
}
