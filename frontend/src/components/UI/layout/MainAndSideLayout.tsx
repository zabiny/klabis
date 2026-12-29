import type {ReactElement, ReactNode} from 'react';

/** Main content with cards beside it on large screens, in the same order in the DOM as on the screen. */
export const MainAndSideLayout = ({main, side}: {main: ReactNode; side: ReactNode}): ReactElement => (
    <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-3">
        {main && <div className={`min-w-0 ${side ? 'lg:col-span-2' : 'lg:col-span-3'}`}>{main}</div>}
        {side && <div className={`flex min-w-0 flex-col gap-4 ${main ? '' : 'lg:col-span-3'}`}>{side}</div>}
    </div>
);
