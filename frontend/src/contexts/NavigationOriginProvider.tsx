import {type ReactElement, type ReactNode, useCallback, useMemo, useState} from 'react';
import {useLocation, useNavigationType} from 'react-router-dom';
import {EMPTY_PAGE_HISTORY, visit, withTitle} from './navigationOrigin';
import {NavigationOriginContext} from './navigationOriginContext';

export const NavigationOriginProvider = ({children}: {children: ReactNode}): ReactElement => {
    const location = useLocation();
    const navigationType = useNavigationType();
    const [history, setHistory] = useState(EMPTY_PAGE_HISTORY);

    // Adjusted during render, so that no page is shown with the link of the previous one
    const current = visit(history, location, navigationType);
    if (current !== history) {
        setHistory(current);
    }

    const announceTitle = useCallback(
        (locationKey: string, title: string) => setHistory((previous) => withTitle(previous, locationKey, title)),
        [],
    );
    const {origin, title} = current.entries.get(current.currentKey) ?? {};
    const value = useMemo(() => ({origin, title, announceTitle}), [origin, title, announceTitle]);

    return <NavigationOriginContext.Provider value={value}>{children}</NavigationOriginContext.Provider>;
};
