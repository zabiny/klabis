import {useContext, useEffect} from 'react';
import {useLocation} from 'react-router-dom';
import {NavigationOriginContext} from '../contexts/navigationOriginContext';

/** Names the current page for the back link of the pages opened from it. */
export function usePageTitle(title: string | undefined): void {
    const {announceTitle} = useContext(NavigationOriginContext);
    const {key} = useLocation();

    useEffect(() => {
        if (title) {
            announceTitle(key, title);
        }
    }, [announceTitle, key, title]);
}
