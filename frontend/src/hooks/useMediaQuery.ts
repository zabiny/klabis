import {useState, useEffect} from 'react'

/** The `md` breakpoint, below which the application switches to its small screen layout. */
export const MD_AND_UP_QUERY = '(min-width: 768px)'
export const BELOW_MD_QUERY = '(max-width: 767px)'

export const useMediaQuery = (query: string): boolean => {
    const [matches, setMatches] = useState(() => window.matchMedia(query).matches)

    useEffect(() => {
        const mql = window.matchMedia(query)
        const handler = (e: MediaQueryListEvent) => setMatches(e.matches)
        mql.addEventListener('change', handler)
        setMatches(mql.matches)
        return () => mql.removeEventListener('change', handler)
    }, [query])

    return matches
}
