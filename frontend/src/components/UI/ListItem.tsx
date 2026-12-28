import type {ReactElement, ReactNode} from 'react';
import {ChevronRight} from 'lucide-react';

interface ListItemProps {
    title: ReactNode;
    meta?: ReactNode;
    /** Badge, value or actions at the end of the row. */
    trailing?: ReactNode;
    /** Marks a row that opens a detail. */
    chevron?: boolean;
}

/** Content of a table row on a small screen. */
export const ListItem = ({title, meta, trailing, chevron = false}: ListItemProps): ReactElement => (
    <div className="flex items-center justify-between gap-3">
        <div className="flex min-w-0 flex-col gap-0.5 [overflow-wrap:anywhere]">
            <div className="text-[15px] font-medium text-text">{title}</div>
            {meta && <div className="text-[13px] text-text-muted">{meta}</div>}
        </div>
        {(trailing || chevron) && (
            <div className="flex flex-none items-center gap-2 text-sm text-text">
                {trailing}
                {chevron && <ChevronRight className="w-[18px] h-[18px] text-text-muted" aria-hidden="true"/>}
            </div>
        )}
    </div>
);
