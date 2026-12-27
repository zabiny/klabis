import {NavLink} from 'react-router-dom'
import {Home} from 'lucide-react'
import {Spinner} from '../UI'
import {labels} from '../../localization'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import {getNavIcon} from './navIcons.ts'
import type {NavigationMenuProps} from './types.ts'

const bottomNavClassName = ({isActive}: {isActive: boolean}) => {
    const base = "flex flex-col items-center justify-center flex-1 h-full gap-1 text-[11px] transition-colors duration-fast"
    const active = "text-blue-600 dark:text-blue-400 font-semibold"
    const inactive = "text-zinc-400 dark:text-zinc-500 hover:text-zinc-600 dark:hover:text-zinc-300"
    return `${base} ${isActive ? active : inactive}`
}

export const BottomNavigation = ({menuItems, isLoading, error}: NavigationMenuProps) => {
    const bottomNavItems = menuItems.filter(item => item.section === 'main' && item.bottomNav !== false)

    return (
        <nav
            className="fixed bottom-0 left-0 right-0 z-50 bg-white dark:bg-zinc-900 border-t border-zinc-200 dark:border-zinc-800 shadow-[0_-1px_3px_rgba(0,0,0,0.05)] pb-[env(safe-area-inset-bottom)]"
            aria-label={labels.ui.navigation}
        >
            <div className="flex items-center justify-around h-16 px-2">
                {isLoading ? (
                    <div className="flex items-center justify-center w-full">
                        <Spinner size="sm"/>
                    </div>
                ) : error ? (
                    <div className="text-xs text-red-500 px-2 text-center">
                        {labels.ui.menuLoadError}
                    </div>
                ) : menuItems.length > 0 ? (
                    <>
                        <NavLink to="/" end state={MENU_NAVIGATION_STATE} className={bottomNavClassName}>
                            <Home className="w-5 h-5" />
                            <span>{labels.nav.home}</span>
                        </NavLink>
                        {bottomNavItems.map((item) => {
                            const Icon = getNavIcon(item.rel)
                            return (
                                <NavLink key={item.rel} to={item.href} state={MENU_NAVIGATION_STATE}
                                         className={bottomNavClassName}>
                                    <Icon className="w-5 h-5" />
                                    <span className="truncate max-w-[5rem]">{item.label}</span>
                                </NavLink>
                            )
                        })}
                    </>
                ) : (
                    <div className="text-xs text-zinc-500 dark:text-zinc-400 px-2 text-center">
                        {labels.ui.noMenuAvailable}
                    </div>
                )}
            </div>
        </nav>
    )
}
