import type {ReactElement, ReactNode} from 'react';
import {Link} from 'react-router-dom';
import type {HalResourceLinks} from '../../api';
import {toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath';

export const EventActionLink = ({link, label, icon}: {link: HalResourceLinks | undefined; label: string; icon: ReactNode}): ReactElement | null => (
    link ? (
        <Link
            to={toRoutePath(toHref(link))}
            className="inline-flex min-h-control-md items-center gap-2 rounded-md border border-border-strong bg-surface px-4 text-sm font-medium text-text hover:bg-surface-hover focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus-ring"
        >
            {icon}
            {label}
        </Link>
    ) : null
);
