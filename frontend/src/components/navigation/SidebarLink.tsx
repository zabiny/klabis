import {NavLink} from 'react-router-dom'
import type {NavigationItem} from '../../hooks/useRootNavigation'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import {getNavIcon} from './navIcons.ts'

const sidebarLinkClassName = ({isActive}: {isActive: boolean}) => {
    const base = "flex items-center gap-3 px-3 rounded-lg text-sm transition-all duration-fast h-10"
    const active = "bg-blue-50 dark:bg-blue-950 text-blue-600 dark:text-blue-400 font-semibold"
    const inactive = "text-zinc-500 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-100 hover:bg-zinc-50 dark:hover:bg-zinc-800 font-medium"
    return `${base} ${isActive ? active : inactive}`
}

export const SidebarLink = ({item}: {item: NavigationItem}) => {
    const Icon = getNavIcon(item.rel)
    return (
        <NavLink to={item.href} state={MENU_NAVIGATION_STATE} className={sidebarLinkClassName}>
            <Icon className="w-4 h-4" />
            <span className="flex-1">{item.label}</span>
        </NavLink>
    )
}
