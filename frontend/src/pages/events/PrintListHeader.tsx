import type {ReactElement, ReactNode} from 'react';
import {Download, Printer} from 'lucide-react';
import {Button, PageHeader} from '../../components/UI';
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
        <PageHeader
            breadcrumbs={
                <div className="print:hidden">
                    <BackLink parent={{path: `/events/${eventId}`, title: eventName}}/>
                </div>
            }
            title={title}
            titleClassName="print:text-black"
            meta={
                <>
                    {eventName && <p className="text-text-muted print:text-black">{eventName}</p>}
                    {children}
                </>
            }
            actions={
                <div className="flex gap-3 print:hidden">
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
            }
        />
    );
};
