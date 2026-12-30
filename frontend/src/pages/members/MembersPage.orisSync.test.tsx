import '@testing-library/jest-dom';
import {StrictMode} from 'react';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {MembersPage} from './MembersPage';
import {useHalPageData} from '../../hooks/useHalPageData';
import {authorizedFetch} from '../../api/authorizedFetch';
import {ApiError} from '../../api/apiError';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {MEMBERS_URL, plainMembersResource} from '../../__mocks__/membersPageTest';
import {describeError, labels} from '../../localization';
import type {HalResponse} from '../../api';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', async (importOriginal) => ({
    ...await importOriginal<typeof import('../../hooks/useAuthorizedFetch')>(),
    useAuthorizedQuery: vi.fn(() => ({data: undefined, error: null})),
}));
vi.mock('../../api/authorizedFetch', async (importOriginal) => ({
    ...await importOriginal<typeof import('../../api/authorizedFetch')>(),
    authorizedFetch: vi.fn(),
}));

const SYNC_URL = '/api/members/oris-import';

const resourceData: HalResponse = {
    ...plainMembersResource,
    _templates: {
        importFromOris: mockHalFormsTemplate({method: 'POST', target: SYNC_URL, properties: []}),
    },
};

const refetch = vi.fn();

const renderPage = (resource: HalResponse = resourceData) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: resource, refetch}));
    return render(
        <StrictMode>
            <QueryClientProvider client={new QueryClient()}>
                <MemoryRouter initialEntries={['/members']}>
                    <ToastProvider>
                        <MembersPage/>
                    </ToastProvider>
                </MemoryRouter>
            </QueryClientProvider>
        </StrictMode>,
    );
};

const startSync = async () => {
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', {name: labels.templates.importFromOris}));
    return user;
};

const dialog = () => screen.getByRole('dialog');

describe('MembersPage — synchronisation from ORIS', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('sends exactly one request per click in StrictMode, confirms completion and refetches', async () => {
        vi.mocked(authorizedFetch).mockResolvedValue(createMockResponse(null));
        renderPage();

        await startSync();

        expect(await within(dialog()).findByText('Synchronizace členů z ORIS byla dokončena.')).toBeInTheDocument();
        expect(authorizedFetch).toHaveBeenCalledTimes(1);
        expect(authorizedFetch).toHaveBeenCalledWith(SYNC_URL, expect.objectContaining({method: 'POST'}), true);
        expect(refetch).toHaveBeenCalledTimes(1);
    });

    it('sends the request to the self link when the template has no target', async () => {
        vi.mocked(authorizedFetch).mockResolvedValue(createMockResponse(null));
        renderPage({
            ...plainMembersResource,
            _templates: {importFromOris: mockHalFormsTemplate({method: 'POST', target: undefined, properties: []})},
        });

        await startSync();

        await within(dialog()).findByText('Synchronizace členů z ORIS byla dokončena.');
        expect(authorizedFetch).toHaveBeenCalledWith(MEMBERS_URL, expect.objectContaining({method: 'POST'}), true);
    });

    it('shows the described error and a close button when the request fails', async () => {
        const error = new ApiError(403);
        vi.mocked(authorizedFetch).mockRejectedValue(error);
        renderPage();

        const user = await startSync();

        expect(await within(dialog()).findByText(describeError(error))).toBeInTheDocument();
        expect(refetch).not.toHaveBeenCalled();

        await user.click(within(dialog()).getByRole('button', {name: labels.buttons.close}));

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
});
