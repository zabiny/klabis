import type {ReactElement, ReactNode} from 'react';
import {ApplicationTimeOffsetContext} from './applicationTimeContext';
import {useTimeTravelResource} from '../hooks/useNow';

/**
 * Derives the offset between application time and browser time once, from the time-travel resource.
 * Without the `timeTravel` root link the offset is 0 and nothing is fetched.
 */
export const ApplicationTimeProvider = ({children}: {children: ReactNode}): ReactElement => {
    const {data, dataUpdatedAt} = useTimeTravelResource();
    const offsetMs = data ? new Date(data.applicationTime).getTime() - dataUpdatedAt : 0;
    return <ApplicationTimeOffsetContext.Provider value={offsetMs}>{children}</ApplicationTimeOffsetContext.Provider>;
};
