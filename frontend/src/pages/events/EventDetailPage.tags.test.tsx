import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {HalRouteContext} from '../../contexts/halRouteContext.ts';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {HalFormProvider} from '../../contexts/HalFormContext';
import {createTestQueryClient, halRouteValue} from '../../__mocks__/halDialogTest.tsx';
import {createMockResponse} from '../../__mocks__/mockFetch.ts';
import type {HalResponse} from '../../api';
import {EventDetailPage} from './EventDetailPage';

vi.mock('../../hooks/useNow', () => ({useNow: () => new Date()}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn().mockReturnValue({data: [], isLoading: false, error: null}),
}));

const EVENT_HREF = 'http://localhost:8443/api/events/1';
const TAGS_HREF = 'http://localhost:8443/api/tags/assigned/EVENT/1';
const SELECTION_HREF = `${EVENT_HREF}/tags`;
const TAGS_PATH = '/api/tags/assigned/EVENT/1';
const SELECTION_PATH = '/api/events/1/tags';

const changeEventTagsTemplate = {
    method: 'PUT',
    target: SELECTION_HREF,
    title: 'Upravit štítky',
    properties: [{
        name: 'tagIds',
        prompt: 'Štítky',
        type: 'checkboxGroup',
        multiple: true,
        options: {
            inline: [
                {value: 'tag-a', prompt: 'Dorost'},
                {value: 'tag-b', prompt: 'Žáci'},
                {value: 'tag-c', prompt: 'Elite'},
            ],
        },
    }],
};

const eventResource = (extra: Record<string, unknown> = {}): HalResponse => ({
    name: 'Jarní závod 2025',
    eventDate: '2025-04-15',
    status: 'ACTIVE',
    _links: {self: {href: EVENT_HREF}, tags: {href: TAGS_HREF}},
    ...extra,
} as HalResponse);

const renderPage = (resource: HalResponse, refetch = vi.fn().mockResolvedValue(undefined)) => {
    const queryClient = createTestQueryClient();
    render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/events/1']}>
                <ToastProvider>
                    <HalFormProvider>
                        <HalRouteContext.Provider value={{...halRouteValue(resource, '/events/1'), refetch}}>
                            <EventDetailPage/>
                        </HalRouteContext.Provider>
                    </HalFormProvider>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
    return {refetch};
};

const stubFetch = (respond: (url: string) => unknown) => {
    const fetchSpy = vi.fn(async (url: string, init?: RequestInit) => {
        if (init?.method === 'OPTIONS') return createMockResponse(null, 200, {Allow: 'GET, PUT'});
        return createMockResponse(respond(url), 200);
    });
    vi.stubGlobal('fetch', fetchSpy);
    const writeCalls = () => fetchSpy.mock.calls.filter(([, init]) => init?.method === 'PUT');
    return {fetchSpy, writeCalls};
};

const respondWith = (assigned: unknown[]) => (url: string) => {
    if (url.includes(TAGS_PATH)) return assigned;
    if (url.includes(SELECTION_PATH)) return {tagIds: ['tag-b']};
    return {};
};

describe('EventDetailPage tags', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('shows the tags loaded through the tags link', async () => {
        stubFetch(respondWith([{id: 'tag-a', name: 'Dorost'}, {id: 'tag-b', name: 'Žáci'}]));

        renderPage(eventResource());

        expect(await screen.findByText('Dorost')).toBeInTheDocument();
        expect(screen.getByText('Žáci')).toBeInTheDocument();
        expect(screen.getByText('Štítky')).toBeInTheDocument();
    });

    it('hides the tags row when the event has no tags', async () => {
        const {fetchSpy} = stubFetch(respondWith([]));

        renderPage(eventResource());

        await waitFor(() => expect(fetchSpy.mock.calls.some(([url]) => String(url).includes(TAGS_PATH))).toBe(true));
        expect(screen.queryByText('Štítky')).not.toBeInTheDocument();
    });

    it('offers no tag action when the template is absent', () => {
        stubFetch(respondWith([]));

        renderPage(eventResource());

        expect(screen.queryByRole('button', {name: 'Upravit štítky'})).not.toBeInTheDocument();
    });

    it('offers only the template options and checks the own attached tags', async () => {
        const user = userEvent.setup();
        stubFetch(respondWith([{id: 'tag-b', name: 'Žáci'}]));
        renderPage(eventResource({_templates: {changeEventTags: changeEventTagsTemplate}}));

        await user.click(await screen.findByRole('button', {name: 'Upravit štítky'}));

        const dorost = await screen.findByRole('checkbox', {name: 'Dorost'});
        expect(dorost).not.toBeChecked();
        expect(screen.getByRole('checkbox', {name: 'Žáci'})).toBeChecked();
        expect(screen.getByRole('checkbox', {name: 'Elite'})).not.toBeChecked();
        expect(screen.getAllByRole('checkbox')).toHaveLength(3);
    });

    it('saves the selected tags and refreshes the detail', async () => {
        const user = userEvent.setup();
        const {fetchSpy, writeCalls} = stubFetch(respondWith([{id: 'tag-b', name: 'Žáci'}]));
        renderPage(eventResource({_templates: {changeEventTags: changeEventTagsTemplate}}));

        const tagsFetches = () => fetchSpy.mock.calls.filter(([url, init]) =>
            String(url).includes(TAGS_PATH) && init?.method !== 'OPTIONS').length;

        await user.click(await screen.findByRole('button', {name: 'Upravit štítky'}));
        await user.click(await screen.findByRole('checkbox', {name: 'Dorost'}));
        const before = tagsFetches();
        await user.click(screen.getByRole('button', {name: /uložit|odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        await waitFor(() => expect(tagsFetches()).toBeGreaterThan(before));
        const [url, init] = writeCalls()[0];
        expect(String(url)).toContain(SELECTION_PATH);
        expect((init as RequestInit).method).toBe('PUT');
        expect(JSON.parse((init as RequestInit).body as string)).toEqual({tagIds: ['tag-b', 'tag-a']});
    });
});
