import type {ReactElement, ReactNode} from 'react';
import {Link} from 'react-router-dom';
import type {HalResourceLinks} from '../../api';
import {toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath';

export const EventActionLink = ({link, label, icon}: {link: HalResourceLinks | undefined; label: string; icon: ReactNode}): ReactElement | null => (
    link ? (
        <Link
            to={toRoutePath(toHref(link))}
            className="inline-flex items-center gap-2 px-3 py-1.5 text-sm font-medium rounded-md border border-border text-text-primary hover:bg-primary-subtle"
        >
            {icon}
            {label}
        </Link>
    ) : null
);
