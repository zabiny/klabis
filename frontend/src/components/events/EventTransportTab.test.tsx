import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {EventTransportTab} from './EventTransportTab';

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn(),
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
        <MemoryRouter>
            <EventTransportTab transportLink={{href: 'http://localhost:8443/api/events/1/transport'}}/>
        </MemoryRouter>,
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
});
