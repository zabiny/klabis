import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {type Mock, vi} from 'vitest';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {HalPageGate} from '../HalPageGate';
import {useEventsFilterState} from './useEventsFilterState';
import {FulltextSearchInput} from '../../components/UI/FulltextSearchInput';
import {TableCell} from '../../components/KlabisTable';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {mockHalResponse} from '../../__mocks__/halData';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const FilteredList = () => {
    const {filterValue, extraParams, handleFilterChange} = useEventsFilterState();

    return (
        <HalPageGate>
            {() => (
                <>
                    <FulltextSearchInput
                        value={filterValue.q}
                        onChange={q => handleFilterChange({...filterValue, q})}
                        placeholder="Search"
                        ariaLabel="Search"
                    />
                    <button onClick={() => handleFilterChange({...filterValue, eventTypeIds: ['type-b']})}>
                        Switch type
                    </button>
                    <HalEmbeddedTable extraParams={extraParams} emptyMessage="No events">
                        <TableCell column="name">Name</TableCell>
                    </HalEmbeddedTable>
                </>
            )}
        </HalPageGate>
    );
};

describe('Event table requests while a filter changes', () => {
    let fetchSpy: Mock;

    const requestedUrls = () => fetchSpy.mock.calls.map(([url]) => new URL(String(url), 'http://localhost'));
    const tableRequests = () => requestedUrls().filter(url => url.searchParams.has('size'));

    const respondTo = (url: string) => createMockResponse({
        ...mockHalResponse({
            _embedded: {eventList: [{id: '1', name: 'Autumn race'}]},
            page: {size: 10, totalElements: 1, totalPages: 1, number: 0},
        }),
        _links: {self: {href: url}},
    });

    // Only the first page and table loads answer, so the page keeps the self link of the first query
    // and the table stays in the loading state after a filter change.
    const answerFirstLoadOnly = () => {
        let pageAnswered = false;
        let tableAnswered = false;
        fetchSpy.mockImplementation((url: string) => {
            const isTable = new URL(url, 'http://localhost').searchParams.has('size');
            if (isTable ? tableAnswered : pageAnswered) return new Promise(() => {});
            if (isTable) tableAnswered = true; else pageAnswered = true;
            return Promise.resolve(respondTo(url));
        });
    };

    const renderList = async (entry: string) => {
        render(
            <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}})}>
                <MemoryRouter initialEntries={[entry]}>
                    <HalRouteProvider>
                        <FilteredList/>
                    </HalRouteProvider>
                </MemoryRouter>
            </QueryClientProvider>,
        );
        await screen.findByText('Autumn race');
    };

    const awaitNextTableRequest = async () => {
        await waitFor(() => expect(tableRequests()).toHaveLength(2));
        return tableRequests()[1].searchParams;
    };

    beforeEach(() => {
        localStorage.clear();
        fetchSpy = vi.fn();
        answerFirstLoadOnly();
        vi.stubGlobal('fetch', fetchSpy);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('does not send the old search text after the search is cleared', async () => {
        await renderList('/events?q=abc');

        await userEvent.clear(screen.getByRole('textbox', {name: 'Search'}));

        const params = await awaitNextTableRequest();
        expect(params.has('q')).toBe(false);
    });

    it('sends only the new event type after the event type is switched', async () => {
        await renderList('/events?eventTypeId=type-a');

        await userEvent.click(screen.getByRole('button', {name: 'Switch type'}));

        const params = await awaitNextTableRequest();
        expect(params.getAll('eventTypeId')).toEqual(['type-b']);
    });

    it('keeps the previous rows instead of the empty message while the next rows load', async () => {
        await renderList('/events');

        await userEvent.click(screen.getByRole('button', {name: 'Switch type'}));
        await awaitNextTableRequest();

        expect(screen.getByText('Autumn race')).toBeInTheDocument();
        expect(screen.queryByText('No events')).not.toBeInTheDocument();
    });

    it('keeps the URL filters the filter bar does not manage', async () => {
        await renderList('/events?status=ACTIVE&organizer=ZBM&deadlineWithin=P7D&notRegisteredBy=me');

        await userEvent.click(screen.getByRole('button', {name: 'Switch type'}));

        const params = await awaitNextTableRequest();
        expect(params.get('status')).toBe('ACTIVE');
        expect(params.get('organizer')).toBe('ZBM');
        expect(params.get('deadlineWithin')).toBe('P7D');
        expect(params.get('notRegisteredBy')).toBe('me');
    });
});
