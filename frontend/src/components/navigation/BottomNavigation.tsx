import {useState} from 'react'
import {Link, useLocation} from 'react-router-dom'
import {Ellipsis, type LucideIcon} from 'lucide-react'
import {Spinner} from '../UI'
import {labels} from '../../localization'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import {getNavIcon} from './navIcons.ts'
import type {NavigationItem} from '../../hooks/useRootNavigation'
import {MorePanel} from './MorePanel.tsx'
import type {NavigationMenuProps} from './types.ts'
import {useActiveMenuHref} from './useActiveMenuHref.ts'

/** The default destinations of the bar, in its order. */
const BOTTOM_NAV_RELS = ['events', 'account', 'members', 'calendar']

const HOME_ITEM: NavigationItem = {rel: 'home', href: '/', label: labels.nav.home, section: 'main'}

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
    const hasMenu = !isLoading && !error && menuItems.length > 0
    // Without a menu, "Více" still leads home and to the logout.
    const destinations = hasMenu ? [HOME_ITEM, ...menuItems] : [HOME_ITEM]
    const activeHref = useActiveMenuHref(destinations)
    const activeItem = destinations.find(item => item.href === activeHref)
    const defaultItems = BOTTOM_NAV_RELS.flatMap(rel => destinations.filter(item => item.rel === rel))
    // The bar always contains the current page, at the place before "Více".
    const currentBarItems = !activeItem || defaultItems.includes(activeItem)
        ? defaultItems
        : [...defaultItems.slice(0, -1), activeItem]
    const barItems = hasMenu ? currentBarItems : []
    const moreItems = destinations.filter(item => item.section !== 'personal' && !barItems.includes(item))

    // The panel belongs to the page it was opened on, so any navigation closes it.
    const {key} = useLocation()
    const [openedOn, setOpenedOn] = useState<string>()
    if (openedOn && openedOn !== key) setOpenedOn(undefined)
    const isMoreOpen = openedOn === key

    return (
        <>
            <nav
                className="fixed bottom-0 left-0 right-0 z-50 bg-surface border-t border-border pb-[env(safe-area-inset-bottom)]"
                aria-label={labels.ui.navigation}
            >
                <div className="flex items-center justify-around h-[var(--bottomnav-height)] px-1">
                    {hasMenu ? barItems.map((item) => (
                        <Link key={item.rel} to={item.href} state={MENU_NAVIGATION_STATE}
                              aria-current={item.href === activeHref ? 'page' : undefined}
                              className={bottomNavClassName(item.href === activeHref)}>
                            <BottomNavItem icon={getNavIcon(item.rel)} label={item.label}/>
                        </Link>
                    )) : (
                        <div className="flex flex-[4] min-w-0 items-center justify-center px-2 text-center text-xs">
                            {isLoading ? (
                                <Spinner size="sm"/>
                            ) : error ? (
                                <span className="text-danger">{labels.ui.menuLoadError}</span>
                            ) : (
                                <span className="text-text-muted">{labels.ui.noMenuAvailable}</span>
                            )}
                        </div>
                    )}
                    <button type="button" onClick={() => setOpenedOn(key)}
                            aria-haspopup="dialog" aria-expanded={isMoreOpen}
                            className={bottomNavClassName(false)}>
                        <BottomNavItem icon={Ellipsis} label={labels.ui.navMore}/>
                    </button>
                </div>
            </nav>

            <MorePanel isOpen={isMoreOpen} onClose={() => setOpenedOn(undefined)} destinations={moreItems}/>
        </>
    )
}
