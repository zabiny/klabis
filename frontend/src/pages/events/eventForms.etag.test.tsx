import '@testing-library/jest-dom';
import {act, render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {type MockInstance, vi} from 'vitest';
import {EventDetailPage} from './EventDetailPage';
import {EventsPage} from './EventsPage';
import {HalRouteProvider} from '../../contexts/HalRouteContext.tsx';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {labels} from '../../localization';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 't', token_type: 'Bearer'})},
}));
vi.mock('../../hooks/useIsAuthReady', () => ({useIsAuthReady: () => true}));
vi.mock('../../contexts/authContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/authContext')>()),
    useAuth: () => ({getUser: () => ({memberId: 'm1'}), isAuthenticated: true, isLoading: false}),
}));

const ORIGIN = 'https://localhost:8443';
const EVENT_PATH = '/api/events/1';
const REGISTRATION_PATH = '/api/events/1/registrations/m1';
const link = (path: string) => ({href: `${ORIGIN}${path}`});

const createServer = () => {
    const state = {name: 'Jarní závod', eventEtag: '"e1"', siCardNumber: '1111111', registrationEtag: '"r1"'};
    const saves: Array<{method: string; path: string; ifMatch: string | undefined}> = [];
    let eventReadGate: Promise<void> = Promise.resolve();
    const reads: string[] = [];
    // what the server answers once the edit is no longer possible
    const closed = {editing: false, reads: false};

    const updateEvent = {method: 'PATCH', target: `${ORIGIN}${EVENT_PATH}`, properties: [{name: 'name', type: 'text'}]};
    const editRegistration = {
        method: 'PUT',
        target: `${ORIGIN}${REGISTRATION_PATH}`,
        properties: [{name: 'siCardNumber', prompt: 'SI čip', type: 'text'}],
    };
    const page = (name: string, rows: unknown[], path: string) => ({
        _embedded: {[name]: rows},
        page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
        _links: {self: link(path)},
    });

    const read = async (path: string): Promise<Response> => {
        reads.push(path);
        if (closed.reads) return createMockResponse({}, 500);
        if (path === '/api/events') {
            return createMockResponse(page('eventSummaryDtoList', [{
                name: state.name,
                eventDate: '2030-05-01',
                _links: {self: link(EVENT_PATH)},
                _templates: {updateEvent},
            }], '/api/events'));
        }
        if (path === EVENT_PATH) {
            await eventReadGate;
            return createMockResponse({
                name: state.name,
                eventDate: '2030-05-01',
                status: 'ACTIVE',
                _links: {
                    self: link(EVENT_PATH),
                    registrations: link(`${EVENT_PATH}/registrations`),
                    transport: link(`${EVENT_PATH}/transport`),
                },
                _templates: closed.editing ? {} : {updateEvent},
            }, 200, {ETag: state.eventEtag});
        }
        if (path === `${EVENT_PATH}/registrations`) {
            return createMockResponse(page('registrationDtoList', [{
                firstName: 'Jana',
                lastName: 'Nováková',
                _links: {self: link(`${REGISTRATION_PATH}?newRegistration=false`)},
                _templates: {editRegistration},
            }], path));
        }
        if (path === REGISTRATION_PATH) {
            return createMockResponse({
                firstName: 'Jana',
                lastName: 'Nováková',
                siCardNumber: state.siCardNumber,
                _links: {self: link(REGISTRATION_PATH), event: link(EVENT_PATH)},
                _templates: closed.editing ? {} : {editRegistration},
            }, 200, {ETag: state.registrationEtag});
        }
        if (path === `${EVENT_PATH}/transport`) {
            return createMockResponse({
                transportMode: 'CARPOOL',
                totals: {count: 0},
                members: [],
                cars: [],
                _links: {self: link(path)},
                _templates: {offerCar: {
                    method: 'POST',
                    title: 'Nabídnout auto',
                    target: `${ORIGIN}${path}/cars`,
                    properties: [{name: 'note', prompt: 'Poznámka', type: 'text'}],
                }},
            });
        }
        return createMockResponse(page('items', [], path));
    };

    vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
        const path = url.split('?')[0];
        if (init?.method === 'OPTIONS') return createMockResponse(null, 200, {Allow: 'POST'});
        if (!init?.method || init.method === 'GET') return read(path);

        const ifMatch = (init.headers as Record<string, string>)['If-Match'];
        saves.push({method: init.method, path, ifMatch});
        const current = path === EVENT_PATH ? state.eventEtag : path === REGISTRATION_PATH ? state.registrationEtag : undefined;
        if (ifMatch !== undefined && ifMatch !== current) {
            return createMockResponse({type: '/errors/concurrent-update'}, 412, {'Content-Type': 'application/problem+json'});
        }
        // an offered car is part of the driver's registration
        if (path === `${EVENT_PATH}/transport/cars`) state.registrationEtag = '"r2"';
        return createMockResponse(null, 204);
    }));

    return {
        state,
        closed,
        readsOf: (path: string) => reads.filter(read => read === path).length,
        savesOf: (path: string) => saves.filter(save => save.path === path).map(save => save.ifMatch),
        holdEventReads: () => {
            let release: () => void = () => {};
            eventReadGate = new Promise(resolve => {
                release = resolve;
            });
            return () => release();
        },
    };
};

describe('event and registration forms with ETag', () => {
    let queryClient: QueryClient;

    beforeEach(() => {
        localStorage.clear();
        queryClient = new QueryClient({defaultOptions: {queries: {retry: false, refetchOnWindowFocus: false}}});
    });

    afterEach(() => {
        queryClient.clear();
        vi.unstubAllGlobals();
        clock?.mockRestore();
    });

    let clock: MockInstance<() => number> | undefined;
    const aMinutePasses = () => {
        clock = vi.spyOn(Date, 'now').mockReturnValue(Date.now() + 60_000);
    };
    const settle = () => act(() => new Promise(resolve => setTimeout(resolve, 50)));

    const renderApp = (path: string) => render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={[path]}>
                <ToastProvider>
                    <HalRouteProvider>
                        <Routes>
                            <Route path="/events" element={<EventsPage/>}/>
                            <Route path="/events/:id" element={<EventDetailPage/>}/>
                        </Routes>
                    </HalRouteProvider>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>,
    );

    describe('registration dialog', () => {
        const openDialog = async () => {
            await userEvent.click(await screen.findByRole('button', {name: labels.templates.editRegistration}));
            const dialog = within(await screen.findByRole('dialog'));
            return {dialog, siCard: await dialog.findByLabelText(/SI čip/)};
        };
        const confirm = (dialog: ReturnType<typeof within>) =>
            userEvent.click(dialog.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));
        const close = async () => {
            await userEvent.keyboard('{Escape}');
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        };

        it('is refused when the registration changed and can save when opened again', async () => {
            const server = createServer();
            renderApp('/events/1');
            const first = await openDialog();
            Object.assign(server.state, {siCardNumber: '2222222', registrationEtag: '"r2"'});

            await confirm(first.dialog);

            expect(await first.dialog.findByText(/Data mezitím změnil někdo jiný/)).toBeInTheDocument();
            expect(first.siCard).toHaveValue('1111111');

            await close();
            const second = await openDialog();
            expect(second.siCard).toHaveValue('2222222');
            await confirm(second.dialog);

            await waitFor(() => expect(server.savesOf(REGISTRATION_PATH)).toEqual(['"r1"', '"r2"']));
            await waitFor(() => expect(second.dialog.queryByText(/Data mezitím změnil někdo jiný/)).not.toBeInTheDocument());
        });

        it.each([
            ['the registration can no longer be edited', 'editing'],
            ['the data cannot be loaded', 'reads'],
        ] as const)('refused stays open with its message and values when %s', async (_case, what) => {
            const server = createServer();
            renderApp('/events/1');
            const {dialog, siCard} = await openDialog();
            await userEvent.clear(siCard);
            await userEvent.type(siCard, '3333333');
            server.state.registrationEtag = '"r2"';
            server.closed[what] = true;
            const readsBefore = server.readsOf(REGISTRATION_PATH);

            await confirm(dialog);
            await dialog.findByText(/Data mezitím změnil někdo jiný/);
            await settle();

            expect(dialog.getByText(/Data mezitím změnil někdo jiný/)).toBeInTheDocument();
            expect(dialog.getByLabelText(/SI čip/)).toHaveValue('3333333');
            expect(server.readsOf(REGISTRATION_PATH)).toBe(readsBefore);

            await close();
        });

        it('opened after a car was offered on the transport tab uses the current registration', async () => {
            const server = createServer();
            renderApp('/events/1');
            await openDialog();
            await close();

            await userEvent.click(screen.getByRole('tab', {name: labels.events.tabs.transport}));
            await userEvent.click(await screen.findByRole('button', {name: 'Nabídnout auto'}));
            const carDialog = within(await screen.findByRole('dialog'));
            await userEvent.click(carDialog.getByRole('button', {name: /odeslat|uložit|nabídnout/i}));
            await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
            await userEvent.click(screen.getByRole('tab', {name: labels.events.tabs.registrations}));

            await confirm((await openDialog()).dialog);

            await waitFor(() => expect(server.savesOf(REGISTRATION_PATH)).toEqual(['"r2"']));
        });
    });

    describe('event edit', () => {
        const save = async () =>
            userEvent.click(await screen.findByRole('button', {name: labels.buttons.saveChanges}));
        const editButton = () => screen.findByRole('button', {name: labels.templates.updateEvent});

        it('sends If-Match from the event detail', async () => {
            const server = createServer();
            renderApp('/events/1');

            await userEvent.click(await editButton());
            await save();

            await waitFor(() => expect(server.savesOf(EVENT_PATH)).toEqual(['"e1"']));
        });

        it.each([
            ['the event can no longer be edited', 'editing'],
            ['the data cannot be loaded', 'reads'],
        ] as const)('refused stays open with its message and values when %s', async (_case, what) => {
            const server = createServer();
            renderApp('/events/1');
            await userEvent.click(await editButton());
            const name = await screen.findByDisplayValue('Jarní závod');
            await userEvent.type(name, ' 2');
            server.state.eventEtag = '"e2"';
            server.closed[what] = true;

            await save();
            await screen.findByText(/Data mezitím změnil někdo jiný/);
            await settle();

            expect(screen.getByText(/Data mezitím změnil někdo jiný/)).toBeInTheDocument();
            expect(screen.getByDisplayValue('Jarní závod 2')).toBeInTheDocument();
            expect(server.readsOf(EVENT_PATH)).toBe(1);

            await userEvent.click(screen.getByRole('button', {name: labels.buttons.cancel}));
            await waitFor(() => expect(server.readsOf(EVENT_PATH)).toBe(2));
        });

        it('started on a page loaded a while ago waits for the current data', async () => {
            const server = createServer();
            renderApp('/events/1');
            const edit = await editButton();
            Object.assign(server.state, {name: 'Nový název', eventEtag: '"e2"'});
            aMinutePasses();

            await userEvent.click(edit);

            expect(await screen.findByDisplayValue('Nový název')).toBeInTheDocument();
            expect(server.readsOf(EVENT_PATH)).toBe(2);
            await save();
            await waitFor(() => expect(server.savesOf(EVENT_PATH)).toEqual(['"e2"']));
        });

        it('started on a page just loaded does not load the data again', async () => {
            const server = createServer();
            renderApp('/events/1');

            await userEvent.click(await editButton());

            expect(await screen.findByDisplayValue('Jarní závod')).toBeInTheDocument();
            expect(server.readsOf(EVENT_PATH)).toBe(1);
        });

        it('shows the error instead of waiting when the current data cannot be loaded', async () => {
            const server = createServer();
            renderApp('/events/1');
            const edit = await editButton();
            server.closed.reads = true;
            aMinutePasses();

            await userEvent.click(edit);

            expect(await screen.findByText('Něco se pokazilo')).toBeInTheDocument();
        });

        it('sends If-Match when opened from the events list', async () => {
            const server = createServer();
            renderApp('/events');

            await userEvent.click(await editButton());
            await save();

            await waitFor(() => expect(server.savesOf(EVENT_PATH)).toEqual(['"e1"']));
        });

        it('opened from the list starts from reloaded data when the cached detail was invalidated', async () => {
            const server = createServer();
            queryClient.setQueryData(['authorized', EVENT_PATH], {
                name: 'Starý název',
                _links: {self: link(EVENT_PATH)},
                _templates: {updateEvent: {method: 'PATCH', properties: [{name: 'name', type: 'text'}]}},
                _etag: {value: '"e0"', path: EVENT_PATH},
            });
            await queryClient.invalidateQueries();
            renderApp('/events');

            await userEvent.click(await editButton());

            expect(await screen.findByDisplayValue('Jarní závod')).toBeInTheDocument();
            await save();
            await waitFor(() => expect(server.savesOf(EVENT_PATH)).toEqual(['"e1"']));
        });

        it('started while the detail is being reloaded waits for the reloaded data', async () => {
            const server = createServer();
            renderApp('/events/1');
            const edit = await editButton();
            Object.assign(server.state, {name: 'Nový název', eventEtag: '"e2"'});
            const release = server.holdEventReads();
            void queryClient.invalidateQueries();

            await userEvent.click(edit);
            expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
            release();

            expect(await screen.findByDisplayValue('Nový název')).toBeInTheDocument();
            expect(server.readsOf(EVENT_PATH)).toBe(2);
            await save();
            await waitFor(() => expect(server.savesOf(EVENT_PATH)).toEqual(['"e2"']));
        });
    });
});
