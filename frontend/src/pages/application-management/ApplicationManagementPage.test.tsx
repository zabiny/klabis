import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import type {ListScheduledJobsItemResource} from '../../api';
import {createMockResponse} from '../../__mocks__/mockFetch';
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
            <MemoryRouter initialEntries={['/application-management']}>
                <ApplicationManagementPage/>
            </MemoryRouter>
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
});
