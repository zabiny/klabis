import {useCallback, useState} from 'react';
import {downloadCsv} from '../api/downloadCsv.ts';
import {useToast} from '../contexts/toastContext.ts';
import {describeError} from '../localization/describeError.ts';

export const useCsvDownload = (): {download: (url: string, fallbackFilename: string) => Promise<void>; isDownloading: boolean} => {
    const [isDownloading, setIsDownloading] = useState(false);
    const {addToast} = useToast();

    const download = useCallback(async (url: string, fallbackFilename: string) => {
        setIsDownloading(true);
        try {
            await downloadCsv(url, fallbackFilename);
        } catch (error) {
            addToast(describeError(error), 'error');
        } finally {
            setIsDownloading(false);
        }
    }, [addToast]);

    return {download, isDownloading};
};
