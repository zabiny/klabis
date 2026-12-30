import {Link, NavLink} from 'react-router-dom'
import {Home, type LucideIcon} from 'lucide-react'
import {Spinner} from '../UI'
import {labels} from '../../localization'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import {getNavIcon} from './navIcons.ts'
import type {NavigationMenuProps} from './types.ts'
import {useActiveMenuHref} from './useActiveMenuHref.ts'

/** The everyday destinations of the bar, in its order; "Domů" precedes them. */
const BOTTOM_NAV_RELS = ['calendar', 'events', 'account', 'members']

const bottomNavClassName = (isActive: boolean) => {
    const base = "group flex flex-col items-center justify-center flex-1 min-w-0 h-full gap-1 text-[11px] leading-[14px] transition-colors duration-fast hover:no-underline"
    const active = "text-primary-subtle-text hover:text-primary-subtle-text font-semibold"
    const inactive = "text-text-muted hover:text-text font-medium"
    return `${base} ${isActive ? active : inactive}`
}

const BottomNavItem = ({icon: Icon, label}: {icon: LucideIcon; label: string}) => (
    <>
        <span className="grid place-items-center w-14 h-7 rounded-full group-aria-[current=page]:bg-primary-subtle">
            <Icon className="w-[22px] h-[22px]"/>
        </span>
        <span className="truncate max-w-full">{label}</span>
    </>
)

export const BottomNavigation = ({menuItems, isLoading, error}: NavigationMenuProps) => {
    const bottomNavItems = BOTTOM_NAV_RELS.flatMap(rel => menuItems.filter(item => item.rel === rel))
    const activeHref = useActiveMenuHref(menuItems)

    return (
        <nav
            className="fixed bottom-0 left-0 right-0 z-50 bg-surface border-t border-border pb-[env(safe-area-inset-bottom)]"
            aria-label={labels.ui.navigation}
        >
            <div className="flex items-center justify-around h-[var(--bottomnav-height)] px-1">
                {isLoading ? (
                    <div className="flex items-center justify-center w-full">
                        <Spinner size="sm"/>
                    </div>
                ) : error ? (
                    <div className="text-xs text-danger px-2 text-center">
                        {labels.ui.menuLoadError}
                    </div>
                ) : menuItems.length > 0 ? (
                    <>
                        <NavLink to="/" end state={MENU_NAVIGATION_STATE}
                                 className={({isActive}) => bottomNavClassName(isActive)}>
                            <BottomNavItem icon={Home} label={labels.nav.home}/>
                        </NavLink>
                        {bottomNavItems.map((item) => (
                            <Link key={item.rel} to={item.href} state={MENU_NAVIGATION_STATE}
                                  aria-current={item.href === activeHref ? 'page' : undefined}
                                  className={bottomNavClassName(item.href === activeHref)}>
                                <BottomNavItem icon={getNavIcon(item.rel)} label={item.label}/>
                            </Link>
                        ))}
                    </>
                ) : (
                    <div className="text-xs text-text-muted px-2 text-center">
                        {labels.ui.noMenuAvailable}
                    </div>
                )}
            </div>
        </nav>
    )
}
