import type {ReactElement, ReactNode} from 'react';
import {Link as RouterLink} from 'react-router-dom';
import {Card, DateBlock} from '../UI';

/** Card of a dashboard widget: a titled, flush list with an optional link to the whole list below. */
export const DashboardList = ({title, footer, children}: {title: string; footer?: ReactNode; children: ReactNode}): ReactElement => (
    <Card className="overflow-hidden">
        <h2 className="border-b border-border px-5 py-4 text-lg lg:text-lg font-semibold text-text">{title}</h2>
        {children}
        {footer && <div className="border-t border-border px-5 py-3">{footer}</div>}
    </Card>
);

interface DashboardListItemProps {
    to: string;
    date: string;
    name: string;
    subtitle: ReactNode;
    trailing?: ReactNode;
}

export const DashboardListItem = ({to, date, name, subtitle, trailing}: DashboardListItemProps): ReactElement => (
    <RouterLink
        to={to}
        className="flex min-h-14 items-center gap-3 border-b border-border px-4 py-3 last:border-b-0 hover:bg-surface-hover hover:no-underline"
    >
        <DateBlock date={date}/>
        <div className="min-w-0 flex-1">
            <div className="truncate text-[15px] font-medium leading-5 text-text">{name}</div>
            <div className="text-[13px] font-normal leading-[18px] text-text-muted">{subtitle}</div>
        </div>
        {trailing}
    </RouterLink>
);
