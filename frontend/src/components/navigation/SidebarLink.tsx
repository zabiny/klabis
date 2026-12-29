import {NavLink} from 'react-router-dom'
import type {NavigationItem} from '../../hooks/useRootNavigation'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import {getNavIcon} from './navIcons.ts'

const sidebarLinkClassName = ({isActive}: {isActive: boolean}) => {
    const base = "relative flex flex-shrink-0 items-center gap-3 px-3 h-10 rounded-md text-sm transition-colors duration-fast hover:no-underline"
    const active = "bg-primary-subtle text-primary-subtle-text hover:text-primary-subtle-text font-semibold [&>svg]:text-primary-subtle-text before:absolute before:-left-3 before:top-2 before:bottom-2 before:w-[3px] before:rounded-r-sm before:bg-brand"
    const inactive = "text-text hover:text-text hover:bg-surface-hover font-medium [&>svg]:text-text-muted"
    return `${base} ${isActive ? active : inactive}`
}

export const SidebarLink = ({item, end}: {item: NavigationItem; end: boolean}) => {
    const Icon = getNavIcon(item.rel)
    return (
        <NavLink to={item.href} end={end} state={MENU_NAVIGATION_STATE} className={sidebarLinkClassName}>
            <Icon className="w-[18px] h-[18px] flex-none" />
            <span className="flex-1">{item.label}</span>
        </NavLink>
    )
}
