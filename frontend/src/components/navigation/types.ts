import type {NavigationItem} from '../../hooks/useRootNavigation'

export interface NavigationMenuProps {
    menuItems: NavigationItem[]
    isLoading: boolean
    error: Error | null
}
