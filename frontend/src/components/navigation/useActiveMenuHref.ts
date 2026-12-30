import {matchPath, resolvePath, useLocation} from 'react-router-dom'
import type {NavigationItem} from '../../hooks/useRootNavigation'

/** Pages that belong to an entry although they are not below its address. */
const FURTHER_PATHS: Record<string, string[]> = {
    'event-settings': ['/event-settings'],
    'membership-fees': ['/fee-selection-campaigns', '/membership-fee-groups'],
    legalGuardianGroups: ['/legal-guardians'],
    settings: ['/settings'],
    home: ['/index.html'],
}

export const useActiveMenuHref = (menuItems: NavigationItem[]): string | undefined => {
    const {pathname} = useLocation()

    return menuItems
        .filter(item => item.section !== 'personal')
        .flatMap(item => [resolvePath(item.href).pathname, ...FURTHER_PATHS[item.rel] ?? []]
            .map(path => ({href: item.href, path})))
        .filter(({path}) => matchPath({path, end: path === '/'}, pathname))
        .sort((a, b) => b.path.length - a.path.length)[0]?.href
}
