import '@testing-library/jest-dom';
import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import type {ListScheduledJobsItemResource} from '../../api';
import {ToastProbe} from '../../__mocks__/halDialogTest';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {ToastProvider} from '../../contexts/ToastContext';
import {labels} from '../../localization';
import {formatDateTime, formatDateTimeSeconds} from '../../utils/dateUtils';
import {ApplicationManagementPage} from './ApplicationManagementPage';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockResolvedValue({access_token: 'test-token'}),
    },
}));

type Job = ListScheduledJobsItemResource;

const job = (overrides: Partial<Job> = {}): Job => ({
    id: 'event-completion',
    cron: '0 0 2 * * *',
    state: 'IDLE',
    nextRunAt: '2026-12-24T01:00:00Z',
    ...overrides,
});

const succeededRun: Job['lastRun'] = {startedAt: '2026-12-23T01:00:00Z', duration: 'PT4.083544906S', result: 'SUCCESS'};

const collection = (jobs: Job[]) => ({
    _embedded: {scheduledJobResponseList: jobs},
    _links: {self: {href: '/api/scheduled-jobs'}},
});

const fetchMock = vi.fn();

const serve = (jobs: Job[], {rootLink = true, status = 200} = {}) => {
    fetchMock.mockImplementation(async (url: string) => {
        if (url === '/api') {
            return createMockResponse({_links: rootLink ? {scheduledJobs: {href: '/api/scheduled-jobs'}} : {}});
        }
        return createMockResponse(collection(jobs), status);
    });
};

const renderPage = (queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}})) =>
    render(
        <QueryClientProvider client={queryClient}>
            <ToastProvider>
                <MemoryRouter initialEntries={['/application-management']}>
                    <ApplicationManagementPage/>
                </MemoryRouter>
                <ToastProbe/>
            </ToastProvider>
        </QueryClientProvider>,
    );

const rowOf = async (text: string) => (await screen.findByText(text)).closest('tr') as HTMLElement;

const jobName = (id: string) => labels.scheduledJobs.jobs[id].name;

beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => vi.unstubAllGlobals());

describe('ApplicationManagementPage', () => {
    it('opens with the scheduled jobs tab selected', async () => {
        serve([job()]);
        renderPage();

        expect(await screen.findByRole('tab', {name: labels.applicationManagement.tabScheduledJobs}))
            .toHaveAttribute('aria-selected', 'true');
        expect(screen.getByRole('heading', {name: labels.nav['application-management']})).toBeInTheDocument();
    });

    it('lists a job with its name, description, schedule and next planned run', async () => {
        serve([job()]);
        renderPage();

        const row = await rowOf(jobName('event-completion'));

        expect(within(row).getByText(labels.scheduledJobs.jobs['event-completion'].description)).toBeInTheDocument();
        expect(within(row).getByText('0 0 2 * * *')).toBeInTheDocument();
        expect(within(row).getByText(formatDateTime('2026-12-24T01:00:00Z'))).toBeInTheDocument();
    });

    it('words the schedule of an interval job', async () => {
        serve([job({id: 'sync-due-scan', cron: undefined, interval: 'PT15M'})]);
        renderPage();

        expect(within(await rowOf(jobName('sync-due-scan'))).getByText('každých 15 min')).toBeInTheDocument();
    });

    it('says when a job has no planned runs', async () => {
        serve([job({cron: undefined, nextRunAt: undefined})]);
        renderPage();

        const row = await rowOf(jobName('event-completion'));

        expect(within(row).getByText(labels.scheduledJobs.noSchedule)).toBeInTheDocument();
        expect(within(row).getByText(labels.scheduledJobs.noNextRun)).toBeInTheDocument();
    });

    it.each([
        'password-token-cleanup', 'minor-age-out', 'event-completion', 'fee-selection-deadline',
        'sync-history-retention', 'notification-retention', 'sync-full-pass', 'sync-due-scan',
        'discipline-discovery', 'member-discovery', 'event-registration-discovery',
    ])('has Czech texts for the job %s', async (id) => {
        serve([job({id})]);
        renderPage();

        await screen.findByRole('tab');

        expect(await screen.findByText(jobName(id))).toBeInTheDocument();
        expect(screen.queryByText(id)).not.toBeInTheDocument();
    });

    it('shows the id of a job without texts', async () => {
        serve([job({id: 'brand-new-job'})]);
        renderPage();

        expect(await screen.findByText('brand-new-job')).toBeInTheDocument();
    });

    it('shows a successful last run with its start and duration', async () => {
        serve([job({lastRun: succeededRun})]);
        renderPage();

        const row = await rowOf(jobName('event-completion'));

        expect(within(row).getByText(labels.scheduledJobs.results.SUCCESS)).toBeInTheDocument();
        expect(within(row).getByText(formatDateTimeSeconds('2026-12-23T01:00:00Z'))).toBeInTheDocument();
        expect(within(row).getByText(labels.scheduledJobs.duration('4,1 s'))).toBeInTheDocument();
    });

    it('shows a failed last run with the error message', async () => {
        serve([job({
            lastRun: {startedAt: '2026-12-23T02:00:00Z', duration: 'PT30S', result: 'FAILURE',
                errorMessage: 'IllegalStateException: Connection is not available'},
        })]);
        renderPage();

        const row = await rowOf(jobName('event-completion'));

        expect(within(row).getByText(labels.scheduledJobs.results.FAILURE)).toBeInTheDocument();
        expect(within(row).getByText('IllegalStateException: Connection is not available')).toBeInTheDocument();
        expect(within(row).getByText(labels.scheduledJobs.duration('30 s'))).toBeInTheDocument();
    });

    it('says that a job has not run yet', async () => {
        serve([job()]);
        renderPage();

        const row = await rowOf(jobName('event-completion'));

        expect(within(row).getByText(labels.scheduledJobs.notRunYet)).toBeInTheDocument();
    });

    it.each(['RUNNING', 'WAITING'] as const)('shows a %s job together with its previous run', async (state) => {
        serve([job({state, lastRun: succeededRun})]);
        renderPage();

        const row = await rowOf(jobName('event-completion'));

        expect(within(row).getByText(labels.scheduledJobs.states[state])).toBeInTheDocument();
        expect(within(row).getByText(labels.scheduledJobs.results.SUCCESS)).toBeInTheDocument();
        expect(within(row).getByText(formatDateTimeSeconds('2026-12-23T01:00:00Z'))).toBeInTheDocument();
    });

    it('loads current data when the user returns to the page', async () => {
        const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
        serve([job()]);
        const first = renderPage(queryClient);
        await screen.findByText(labels.scheduledJobs.notRunYet);
        first.unmount();

        serve([job({lastRun: succeededRun})]);
        renderPage(queryClient);

        expect(await screen.findByText(labels.scheduledJobs.results.SUCCESS)).toBeInTheDocument();
    });

    it.each([
        ['the root offers no link', {rootLink: false}],
        ['the server refuses the list', {status: 403}],
    ])('tells a user without access when %s', async (_, options) => {
        serve([job()], options);
        renderPage();

        expect(await screen.findByText('Přístup odepřen')).toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
        expect(screen.queryByText(jobName('event-completion'))).not.toBeInTheDocument();
    });

    it('tells that the jobs could not be loaded', async () => {
        serve([job()], {status: 500});
        renderPage();

        expect(await screen.findByText('Něco se pokazilo')).toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    it('takes the jobs away when a reload is refused', async () => {
        const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
        serve([job()]);
        renderPage(queryClient);
        await screen.findByText(jobName('event-completion'));

        serve([job()], {status: 403});
        await act(() => queryClient.refetchQueries());

        expect(await screen.findByText('Přístup odepřen')).toBeInTheDocument();
        expect(screen.queryByText(jobName('event-completion'))).not.toBeInTheDocument();
    });

    it('keeps the jobs when reloading the root fails', async () => {
        const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
        serve([job()]);
        renderPage(queryClient);
        await screen.findByText(jobName('event-completion'));

        fetchMock.mockImplementation(async () => createMockResponse({}, 500));
        await act(() => queryClient.refetchQueries());

        expect(screen.getByText(jobName('event-completion'))).toBeInTheDocument();
        expect(screen.queryByText('Něco se pokazilo')).not.toBeInTheDocument();
    });
});

describe('ApplicationManagementPage - running a job on demand', () => {
    const RUN_URL = '/api/scheduled-jobs/event-completion/run';

    const runnable = (overrides: Partial<Job> = {}): Job => job({
        _templates: {runScheduledJob: {method: 'POST', target: RUN_URL, properties: []}},
        ...overrides,
    });

    // `jobs` is what the server holds; tests change it to move the job on.
    const server = {
        jobs: [] as Job[],
        run: async (): Promise<Response> => createMockResponse(null, 204),
    };

    const calls = (method: 'GET' | 'POST') => fetchMock.mock.calls.filter(([url, init]) =>
        url !== '/api' && ((init as RequestInit | undefined)?.method ?? 'GET') === method);

    const runButton = () => screen.findByRole('button', {name: labels.templates.runScheduledJob});
    const queryRunButton = () => screen.queryByRole('button', {name: labels.templates.runScheduledJob});
    const toasts = () => screen.queryAllByTestId('toast').map(toast => toast.textContent);

    beforeEach(() => {
        server.jobs = [runnable()];
        server.run = async () => createMockResponse(null, 204);
        fetchMock.mockImplementation(async (url: string, init?: RequestInit) => {
            if (url === '/api') {
                return createMockResponse({_links: {scheduledJobs: {href: '/api/scheduled-jobs'}}});
            }
            return init?.method === 'POST' ? server.run() : createMockResponse(collection(server.jobs));
        });
    });

    afterEach(() => {
        vi.useRealTimers();
    });

    it.each(['RUNNING', 'WAITING'] as const)('does not offer to run a %s job', async (state) => {
        server.jobs = [job({state})];
        renderPage();

        await screen.findByText(labels.scheduledJobs.states[state]);

        expect(queryRunButton()).not.toBeInTheDocument();
        expect(screen.getByText(labels.scheduledJobs.actionUnavailable)).toBeInTheDocument();
    });

    it('confirms the start and shows the new last run', async () => {
        server.run = async () => {
            server.jobs = [runnable({lastRun: succeededRun})];
            return createMockResponse(null, 204);
        };
        renderPage();

        fireEvent.click(await runButton());

        expect(await screen.findByText(labels.scheduledJobs.results.SUCCESS)).toBeInTheDocument();
        expect(toasts()).toEqual([labels.scheduledJobs.started]);
        expect(calls('POST').map(([url]) => url)).toEqual([RUN_URL]);
    });

    it('tells that the job was started meanwhile and reloads the jobs', async () => {
        server.run = async () => {
            server.jobs = [job({state: 'RUNNING'})];
            return createMockResponse({type: '/errors/job-already-running'}, 409,
                {'Content-Type': 'application/problem+json'});
        };
        renderPage();

        fireEvent.click(await runButton());

        expect(await screen.findByText(labels.scheduledJobs.states.RUNNING)).toBeInTheDocument();
        expect(queryRunButton()).not.toBeInTheDocument();
        expect(toasts()).toEqual([labels.errorTypes['/errors/job-already-running']({})]);
    });

    it('sends one request on a double click and keeps the action disabled until the jobs reload', async () => {
        let finishRun: (response: Response) => void = () => undefined;
        server.run = () => new Promise(resolve => {
            finishRun = resolve;
        });
        renderPage();

        const button = await runButton();
        act(() => {
            button.click();
            button.click();
        });

        await waitFor(() => expect(calls('POST')).toHaveLength(1));
        expect(button).toBeDisabled();

        await act(async () => finishRun(createMockResponse(null, 204)));

        await waitFor(() => expect(button).toBeEnabled());
        expect(calls('POST')).toHaveLength(1);
        expect(calls('GET').length).toBeGreaterThan(1);
    });

    it('offers the action on a narrow screen too', async () => {
        const matchMedia = window.matchMedia;
        vi.stubGlobal('matchMedia', (query: string) => ({
            ...matchMedia(query),
            matches: query === '(max-width: 639px)',
        }));
        renderPage();

        expect(await runButton()).toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    const advance = (milliseconds: number) => act(() => vi.advanceTimersByTimeAsync(milliseconds));

    it.each(['RUNNING', 'WAITING'] as const)('reloads every 2 seconds while a job is %s and stops when all are idle', async (state) => {
        vi.useFakeTimers({shouldAdvanceTime: true});
        server.jobs = [job({state}), job({id: 'minor-age-out'})];
        renderPage();
        await screen.findByText(labels.scheduledJobs.states[state]);
        const loaded = calls('GET').length;

        await advance(2000);
        await advance(2000);
        expect(calls('GET')).toHaveLength(loaded + 2);

        server.jobs = [runnable({lastRun: succeededRun}), job({id: 'minor-age-out'})];
        await advance(2000);
        expect(screen.getByText(labels.scheduledJobs.results.SUCCESS)).toBeInTheDocument();
        const idle = calls('GET').length;

        await advance(10_000);
        expect(calls('GET')).toHaveLength(idle);
    });

    it('keeps the jobs and goes on reloading after a failed reload', async () => {
        vi.useFakeTimers({shouldAdvanceTime: true});
        server.jobs = [job({state: 'RUNNING'})];
        renderPage();
        await screen.findByText(labels.scheduledJobs.states.RUNNING);
        const loaded = calls('GET').length;

        fetchMock.mockImplementationOnce(async () => createMockResponse({}, 500));
        await advance(2000);
        expect(calls('GET')).toHaveLength(loaded + 1);
        expect(screen.getByText(labels.scheduledJobs.states.RUNNING)).toBeInTheDocument();
        expect(screen.queryByText('Něco se pokazilo')).not.toBeInTheDocument();

        server.jobs = [runnable({lastRun: succeededRun})];
        await advance(2000);
        expect(screen.getByText(labels.scheduledJobs.results.SUCCESS)).toBeInTheDocument();
    });

    it('stops reloading a running job once the list is refused', async () => {
        vi.useFakeTimers({shouldAdvanceTime: true});
        server.jobs = [job({state: 'RUNNING'})];
        renderPage();
        await screen.findByText(labels.scheduledJobs.states.RUNNING);

        fetchMock.mockImplementation(async () => createMockResponse({}, 403));
        await advance(2000);
        expect(screen.getByText('Přístup odepřen')).toBeInTheDocument();
        const requests = fetchMock.mock.calls.length;

        await advance(10_000);
        expect(fetchMock.mock.calls).toHaveLength(requests);
    });

    it('does not reload while all jobs are idle', async () => {
        vi.useFakeTimers({shouldAdvanceTime: true});
        renderPage();
        await runButton();
        const loaded = calls('GET').length;

        await advance(10_000);

        expect(calls('GET')).toHaveLength(loaded);
    });
});
