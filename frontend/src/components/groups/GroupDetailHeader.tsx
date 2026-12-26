import type {ReactElement, ReactNode} from 'react';
import {BackLink} from '../navigation/BackLink.tsx';

interface GroupDetailHeaderProps {
    parent: {path: string; title: string};
    actions: ReactNode;
    /** Heading of the group with whatever describes it. */
    children: ReactNode;
}

export const GroupDetailHeader = ({parent, actions, children}: GroupDetailHeaderProps): ReactElement => (
    <>
        <BackLink parent={parent}/>

        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            {children}

            <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
                {actions}
            </div>
        </div>
    </>
);
