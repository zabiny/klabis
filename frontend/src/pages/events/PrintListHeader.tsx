import {type ReactElement, type ReactNode, useState} from 'react';
import {Link} from 'react-router-dom';
import {Download, Printer} from 'lucide-react';
import {Button} from '../../components/UI';
import {authorizedFetch} from '../../api/authorizedFetch.ts';
import {labels} from '../../localization';
import {describeError} from '../../localization/describeError.ts';
import {useToast} from '../../contexts/toastContext.ts';

function filenameFromContentDisposition(header: string | null, fallback: string): string {
    const match = header?.match(/filename="([^"]+)"/);
    return match ? match[1] : fallback;
}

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
    const [isDownloading, setIsDownloading] = useState(false);
    const {addToast} = useToast();

    const handleDownloadCsv = async () => {
        setIsDownloading(true);
        try {
            const response = await authorizedFetch(csvUrl, {headers: {'Accept': 'text/csv'}}, true);
            const blob = await response.blob();
            const filename = filenameFromContentDisposition(
                response.headers.get('Content-Disposition'), csvFallbackFilename);
            const objectUrl = URL.createObjectURL(blob);
            const anchor = document.createElement('a');
            anchor.href = objectUrl;
            anchor.download = filename;
            anchor.click();
            URL.revokeObjectURL(objectUrl);
        } catch (error) {
            addToast(describeError(error), 'error');
        } finally {
            setIsDownloading(false);
        }
    };

    return (
        <>
            <div className="print:hidden">
                <Link to={`/events/${eventId}`} className="text-sm text-primary hover:text-primary-light">
                    {labels.ui.backToList}
                </Link>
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
                        onClick={handleDownloadCsv}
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
