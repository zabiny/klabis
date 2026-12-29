import type {ReactElement, ReactNode} from 'react';
import clsx from 'clsx';

interface PageHeaderProps {
    title: ReactNode;
    /** BackLink or breadcrumbs above the title. */
    breadcrumbs?: ReactNode;
    badges?: ReactNode;
    /** Data describing the record, below the title. */
    meta?: ReactNode;
    actions?: ReactNode;
    titleClassName?: string;
}

export const PageHeader = ({title, breadcrumbs, badges, meta, actions, titleClassName}: PageHeaderProps): ReactElement => (
    <div className="flex flex-col gap-2">
        {breadcrumbs}
        <div className="flex flex-col gap-4 sm:flex-row sm:flex-wrap sm:items-start sm:justify-between">
            <div className="flex min-w-0 flex-col gap-1">
                <div className="flex flex-wrap items-center gap-3">
                    <h1 className={clsx('text-2xl lg:text-[28px] leading-tight font-bold text-text', titleClassName)}>{title}</h1>
                    {badges}
                </div>
                {meta}
            </div>
            {actions && <div className="flex flex-wrap items-center gap-3 sm:ml-auto sm:justify-end">{actions}</div>}
        </div>
    </div>
);
