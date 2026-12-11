import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {downloadCsv} from '../../api/downloadCsv';
import {makePageData} from '../../__mocks__/pageData';
import {AttendanceOverviewPage} from './AttendanceOverviewPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));
vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn()}));
vi.mock('../../api/downloadCsv', () => ({downloadCsv: vi.fn().mockResolvedValue(undefined)}));
vi.mock('../../contexts/toastContext.ts', () => ({useToast: () => ({addToast: vi.fn()})}));

const year = new Date().getFullYear();

const rows = [
    {memberId: '1', firstName: 'Jan', lastName: 'Novák', registrationNumber: 'ZBM0001', attended: 3, excused: 1, absent: 0},
];

const envelope = {_embedded: {attendanceOverview: rows}};

const eventTypes = [{value: 'type-1', prompt: 'Trénink'}];
const groups = [{value: 'group-1', prompt: 'Žáci'}];

const resource = {
    _links: {
        self: {href: 'http://localhost/api/attendance-overview'},
        eventTypeOptions: {href: 'http://localhost/api/attendance-overview/event-type-options'},
        trainingGroupOptions: {href: 'http://localhost/api/attendance-overview/training-group-options'},
    },
};

const requestedUrls = () => vi.mocked(useAuthorizedQuery).mock.calls.map(([url]) => url as string | undefined);
const lastOverviewUrl = () => requestedUrls().filter(u => u?.includes('year=')).at(-1)!;

const renderPage = (self = resource) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: self as never}));
    vi.mocked(useAuthorizedQuery).mockImplementation(((url?: string) => {
        if (url?.includes('event-type-options')) return {data: eventTypes};
        if (url?.includes('training-group-options')) return {data: groups};
        if (url?.includes('year=')) return {data: envelope};
        return {data: undefined};
    }) as never);
    return render(<MemoryRouter><AttendanceOverviewPage/></MemoryRouter>);
};

describe('AttendanceOverviewPage', () => {
    beforeEach(() => {
        localStorage.clear();
        vi.clearAllMocks();
    });

    it('lists rows for the current year sorted by name by default', () => {
        renderPage();

        expect(screen.getByText('Novák')).toBeInTheDocument();
        expect(lastOverviewUrl()).toContain(`year=${year}`);
        expect(lastOverviewUrl()).toContain('sort=lastName%2Casc');
    });

    it('requests the chosen year', async () => {
        renderPage();

        await userEvent.selectOptions(screen.getByLabelText('Rok'), String(year - 1));

        expect(lastOverviewUrl()).toContain(`year=${year - 1}`);
    });

    it('requests the chosen event type and training group', async () => {
        renderPage();

        await userEvent.selectOptions(screen.getByLabelText('Typ akce'), 'type-1');
        await userEvent.selectOptions(screen.getByLabelText('Tréninková skupina'), 'group-1');

        expect(lastOverviewUrl()).toContain('eventTypeId=type-1');
        expect(lastOverviewUrl()).toContain('trainingGroupId=group-1');
    });

    it('does not keep filters echoed in the self link after the user clears them', async () => {
        const echoed = {_links: {...resource._links, self: {href: 'http://localhost/api/attendance-overview?trainingGroupId=group-1'}}};
        renderPage(echoed);

        await userEvent.selectOptions(screen.getByLabelText('Tréninková skupina'), '');

        expect(lastOverviewUrl()).not.toContain('trainingGroupId');
    });

    it('requests rows sorted by the clicked column', async () => {
        renderPage();

        await userEvent.click(screen.getByText('Účast'));

        expect(lastOverviewUrl()).toContain('sort=attended%2Casc');
    });

    it('downloads the CSV with the applied filters and sort', async () => {
        renderPage();
        await userEvent.selectOptions(screen.getByLabelText('Tréninková skupina'), 'group-1');
        await userEvent.click(screen.getByText('Účast'));

        await userEvent.click(screen.getByRole('button', {name: /Stáhnout CSV/}));

        await waitFor(() => expect(downloadCsv).toHaveBeenCalledTimes(1));
        const [url, filename] = vi.mocked(downloadCsv).mock.calls[0];
        expect(url).toContain('trainingGroupId=group-1');
        expect(url).toContain('sort=attended%2Casc');
        expect(filename).toBe(`prehled-ucasti-${year}.csv`);
    });
});
