import {createContext} from 'react';
import type {TitledPageEntry} from './navigationOrigin';

interface NavigationOriginContextValue {
    origin?: TitledPageEntry;
    announceTitle: (locationKey: string, title: string) => void;
}

export const NavigationOriginContext = createContext<NavigationOriginContextValue>({announceTitle: () => {}});
