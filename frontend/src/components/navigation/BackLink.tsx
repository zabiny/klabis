import {type ReactElement, useContext} from 'react';
import {Link} from 'react-router-dom';
import {BACK_NAVIGATION_STATE} from '../../contexts/navigationOrigin';
import {NavigationOriginContext} from '../../contexts/navigationOriginContext';

interface BackLinkProps {
    /** Used when the page the user came from is not known. */
    parent: {path: string; title: string};
}

export const BackLink = ({parent}: BackLinkProps): ReactElement => {
    const {origin} = useContext(NavigationOriginContext);
    const target = origin ?? parent;

    return (
        <Link to={target.path}
              state={BACK_NAVIGATION_STATE}
              className="inline-block self-start max-w-full truncate text-sm text-primary hover:text-primary-hover">
            ← {target.title}
        </Link>
    );
};
