import '@testing-library/jest-dom';
import {StrictMode} from 'react';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {EventsPage} from './EventsPage';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuth} from '../../contexts/authContext';
import {authorizedFetch} from '../../api/authorizedFetch';
import {ApiError} from '../../api/apiError';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {describeError, labels} from '../../localization';
import type {HalResponse} from '../../api';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../contexts/authContext', () => ({useAuth: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', async (importOriginal) => ({
    ...await importOriginal<typeof import('../../hooks/useAuthorizedFetch')>(),
    useAuthorizedQuery: vi.fn(() => ({data: undefined, error: null})),
}));
vi.mock('../../api/authorizedFetch', async (importOriginal) => ({
    ...await importOriginal<typeof import('../../api/authorizedFetch')>(),
    authorizedFetch: vi.fn(),
}));

const SYNC_URL = '/api/events/sync-from-oris/all-upcoming';

const resourceData: HalResponse = {
    _links: {self: {href: '/api/events'}},
    _templates: {
        syncAllUpcomingFromOris: mockHalFormsTemplate({method: 'POST', target: SYNC_URL}),
    },
};

const refetch = vi.fn();

const respondWith = (result: unknown) =>
    vi.mocked(authorizedFetch).mockResolvedValue(createMockResponse(result));

const renderPage = (resource: HalResponse = resourceData) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: resource, refetch}));
    const queryClient = new QueryClient();
    return render(
        <StrictMode>
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={['/events']}>
                    <EventsPage/>
                </MemoryRouter>
            </QueryClientProvider>
        </StrictMode>,
    );
};

const startSync = async () => {
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', {name: labels.templates.syncAllUpcomingFromOris}));
    return user;
};

const dialog = () => screen.getByRole('dialog');

const emptyResult = {
    totalProcessed: 0, successCount: 0, failureCount: 0, awaitingDecisionCount: 0, stoppedByFailureCount: 0,
    results: [], awaitingDecision: [], stoppedByFailure: [],
};

describe('EventsPage — bulk synchronisation from ORIS', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuth).mockReturnValue({
            getUser: () => null, isAuthenticated: true, login: vi.fn(), logout: vi.fn(), isLoading: false,
        });
    });

    it('sends exactly one request per click in StrictMode and refetches the list after success', async () => {
        respondWith(emptyResult);
        renderPage();

        await startSync();

        await within(dialog()).findByRole('button', {name: labels.buttons.close});
        expect(authorizedFetch).toHaveBeenCalledTimes(1);
        expect(authorizedFetch).toHaveBeenCalledWith(SYNC_URL, expect.objectContaining({method: 'POST'}), true);
        expect(refetch).toHaveBeenCalledTimes(1);
    });

    it('sends the request to the self link when the template has no target', async () => {
        respondWith(emptyResult);
        renderPage({
            _links: {self: {href: '/api/events'}},
            _templates: {syncAllUpcomingFromOris: mockHalFormsTemplate({method: 'POST', target: undefined})},
        });

        await startSync();

        await within(dialog()).findByRole('button', {name: labels.buttons.close});
        expect(authorizedFetch).toHaveBeenCalledWith('/api/events', expect.objectContaining({method: 'POST'}), true);
    });

    it('shows progress without a close button while the request runs', async () => {
        vi.mocked(authorizedFetch).mockReturnValue(new Promise(() => {}));
        renderPage();

        await startSync();

        expect(within(dialog()).getByText(labels.bulkSync.progress)).toBeInTheDocument();
        expect(within(dialog()).queryByRole('button')).not.toBeInTheDocument();
    });

    it('shows a Czech error and a close button when the whole request fails', async () => {
        const error = new ApiError(500);
        vi.mocked(authorizedFetch).mockRejectedValue(error);
        renderPage();

        const user = await startSync();

        expect(await within(dialog()).findByText(describeError(error))).toBeInTheDocument();
        expect(refetch).not.toHaveBeenCalled();

        await user.click(within(dialog()).getByRole('button', {name: labels.buttons.close}));

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it('shows both counts even without any failure', async () => {
        respondWith({...emptyResult, totalProcessed: 5, successCount: 5});
        renderPage();

        await startSync();

        expect(await within(dialog()).findByText('5 úspěšně synchronizováno, 0 chyb')).toBeInTheDocument();
    });

    it.each([
        [2, '0 úspěšně synchronizováno, 2 chyby'],
        [4, '0 úspěšně synchronizováno, 4 chyby'],
        [5, '0 úspěšně synchronizováno, 5 chyb'],
    ])('declines the failure count %i', async (failureCount, summary) => {
        respondWith({...emptyResult, totalProcessed: failureCount, failureCount});
        renderPage();

        await startSync();

        expect(await within(dialog()).findByText(summary)).toBeInTheDocument();
    });

    it('lists the name and reason of a failed event', async () => {
        respondWith({
            ...emptyResult,
            totalProcessed: 5,
            successCount: 4,
            failureCount: 1,
            results: [
                {eventId: '1', name: 'Jarní závod', status: 'SUCCESS'},
                {eventId: '2', name: 'Letní pohár', status: 'FAILED', error: 'ORIS returned 404'},
            ],
        });
        renderPage();

        await startSync();

        expect(await within(dialog()).findByText('4 úspěšně synchronizováno, 1 chyba')).toBeInTheDocument();
        expect(within(dialog()).getByText('Letní pohár')).toBeInTheDocument();
        expect(within(dialog()).getByText('ORIS returned 404')).toBeInTheDocument();
        expect(within(dialog()).queryByText('Jarní závod')).not.toBeInTheDocument();
    });

    it('lists events waiting for a decision and stopped by failures separately', async () => {
        respondWith({
            ...emptyResult,
            totalProcessed: 2,
            awaitingDecisionCount: 1,
            stoppedByFailureCount: 1,
            awaitingDecision: [{eventId: '3', name: 'Podzimní tour'}],
            stoppedByFailure: [{eventId: '4', name: 'Zimní liga'}],
        });
        renderPage();

        await startSync();

        const waiting = await within(dialog()).findByRole('list', {name: labels.bulkSync.awaitingDecisionHeading});
        const stopped = within(dialog()).getByRole('list', {name: labels.bulkSync.stoppedByFailureHeading});
        expect(within(waiting).getByText('Podzimní tour')).toBeInTheDocument();
        expect(within(waiting).queryByText('Zimní liga')).not.toBeInTheDocument();
        expect(within(stopped).getByText('Zimní liga')).toBeInTheDocument();
        expect(within(dialog()).queryByRole('list', {name: labels.bulkSync.failuresHeading})).not.toBeInTheDocument();
    });

    it('does not show the previous result when opened again', async () => {
        respondWith({...emptyResult, totalProcessed: 5, successCount: 5});
        renderPage();
        const user = await startSync();
        await within(dialog()).findByText('5 úspěšně synchronizováno, 0 chyb');
        await user.click(within(dialog()).getByRole('button', {name: labels.buttons.close}));
        vi.mocked(authorizedFetch).mockReturnValue(new Promise(() => {}));

        await startSync();

        expect(within(dialog()).getByText(labels.bulkSync.progress)).toBeInTheDocument();
        expect(within(dialog()).queryByText('5 úspěšně synchronizováno, 0 chyb')).not.toBeInTheDocument();
        expect(authorizedFetch).toHaveBeenCalledTimes(2);
    });
});
