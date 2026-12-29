import type {ReactElement, ReactNode} from 'react';
import {brand} from '../../theme/brand';
import {ContourArt} from '../UI/ContourArt';

/** Frame of the public pages: club art beside the content, a strip above it on small screens. */
export const AuthLayout = ({children}: { children: ReactNode }): ReactElement => (
    <div className="flex min-h-screen flex-col bg-bg md:grid md:grid-cols-2">
        <div className="relative h-28 flex-none overflow-hidden border-b border-border bg-surface-sunken md:h-auto md:border-b-0 md:border-r">
            <ContourArt/>
            <div className="relative flex flex-col items-start gap-3 p-4 md:p-8">
                <img src={brand.logoSrc} alt="" className="h-16 w-auto rounded-lg bg-surface p-2"/>
                <p className="m-0 hidden text-xl font-bold text-text md:block">{brand.clubName}</p>
            </div>
        </div>
        <main className="flex flex-1 items-start justify-center px-4 py-6 md:items-center md:p-8">
            <div className="flex w-full max-w-sm flex-col gap-4">{children}</div>
        </main>
    </div>
);
