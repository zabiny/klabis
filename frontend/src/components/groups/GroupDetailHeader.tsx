import type {ReactElement, ReactNode} from 'react';
import {Link} from 'react-router-dom';
import {labels} from '../../localization';

interface GroupDetailHeaderProps {
    listPath: string;
    actions: ReactNode;
    /** Heading of the group with whatever describes it. */
    children: ReactNode;
}

export const GroupDetailHeader = ({listPath, actions, children}: GroupDetailHeaderProps): ReactElement => (
    <>
        <div>
            <Link to={listPath} className="text-sm text-primary hover:text-primary-light">
                {labels.ui.backToList}
            </Link>
        </div>

        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            {children}

            <div className="flex flex-wrap gap-3 sm:flex-shrink-0">
                {actions}
            </div>
        </div>
    </>
);
