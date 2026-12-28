import type {ReactNode} from 'react';
import clsx from 'clsx';
import {SectionCard} from '../../components/UI';

interface SectionProps {
    title: string;
    children: ReactNode;
    /** Two columns of rows from the `sm` breakpoint up, as the form fields are laid out. */
    columns?: boolean;
}

export const Section = ({title, children, columns}: SectionProps) => (
    <SectionCard caption title={title}>
        <dl className={clsx(columns && 'grid gap-x-4 sm:grid-cols-2')}>{children}</dl>
    </SectionCard>
);
