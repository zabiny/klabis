import {authorizedFetch} from './authorizedFetch.ts';

function filenameFromContentDisposition(header: string | null, fallback: string): string {
    const match = header?.match(/filename="([^"]+)"/);
    return match ? match[1] : fallback;
}

export async function downloadCsv(url: string, fallbackFilename: string): Promise<void> {
    const response = await authorizedFetch(url, {headers: {'Accept': 'text/csv'}}, true);
    const blob = await response.blob();
    const filename = filenameFromContentDisposition(
        response.headers.get('Content-Disposition'), fallbackFilename);
    const objectUrl = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = objectUrl;
    anchor.download = filename;
    anchor.click();
    URL.revokeObjectURL(objectUrl);
}
