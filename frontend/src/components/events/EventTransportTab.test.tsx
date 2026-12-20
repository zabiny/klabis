import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {ToastProvider} from '../../contexts/ToastContext';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {EventTransportTab} from './EventTransportTab';

vi.mock('../../hooks/useAuthorizedFetch', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../hooks/useAuthorizedFetch')>()),
    useAuthorizedQuery: vi.fn(),
}));
vi.mock('../../hooks/useRootNavigation', () => ({
    useRootNavigation: vi.fn().mockReturnValue({data: [], isLoading: false, error: null}),
}));
vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 't', token_type: 'Bearer'})},
}));
vi.mock('../../hooks/useHalFormGetAvailability', () => ({
    useHalFormGetAvailability: vi.fn(() => ({isGetAllowed: false, isLoading: false, error: null})),
}));
vi.mock('../../hooks/useIsAuthReady', () => ({useIsAuthReady: () => true}));

const member = (id: string, transportStatus: string, carId?: string) => ({
    memberId: id,
    transportStatus,
    carId,
    _links: {member: {href: `http://localhost:8443/api/users/${id}`}},
});

const names: Record<string, {firstName: string; lastName: string}> = {
    '/api/users/a': {firstName: 'Anna', lastName: 'Adamová'},
    '/api/users/b': {firstName: 'Beata', lastName: 'Bartošová'},
    '/api/users/c': {firstName: 'Cyril', lastName: 'Čech'},
};

const renderTab = (transport: Record<string, unknown>) => {
    vi.mocked(useAuthorizedQuery).mockImplementation(((url: string) => ({
        data: url === '/api/events/1/transport' ? transport : names[url],
        isLoading: false,
        error: null,
        status: 'success',
    })) as unknown as typeof useAuthorizedQuery);
    return render(
        <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
            <ToastProvider>
                <MemoryRouter>
                    <EventTransportTab transportLink={{href: 'http://localhost:8443/api/events/1/transport'}}/>
                </MemoryRouter>
            </ToastProvider>
        </QueryClientProvider>,
    );
};

describe('EventTransportTab', () => {
    it('lists members by resolved name with combined-mode statuses', () => {
        renderTab({
            transportMode: 'COMBINED',
            members: [member('a', 'PLACE'), member('b', 'SUBSTITUTE'), member('c', 'NONE')],
            totals: {count: 1, capacity: 1, free: 0, missing: 1, substitutesWaiting: 1},
        });
        const rows = screen.getAllByRole('listitem');
        expect(rows[0]).toHaveTextContent('Anna Adamová');
        expect(rows[0]).toHaveTextContent('autobus');
        expect(rows[1]).toHaveTextContent('Beata Bartošová');
        expect(rows[1]).toHaveTextContent('náhradník do autobusu');
        expect(rows[2]).toHaveTextContent('Cyril Čech');
        expect(rows[2]).toHaveTextContent('zatím neusazen');
    });

    it('words carpool members without a car as not seated', () => {
        renderTab({
            transportMode: 'CARPOOL',
            members: [member('a', 'NONE')],
            totals: {count: 0, capacity: 0, free: 0, missing: 1, substitutesWaiting: 0},
        });
        expect(screen.getByRole('listitem')).toHaveTextContent('zatím neusazen');
    });

    it('shows a member in a car as in car', () => {
        renderTab({
            transportMode: 'CARPOOL',
            members: [member('a', 'PLACE', 'car-1')],
            totals: {count: 1, capacity: 1, free: 0, missing: 0, substitutesWaiting: 0},
        });
        expect(screen.getByRole('listitem')).toHaveTextContent('auto');
    });

    it('keeps the club bus wording in the club bus mode', () => {
        renderTab({
            transportMode: 'CLUB_BUS',
            members: [member('a', 'PLACE')],
            totals: {count: 1, capacity: 1, free: 0, missing: 0, substitutesWaiting: 0},
        });
        expect(screen.getByRole('listitem')).toHaveTextContent('má místo');
    });

    it('shows totals with free and missing seats', () => {
        renderTab({
            transportMode: 'CARPOOL',
            members: [member('a', 'NONE')],
            totals: {count: 1, capacity: 5, free: 4, missing: 2, substitutesWaiting: 0},
        });
        expect(screen.getByText('Doprava: 1 z 5 míst')).toBeInTheDocument();
        expect(screen.getByText('Volná místa: 4')).toBeInTheDocument();
        expect(screen.getByText('chybí 2 místa')).toBeInTheDocument();
    });

    it('shows 0 z 0 without seats and no missing line when nothing is missing', () => {
        renderTab({
            transportMode: 'CARPOOL',
            members: [],
            totals: {count: 0, capacity: 0, free: 0, missing: 0, substitutesWaiting: 0},
        });
        expect(screen.getByText('Doprava: 0 z 0 míst')).toBeInTheDocument();
        expect(screen.queryByText(/chybí/)).not.toBeInTheDocument();
        expect(screen.queryByRole('listitem')).not.toBeInTheDocument();
    });

    describe('cars', () => {
        const offerCar = {
            method: 'POST', target: 'http://localhost:8443/api/events/1/transport/cars',
            properties: [{name: 'seats', type: 'number', required: true}, {name: 'note', type: 'text'}],
        };
        const car = (withTemplates: boolean) => ({
            id: 'car-1', seats: 3, freeSeats: 2, note: 'Odjezd v 7:00 z Kobylis',
            _links: {driver: {href: 'http://localhost:8443/api/users/a'}},
            passengers: [{_links: {member: {href: 'http://localhost:8443/api/users/b'}}}],
            _templates: withTemplates ? {
                updateCar: {method: 'PATCH', target: 'http://localhost:8443/api/events/1/transport/cars/car-1',
                    properties: [{name: 'seats', type: 'number', required: true}, {name: 'note', type: 'text'}]},
                cancelCar: {method: 'DELETE', target: 'http://localhost:8443/api/events/1/transport/cars/car-1', properties: []},
            } : undefined,
        });
        const base = {
            transportMode: 'CARPOOL', members: [],
            totals: {count: 1, capacity: 3, free: 2, missing: 0, substitutesWaiting: 0},
        };

        it('lists a car with the resolved driver, passenger, seats and note', () => {
            renderTab({...base, cars: [car(false)]});
            const card = screen.getByTestId('transport-car-car-1');
            expect(within(card).getByText('Anna Adamová')).toBeInTheDocument();
            expect(within(card).getByText('Beata Bartošová')).toBeInTheDocument();
            expect(card).toHaveTextContent('2 z 3 volných míst');
            expect(card).toHaveTextContent('Odjezd v 7:00 z Kobylis');
        });

        it('offers no actions without templates', () => {
            renderTab({...base, cars: [car(false)]});
            expect(screen.queryByRole('button', {name: 'Nabídnout auto'})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: 'Upravit auto'})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: 'Zrušit auto'})).not.toBeInTheDocument();
        });

        it('shows the empty state when there are no cars', () => {
            renderTab({...base, cars: []});
            expect(screen.getByText('Zatím nikdo nenabídl auto.')).toBeInTheDocument();
        });

        it('opens the offer dialog from the offerCar template', async () => {
            renderTab({...base, cars: [], _templates: {offerCar}});
            await userEvent.click(screen.getByRole('button', {name: 'Nabídnout auto'}));
            expect(await screen.findByRole('dialog')).toBeInTheDocument();
            expect(within(screen.getByRole('dialog')).getByText('Nabídnout auto')).toBeInTheDocument();
            expect(within(screen.getByRole('dialog')).getByLabelText(/Počet míst/)).toBeInTheDocument();
        });

        const seatPassenger = {
            method: 'POST', target: 'http://localhost:8443/api/events/1/transport/cars/car-1/passengers',
            properties: [{name: 'memberId', type: 'text', required: true,
                options: {inline: [{value: 'c', prompt: 'Cyril Čech'}]}}],
        };
        const unseatPassenger = {
            method: 'DELETE', target: 'http://localhost:8443/api/events/1/transport/cars/car-1/passengers/b', properties: [],
        };
        const seatingCar = (templates: boolean) => {
            const base = car(false);
            return {
                ...base,
                _templates: templates ? {seatPassenger} : undefined,
                passengers: [{...base.passengers[0], _templates: templates ? {unseatPassenger} : undefined}],
            };
        };

        it('opens the seat dialog from the seatPassenger template', async () => {
            renderTab({...base, cars: [seatingCar(true)]});
            await userEvent.click(screen.getByRole('button', {name: 'Přisednout'}));
            expect(await screen.findByRole('dialog')).toBeInTheDocument();
        });

        it('opens the unseat dialog from the unseatPassenger template', async () => {
            renderTab({...base, cars: [seatingCar(true)]});
            await userEvent.click(screen.getByRole('button', {name: 'Vystoupit'}));
            expect(await screen.findByRole('dialog')).toBeInTheDocument();
        });

        it('offers no seating actions without the templates', () => {
            renderTab({...base, cars: [seatingCar(false)]});
            expect(screen.queryByRole('button', {name: 'Přisednout'})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: 'Vystoupit'})).not.toBeInTheDocument();
        });

        it('names the driver in the status of a seated member', () => {
            renderTab({...base, cars: [car(false)], members: [member('b', 'PLACE', 'car-1')]});
            expect(screen.getByTestId('transport-member-b')).toHaveTextContent('auto: Anna Adamová');
        });

        it('opens the edit and cancel dialogs from the car templates', async () => {
            renderTab({...base, cars: [car(true)]});
            await userEvent.click(screen.getByRole('button', {name: 'Upravit auto'}));
            expect(await screen.findByRole('dialog')).toBeInTheDocument();
            await userEvent.click(screen.getByRole('button', {name: 'Zrušit'}));
            await userEvent.click(screen.getByRole('button', {name: 'Zrušit auto'}));
            expect(await screen.findByRole('dialog')).toBeInTheDocument();
        });
    });
});
