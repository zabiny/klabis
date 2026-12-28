import type {ReactElement, ReactNode} from 'react';
import clsx from 'clsx';
import {twMerge} from 'tailwind-merge';
import {CircleAlert} from 'lucide-react';
import {Card} from './Card';
import {ContourArt} from './ContourArt';

interface StatusScreenProps {
    children: ReactNode;
    className?: string;
}

/** Empty state taking the whole page: errors and missing access. */
export const StatusScreen = ({children, className}: StatusScreenProps): ReactElement => (
    <div className={twMerge(clsx('relative flex min-h-[70vh] items-center justify-center overflow-hidden px-4', className))}>
        <ContourArt/>
        <Card className="relative flex w-full max-w-md flex-col items-center gap-3 p-8 text-center">
            <CircleAlert className="h-10 w-10 text-text-muted" aria-hidden="true"/>
            {children}
        </Card>
    </div>
);
