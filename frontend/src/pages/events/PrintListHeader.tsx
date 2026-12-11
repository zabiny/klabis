import {type ReactElement, type ReactNode, useState} from 'react';
import {Link} from 'react-router-dom';
import {Download, Printer} from 'lucide-react';
import {Button} from '../../components/UI';
import {downloadCsv} from '../../api/downloadCsv.ts';
import {labels} from '../../localization';
import {describeError} from '../../localization/describeError.ts';
import {useToast} from '../../contexts/toastContext.ts';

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
            await downloadCsv(csvUrl, csvFallbackFilename);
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
