import {describe, expect, it, vi} from 'vitest';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {TransportChoiceValue} from './TransportChoiceValue';

vi.mock('../../hooks/useAuthorizedFetch', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../hooks/useAuthorizedFetch')>()),
    useAuthorizedQuery: vi.fn(),
}));

describe('TransportChoiceValue', () => {
    it.each([
        ['PLACE', 'má místo'],
        ['SUBSTITUTE', 'náhradník'],
        ['NONE', 'již není kapacita pro dopravu'],
    ])('shows %s status next to Ano', (status, label) => {
        render(<TransportChoiceValue choice="WANTS_TRANSPORT" status={status}/>);
        expect(screen.getByText(/Ano/)).toBeInTheDocument();
        expect(screen.getByTestId('transport-seat-status')).toHaveTextContent(label);
    });

    it('shows only Ano without status', () => {
        render(<TransportChoiceValue choice="WANTS_TRANSPORT"/>);
        expect(screen.getByText('Ano')).toBeInTheDocument();
        expect(screen.queryByTestId('transport-seat-status')).not.toBeInTheDocument();
    });

    it('shows only Ne without transport choice', () => {
        render(<TransportChoiceValue choice="NONE" status="PLACE"/>);
        expect(screen.getByText('Ne')).toBeInTheDocument();
        expect(screen.queryByTestId('transport-seat-status')).not.toBeInTheDocument();
    });

    it.each([
        ['COMBINED', 'PLACE', 'autobus'],
        ['COMBINED', 'SUBSTITUTE', 'náhradník do autobusu'],
        ['COMBINED', 'NONE', 'zatím neusazen'],
        ['CARPOOL', 'NONE', 'zatím neusazen'],
    ])('in mode %s status %s shows "%s"', (mode, status, label) => {
        render(<TransportChoiceValue choice="WANTS_TRANSPORT" status={status} mode={mode}/>);
        expect(screen.getByText(/Ano/)).toBeInTheDocument();
        expect(screen.getByTestId('transport-seat-status')).toHaveTextContent(label);
    });

    it('shows "nabízí auto" for a driver', () => {
        render(<TransportChoiceValue choice="OFFERS_CAR" status="NONE" mode="CARPOOL"/>);
        expect(screen.getByText('nabízí auto')).toBeInTheDocument();
        expect(screen.queryByText('Ano')).not.toBeInTheDocument();
        expect(screen.queryByText('Ne')).not.toBeInTheDocument();
    });

    it('shows the driver name resolved from the transportDriver link', () => {
        vi.mocked(useAuthorizedQuery).mockReturnValue({
            data: {firstName: 'Petr', lastName: 'Novák'}, isLoading: false, error: null, status: 'success',
        } as unknown as ReturnType<typeof useAuthorizedQuery>);
        render(
            <QueryClientProvider client={new QueryClient()}>
                <MemoryRouter>
                    <TransportChoiceValue choice="WANTS_TRANSPORT" status="PLACE" mode="COMBINED"
                                          driverLink={{href: '/api/users/driver'}}/>
                </MemoryRouter>
            </QueryClientProvider>,
        );
        expect(screen.getByText(/Ano/)).toBeInTheDocument();
        expect(screen.getByTestId('transport-seat-status')).toHaveTextContent('auto: Petr Novák');
    });
});
