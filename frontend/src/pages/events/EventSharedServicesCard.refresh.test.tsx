import '@testing-library/jest-dom';
import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, Route, Routes} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {EventDetailPage} from './EventDetailPage';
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
const TRANSPORT_PATH = `${EVENT_PATH}/transport`;
const REGISTRATION_PATH = `${EVENT_PATH}/registrations/m1`;
const link = (path: string) => ({href: `${ORIGIN}${path}`});

/** Every write seats one more member, as a new car or a changed registration would. */
const stubServer = () => {
    let seated = 1;
    const reads: string[] = [];
    const editRegistration = {
        method: 'PUT',
        target: `${ORIGIN}${REGISTRATION_PATH}`,
        properties: [{name: 'siCardNumber', prompt: 'SI čip', type: 'text'}],
    };
    const registration = {
        firstName: 'Jana',
        lastName: 'Nováková',
        siCardNumber: '1111111',
        _links: {self: link(REGISTRATION_PATH), event: link(EVENT_PATH)},
        _templates: {editRegistration},
    };

    const read = (path: string): unknown => {
        switch (path) {
            case EVENT_PATH:
                return {
                    name: 'Jarní závod',
                    status: 'ACTIVE',
                    _links: {
                        self: link(EVENT_PATH),
                        registrations: link(`${EVENT_PATH}/registrations`),
                        registeredList: link(`${EVENT_PATH}/registered-list`),
                        transport: link(TRANSPORT_PATH),
                    },
                };
            case `${EVENT_PATH}/registrations`:
                return {
                    _embedded: {registrationDtoList: [registration]},
                    page: {totalElements: 1, totalPages: 1, size: 10, number: 0},
                    _links: {self: link(path)},
                };
            case REGISTRATION_PATH:
                return registration;
            case TRANSPORT_PATH:
                return {
                    transportMode: 'CARPOOL',
                    totals: {count: seated, capacity: 4, free: 4 - seated, interested: seated, missing: 0},
                    members: [],
                    cars: [],
                    _links: {self: link(path)},
                    _templates: {offerCar: {
                        method: 'POST',
                        title: 'Nabídnout auto',
                        target: `${ORIGIN}${path}/cars`,
                        properties: [{name: 'note', prompt: 'Poznámka', type: 'text'}],
                    }},
                };
            default:
                return {};
        }
    };

    vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
        const path = url.split('?')[0];
        if (init?.method === 'OPTIONS') return createMockResponse(null, 200, {Allow: 'POST'});
        if (init?.method && init.method !== 'GET') {
            seated += 1;
            return createMockResponse(null, 204);
        }
        reads.push(path);
        return createMockResponse(read(path));
    }));

    return {readsOf: (path: string) => reads.filter(read => read === path).length};
};

const renderApp = (path: string) => render(
    <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
        <MemoryRouter initialEntries={[path]}>
            <ToastProvider>
                <HalRouteProvider>
                    <Routes>
                        <Route path="/events/:id" element={<EventDetailPage/>}/>
                    </Routes>
                </HalRouteProvider>
            </ToastProvider>
        </MemoryRouter>
    </QueryClientProvider>,
);

const sentence = (seated: number) =>
    `✔ Doprava: zajištěni všichni (${seated} z ${seated} ${seated === 1 ? 'zájemce' : 'zájemců'}, volných míst ${4 - seated})`;

describe('shared services block on the event page', () => {
    beforeEach(() => localStorage.clear());
    afterEach(() => vi.unstubAllGlobals());

    it('shares the overview with the transport tab and follows an offered car', async () => {
        const server = stubServer();
        renderApp('/events/1?tab=transport');
        expect(await screen.findByText(sentence(1))).toBeInTheDocument();
        expect(server.readsOf(TRANSPORT_PATH)).toBe(1);

        await userEvent.click(await screen.findByRole('button', {name: 'Nabídnout auto'}));
        const dialog = within(await screen.findByRole('dialog'));
        await userEvent.click(dialog.getByRole('button', {name: /odeslat|uložit|nabídnout/i}));

        expect(await screen.findByText(sentence(2))).toBeInTheDocument();
        expect(screen.getByText(labels.events.transportTab.seats(2, 4))).toBeInTheDocument();
    });

    it('follows a changed registration', async () => {
        stubServer();
        renderApp('/events/1');
        expect(await screen.findByText(sentence(1))).toBeInTheDocument();

        await userEvent.click(await screen.findByRole('button', {name: labels.templates.editRegistration}));
        const dialog = within(await screen.findByRole('dialog'));
        await dialog.findByLabelText(/SI čip/);
        await userEvent.click(dialog.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        await waitFor(() => expect(screen.getByText(sentence(2))).toBeInTheDocument());
    });
});
