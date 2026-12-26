import type {ReactElement, ReactNode} from 'react';
import {Download, Printer} from 'lucide-react';
import {Button} from '../../components/UI';
import {useCsvDownload} from '../../hooks/useCsvDownload.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {labels} from '../../localization';

interface PrintListHeaderProps {
    eventId: string | undefined;
    title: string;
    eventName: string;
    csvUrl: string;
    csvFallbackFilename: string;
    children?: ReactNode;
}

export const PrintListHeader = ({
    eventId, title, eventName, csvUrl, csvFallbackFilename, children,
}: PrintListHeaderProps): ReactElement => {
    const {download, isDownloading} = useCsvDownload();
    usePageTitle(title);

    return (
        <>
            <div className="print:hidden">
                <BackLink parent={{path: `/events/${eventId}`, title: eventName}}/>
            </div>

            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between print:flex-col">
                <div>
                    <h1 className="text-2xl font-bold text-text-primary print:text-black">{title}</h1>
                    {eventName && <p className="text-text-secondary print:text-black">{eventName}</p>}
                    {children}
                </div>
                <div className="print:hidden flex gap-2">
                    <Button
                        variant="secondary"
                        onClick={() => download(csvUrl, csvFallbackFilename)}
                        disabled={isDownloading}
                        startIcon={<Download className="w-4 h-4"/>}
                    >
                        {labels.buttons.downloadCsv}
                    </Button>
                    <Button
                        variant="primary"
                        onClick={() => window.print()}
                        startIcon={<Printer className="w-4 h-4"/>}
                    >
                        {labels.buttons.print}
                    </Button>
                </div>
            </div>
        </>
    );
};
