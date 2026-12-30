import '@testing-library/jest-dom';
import {act, renderHook, waitFor} from '@testing-library/react';
import type {ReactNode} from 'react';
import {vi} from 'vitest';
import {ApiError} from '../api/apiError';
import {authorizedFetch} from '../api/authorizedFetch';
import {ToastProvider} from '../contexts/ToastContext';
import {useToast} from '../contexts/toastContext';
import {describeError} from '../localization';
import {useCsvDownload} from './useCsvDownload';

vi.mock('../api/authorizedFetch', () => ({authorizedFetch: vi.fn()}));

const wrapper = ({children}: {children: ReactNode}) => <ToastProvider>{children}</ToastProvider>;

const renderDownload = () => renderHook(() => ({...useCsvDownload(), toasts: useToast().toasts}), {wrapper});

const csvResponse = (headers?: Record<string, string>) => new Response('csv', {status: 200, headers});

describe('useCsvDownload', () => {
    let downloaded: string[];

    beforeEach(() => {
        vi.clearAllMocks();
        downloaded = [];
        vi.stubGlobal('URL', {
            createObjectURL: vi.fn().mockReturnValue('blob:mock-url'),
            revokeObjectURL: vi.fn(),
        });
        vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
            downloaded.push(this.download);
        });
    });

    afterEach(() => {
        vi.restoreAllMocks();
        vi.unstubAllGlobals();
    });

    it('is downloading only while the request is in flight', async () => {
        let resolveDownload!: (value: Response) => void;
        vi.mocked(authorizedFetch).mockReturnValue(new Promise<Response>(resolve => { resolveDownload = resolve; }));
        const {result} = renderDownload();

        let download!: Promise<void>;
        act(() => { download = result.current.download('/api/list', 'list.csv'); });

        await waitFor(() => expect(result.current.isDownloading).toBe(true));

        await act(async () => {
            resolveDownload(csvResponse());
            await download;
        });

        expect(result.current.isDownloading).toBe(false);
    });

    it('shows an error toast and stops downloading when the download fails', async () => {
        const error = new ApiError(500, {});
        vi.mocked(authorizedFetch).mockRejectedValue(error);
        const {result} = renderDownload();

        await act(() => result.current.download('/api/list', 'list.csv'));

        expect(result.current.toasts.map(t => t.message)).toEqual([describeError(error)]);
        expect(result.current.isDownloading).toBe(false);
        expect(downloaded).toEqual([]);
    });

    it('takes the filename from the Content-Disposition header', async () => {
        vi.mocked(authorizedFetch).mockResolvedValue(csvResponse(
            {'Content-Disposition': 'attachment; filename="ubytovani-zimni-soustredeni-2026.csv"'}));
        const {result} = renderDownload();

        await act(() => result.current.download('/api/list', 'list.csv'));

        expect(downloaded).toEqual(['ubytovani-zimni-soustredeni-2026.csv']);
    });

    it('revokes the object URL after the download is triggered', async () => {
        vi.mocked(authorizedFetch).mockResolvedValue(csvResponse());
        const {result} = renderDownload();

        await act(() => result.current.download('/api/list', 'list.csv'));

        expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock-url');
    });
});
