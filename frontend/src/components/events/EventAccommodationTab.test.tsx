import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {ToastProvider} from '../../contexts/ToastContext';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {EventAccommodationTab} from './EventAccommodationTab';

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

const member = (id: string, allocationStatus: string) => ({
    allocationStatus,
    _links: {member: {href: `http://localhost:8443/api/users/${id}`}},
});

const names: Record<string, {firstName: string; lastName: string}> = {
    '/api/users/a': {firstName: 'Anna', lastName: 'Adamová'},
    '/api/users/b': {firstName: 'Beata', lastName: 'Bartošová'},
    '/api/users/c': {firstName: 'Cyril', lastName: 'Čech'},
    '/api/users/d': {firstName: 'Dana', lastName: 'Dvořáková'},
};

const renderTab = (accommodation: Record<string, unknown>) => {
    vi.mocked(useAuthorizedQuery).mockImplementation(((url: string) => ({
        data: url === '/api/events/1/accommodation' ? accommodation : names[url],
        isLoading: false,
        error: null,
        status: 'success',
    })) as unknown as typeof useAuthorizedQuery);
    return render(
        <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false}}})}>
            <ToastProvider>
                <MemoryRouter>
                    <EventAccommodationTab accommodationLink={{href: 'http://localhost:8443/api/events/1/accommodation'}}/>
                </MemoryRouter>
            </ToastProvider>
        </QueryClientProvider>,
    );
};

describe('EventAccommodationTab', () => {
    it('lists accommodated members first, then substitutes and members beyond capacity', () => {
        renderTab({
            members: [member('a', 'PLACE'), member('b', 'PLACE'), member('c', 'SUBSTITUTE'), member('d', 'NONE')],
            totals: {count: 2, capacity: 2, free: 0, missing: 2, substitutesWaiting: 1},
        });
        const accommodated = screen.getByTestId('accommodation-placed');
        const waiting = screen.getByTestId('accommodation-unplaced');
        expect(within(accommodated).getByText('Anna Adamová')).toBeInTheDocument();
        expect(within(accommodated).getByText('Beata Bartošová')).toBeInTheDocument();
        expect(within(accommodated).queryByText('Cyril Čech')).not.toBeInTheDocument();
        expect(within(waiting).getByText('Cyril Čech').closest('li')).toHaveTextContent('náhradník');
        expect(within(waiting).getByText('Dana Dvořáková').closest('li')).toHaveTextContent('již není kapacita');
        expect(accommodated.compareDocumentPosition(waiting) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });

    it('shows the totals with capacity, free beds and missing beds', () => {
        renderTab({
            members: [member('a', 'PLACE'), member('b', 'NONE')],
            totals: {count: 1, capacity: 1, free: 0, missing: 1, substitutesWaiting: 0},
        });
        expect(screen.getByText('Ubytování: 1 z 1 místa')).toBeInTheDocument();
        expect(screen.getByText('Volná místa: 0')).toBeInTheDocument();
        expect(screen.getByText('chybí 1 místo')).toBeInTheDocument();
    });

    it('shows only the interested count without a capacity limit', () => {
        renderTab({members: [member('a', 'PLACE')], totals: {count: 1}});
        expect(screen.getByText('Zájemců o ubytování: 1')).toBeInTheDocument();
        expect(screen.queryByText(/Volná místa/)).not.toBeInTheDocument();
        expect(screen.queryByTestId('accommodation-unplaced')).not.toBeInTheDocument();
    });

    it('shows an empty message without interested members', () => {
        renderTab({members: [], totals: {count: 0}});
        expect(screen.getByText('Zatím nikdo nechce využít ubytování.')).toBeInTheDocument();
    });
});
