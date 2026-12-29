import {type ReactElement, type ReactNode, useId} from 'react';
import clsx from 'clsx';
import {twMerge} from 'tailwind-merge';
import {Card} from './Card';

interface SectionCardProps {
    title: ReactNode;
    actions?: ReactNode;
    /** The title as a small upper-case caption over a description list. */
    caption?: boolean;
    /** The content (a table) reaches the card edges and brings no frame of its own. */
    flush?: boolean;
    className?: string;
    children: ReactNode;
    'data-testid'?: string;
}

export const SectionCard = ({title, actions, caption, flush, className, children, 'data-testid': testId}: SectionCardProps): ReactElement => {
    const headingId = useId();

    return (
        <Card className={className} data-testid={testId}>
            <section aria-labelledby={headingId}>
                <header className={clsx('flex flex-wrap items-center justify-between gap-3 px-5', caption ? 'pt-4' : 'border-b border-border py-3', caption && flush && 'pb-2')}>
                    <h2
                        id={headingId}
                        className={twMerge(clsx('text-lg font-semibold text-text', caption && 'text-[13px] uppercase tracking-wide text-text-muted'))}
                    >
                        {title}
                    </h2>
                    {actions}
                </header>
                <div className={flush ? '[&>div]:rounded-none [&>div]:border-0 [&>div]:shadow-none' : 'px-5 pb-4 pt-2'}>
                    {children}
                </div>
            </section>
        </Card>
    );
};
