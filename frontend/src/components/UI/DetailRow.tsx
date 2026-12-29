import type {ReactNode} from 'react'
import clsx from 'clsx'

interface DetailRowProps {
    label: string;
    children: ReactNode;
    className?: string;
}

export const DetailRow = ({label, children, className}: DetailRowProps) => (
    <div className={clsx('flex min-w-0 flex-col gap-0.5 py-2', className)}>
        <dt className="text-[13px] leading-[18px] text-text-muted">{label}</dt>
        <dd className="m-0 text-[15px] leading-[22px] text-text [overflow-wrap:anywhere]">{children}</dd>
    </div>
);
