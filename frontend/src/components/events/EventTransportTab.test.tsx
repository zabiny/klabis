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
    transportStatus,
    carId,
    _links: {member: {href: `http://localhost:8443/api/users/${id}`}},
});

const names: Record<string, {firstName: string; lastName: string}> = {
    '/api/users/a': {firstName: 'Anna', lastName: 'Adamová'},
    '/api/users/b': {firstName: 'Beata', lastName: 'Bartošová'},
    '/api/users/c': {firstName: 'Cyril', lastName: 'Čech'},
};

const renderTab = (transport: Record<string, unknown>, busCapacity?: number) => {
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
                    <EventTransportTab transportLink={{href: 'http://localhost:8443/api/events/1/transport'}} busCapacity={busCapacity}/>
                </MemoryRouter>
            </ToastProvider>
        </QueryClientProvider>,
    );
};

describe('EventTransportTab', () => {
    describe('grouping', () => {
        const carOfA = {
            id: 'car-1', seats: 2, freeSeats: 1, passengers: [],
            _links: {driver: {href: 'http://localhost:8443/api/users/a'}},
        };

        it('lists the bus first with its seated members, capacity and free seats, then the cars, then the members without a place', () => {
            renderTab({
                transportMode: 'COMBINED',
                cars: [carOfA],
                members: [member('a', 'PLACE'), member('b', 'SUBSTITUTE'), member('c', 'NONE'), member('d', 'PLACE', 'car-1')],
                totals: {count: 2, capacity: 3, free: 1, missing: 1, substitutesWaiting: 1},
            }, 1);
            const bus = screen.getByTestId('transport-bus');
            expect(within(bus).getByText('Autobus')).toBeInTheDocument();
            expect(within(bus).getByText('Anna Adamová')).toBeInTheDocument();
            expect(bus).toHaveTextContent('0 z 1 volných míst');
            const car = screen.getByTestId('transport-car-car-1');
            const unplaced = screen.getByTestId('transport-unplaced');
            expect(within(unplaced).getByText('Bez místa')).toBeInTheDocument();
            expect(within(unplaced).getByText('Beata Bartošová').closest('li')).toHaveTextContent('náhradník do autobusu');
            expect(within(unplaced).getByText('Cyril Čech').closest('li')).toHaveTextContent('zatím neusazen');
            expect(within(unplaced).queryByText('Anna Adamová')).not.toBeInTheDocument();
            expect(bus.compareDocumentPosition(car) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
            expect(car.compareDocumentPosition(unplaced) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
        });

        it('shows the bus and members without a place, no cars, in the club bus mode', () => {
            renderTab({
                transportMode: 'CLUB_BUS',
                cars: [],
                members: [member('a', 'PLACE'), member('b', 'SUBSTITUTE'), member('c', 'NONE')],
                totals: {count: 1, capacity: 1, free: 0, missing: 1, substitutesWaiting: 1},
            }, 1);
            expect(within(screen.getByTestId('transport-bus')).getByText('Anna Adamová')).toBeInTheDocument();
            const unplaced = screen.getByTestId('transport-unplaced');
            expect(within(unplaced).getByText('Beata Bartošová').closest('li')).toHaveTextContent('náhradník');
            expect(within(unplaced).getByText('Cyril Čech').closest('li')).toHaveTextContent('již není kapacita pro dopravu');
            expect(screen.queryByText('Auta')).not.toBeInTheDocument();
        });

        it('holds every member in an unlimited bus without a capacity line or an unplaced section', () => {
            renderTab({
                transportMode: 'CLUB_BUS',
                cars: [],
                members: [member('a', 'PLACE'), member('b', 'PLACE')],
                totals: {count: 2, substitutesWaiting: 0, missing: 0},
            });
            const bus = screen.getByTestId('transport-bus');
            expect(within(bus).getByText('Anna Adamová')).toBeInTheDocument();
            expect(within(bus).getByText('Beata Bartošová')).toBeInTheDocument();
            expect(bus).not.toHaveTextContent('volných míst');
            expect(screen.queryByTestId('transport-unplaced')).not.toBeInTheDocument();
        });

        it('shows no bus in the carpool mode and words members without a car as not seated', () => {
            renderTab({
                transportMode: 'CARPOOL',
                cars: [carOfA],
                members: [member('b', 'NONE')],
                totals: {count: 0, capacity: 2, free: 2, missing: 0, substitutesWaiting: 0},
            });
            expect(screen.queryByTestId('transport-bus')).not.toBeInTheDocument();
            expect(screen.queryByText('Autobus')).not.toBeInTheDocument();
            expect(within(screen.getByTestId('transport-unplaced')).getByText('Beata Bartošová').closest('li'))
                .toHaveTextContent('zatím neusazen');
        });

        it('lists a member seated in a car only in that car', () => {
            renderTab({
                transportMode: 'CARPOOL',
                cars: [{...carOfA, passengers: [{_links: {member: {href: 'http://localhost:8443/api/users/b'}}}]}],
                members: [member('b', 'PLACE', 'car-1')],
                totals: {count: 1, capacity: 2, free: 1, missing: 0, substitutesWaiting: 0},
            });
            expect(within(screen.getByTestId('transport-car-car-1')).getByText('Beata Bartošová')).toBeInTheDocument();
            expect(screen.queryByTestId('transport-member-b')).not.toBeInTheDocument();
            expect(screen.queryByTestId('transport-unplaced')).not.toBeInTheDocument();
        });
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
        expect(screen.queryByTestId('transport-unplaced')).not.toBeInTheDocument();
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
