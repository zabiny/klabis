import {matchPath, resolvePath, useLocation} from 'react-router-dom'
import type {NavigationItem} from '../../hooks/useRootNavigation'

export const useActiveMenuHref = (menuItems: NavigationItem[]): string | undefined => {
    const {pathname} = useLocation()

    return menuItems
        .filter(item => item.section !== 'personal')
        .map(item => ({href: item.href, path: resolvePath(item.href).pathname}))
        .filter(({path}) => matchPath({path, end: false}, pathname))
        .sort((a, b) => b.path.length - a.path.length)[0]?.href
}
