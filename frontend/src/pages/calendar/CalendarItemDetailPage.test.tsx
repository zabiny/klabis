import '@testing-library/jest-dom';
import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter, useLocation} from 'react-router-dom';
import {vi} from 'vitest';
import {HalRouteContext} from '../../contexts/halRouteContext.ts';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {HalFormProvider} from '../../contexts/HalFormContext';
import {
    createTestQueryClient,
    halRouteValue,
    LocationProbe,
    stubFetch as stubWriteFetch,
    ToastProbe,
} from '../../__mocks__/halDialogTest.tsx';
import {createMockResponse} from '../../__mocks__/mockFetch.ts';
import type {HalResponse} from '../../api';
import CalendarItemDetailPage from './CalendarItemDetailPage';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn().mockReturnValue({data: [], isLoading: false, error: null}),
}));

const ITEM_HREF = 'http://localhost:8443/api/calendar-items/7';
const TAGS_PATH = '/api/tags/assigned/CALENDAR_ITEM/7';
const SELECTION_PATH = '/api/calendar-items/7/tags';

const changeCalendarItemTagsTemplate = {
    method: 'PUT',
    target: `${ITEM_HREF}/tags`,
    title: 'Upravit štítky',
    properties: [{
        name: 'tagIds',
        prompt: 'Štítky',
        type: 'checkboxGroup',
        multiple: true,
        options: {inline: [{value: 'tag-a', prompt: 'Dorost'}, {value: 'tag-b', prompt: 'Žáci'}]},
    }],
};

const itemResource = (extra: Record<string, unknown> = {}): HalResponse => ({
    id: '7',
    name: 'Soustředění',
    startDate: '2025-06-10',
    endDate: '2025-06-10',
    _links: {self: {href: ITEM_HREF}, tags: {href: `http://localhost:8443${TAGS_PATH}`}},
    ...extra,
} as HalResponse);

const SearchProbe = () => <span data-testid="search">{useLocation().search}</span>;

const renderPage = (resource: HalResponse) => {
    render(
        <QueryClientProvider client={createTestQueryClient()}>
            <MemoryRouter initialEntries={['/calendar-items/7']}>
                <ToastProvider>
                    <HalFormProvider>
                        <HalRouteContext.Provider value={halRouteValue(resource, '/calendar-items/7')}>
                            <CalendarItemDetailPage/>
                            <ToastProbe/>
                            <LocationProbe/>
                            <SearchProbe/>
                        </HalRouteContext.Provider>
                    </HalFormProvider>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

const stubFetch = (assigned: unknown[]) => {
    const fetchSpy = vi.fn(async (url: string, init?: RequestInit) => {
        if (init?.method === 'OPTIONS') return createMockResponse(null, 200, {Allow: 'GET, PUT'});
        if (url.includes(TAGS_PATH)) return createMockResponse(assigned, 200);
        if (url.includes(SELECTION_PATH)) return createMockResponse({tagIds: ['tag-b']}, 200);
        return createMockResponse({}, 200);
    });
    vi.stubGlobal('fetch', fetchSpy);
    return fetchSpy;
};

describe('CalendarItemDetailPage tags', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('shows the Štítky row with the tags of the item', async () => {
        stubFetch([{id: 'tag-a', name: 'Dorost'}]);

        renderPage(itemResource());

        expect(await screen.findByText('Dorost')).toBeInTheDocument();
        expect(screen.getByText('Štítky')).toBeInTheDocument();
    });

    it('shows no Štítky row for an untagged item', async () => {
        const fetchSpy = stubFetch([]);

        renderPage(itemResource());

        await waitFor(() => expect(fetchSpy.mock.calls.some(([url]) => String(url).includes(TAGS_PATH))).toBe(true));
        expect(screen.queryByText('Štítky')).not.toBeInTheDocument();
    });

    it('offers the tag dialog only when the template is present', async () => {
        const user = userEvent.setup();
        stubFetch([]);
        renderPage(itemResource({_templates: {changeCalendarItemTags: changeCalendarItemTagsTemplate}}));

        await user.click(await screen.findByRole('button', {name: 'Upravit štítky'}));

        expect(await screen.findByRole('checkbox', {name: 'Dorost'})).not.toBeChecked();
        expect(screen.getByRole('checkbox', {name: 'Žáci'})).toBeChecked();
    });

    it('labels the template buttons in Czech', async () => {
        stubFetch([]);
        const bare = {method: 'PUT', target: ITEM_HREF, properties: []};
        renderPage(itemResource({
            _templates: {
                changeCalendarItemTags: {...changeCalendarItemTagsTemplate, title: undefined},
                updateCalendarItem: bare,
                deleteCalendarItem: {...bare, method: 'DELETE'},
            },
        }));

        expect(await screen.findByRole('button', {name: 'Upravit štítky'})).toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Upravit'})).toBeInTheDocument();
        expect(screen.getByRole('button', {name: 'Smazat'})).toBeInTheDocument();
    });

    it('offers no tag action when the template is absent', () => {
        stubFetch([]);

        renderPage(itemResource());

        expect(screen.queryByRole('button', {name: 'Upravit štítky'})).not.toBeInTheDocument();
    });
});

describe('CalendarItemDetailPage update and delete', () => {
    const updateCalendarItemTemplate = {
        method: 'PUT',
        target: ITEM_HREF,
        title: 'Upravit',
        properties: [
            {name: 'name', prompt: 'Název', type: 'text', required: true},
            {name: 'startDate', prompt: 'Od', type: 'date', required: true},
            {name: 'endDate', prompt: 'Do', type: 'date', required: true},
        ],
    };
    const deleteCalendarItemTemplate = {method: 'DELETE', target: ITEM_HREF, title: 'Smazat', properties: []};

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('submits the renamed item to the updateCalendarItem target', async () => {
        const user = userEvent.setup();
        const {writeCalls} = stubWriteFetch(url => (url.includes(TAGS_PATH) ? [] : {}));
        renderPage(itemResource({_templates: {updateCalendarItem: updateCalendarItemTemplate}}));

        await user.click(await screen.findByRole('button', {name: 'Upravit'}));
        const nameInput = await screen.findByRole('textbox', {name: /Název/});
        await user.clear(nameInput);
        await user.type(nameInput, 'Soustředění jaro');
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        const [url, init] = writeCalls()[0] as [string, RequestInit];
        expect(url).toBe('/api/calendar-items/7');
        expect(init.method).toBe('PUT');
        expect(JSON.parse(init.body as string)).toMatchObject({name: 'Soustředění jaro'});
        expect(await screen.findByTestId('toast')).toHaveTextContent(/úspěšně uloženo/i);
    });

    it('sends DELETE to the deleteCalendarItem target after confirmation', async () => {
        const user = userEvent.setup();
        const {writeCalls} = stubWriteFetch(url => (url.includes(TAGS_PATH) ? [] : {}));
        renderPage(itemResource({_templates: {deleteCalendarItem: deleteCalendarItemTemplate}}));

        await user.click(await screen.findByRole('button', {name: 'Smazat'}));
        expect(writeCalls()).toHaveLength(0);
        await user.click(await within(await screen.findByRole('dialog')).findByRole('button', {name: 'Smazat'}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        const [url, init] = writeCalls()[0] as [string, RequestInit];
        expect(url).toBe('/api/calendar-items/7');
        expect(init.method).toBe('DELETE');
        await waitFor(() => expect(screen.queryByTestId('modal-title')).not.toBeInTheDocument());
        expect(screen.getByTestId('location').textContent).toBe('/calendar-items');
        expect(screen.getByTestId('search')).toHaveTextContent('?referenceDate=2025-06-10');
    });
});

describe('CalendarItemDetailPage event link', () => {
    it('links an event-derived item to its event', () => {
        stubFetch([]);
        renderPage(itemResource({
            _links: {self: {href: ITEM_HREF}, event: {href: 'http://localhost:8443/api/events/5'}},
        }));

        expect(screen.getByRole('link', {name: 'Zobrazit akci'})).toHaveAttribute('href', '/events/5');
        vi.unstubAllGlobals();
    });
});
