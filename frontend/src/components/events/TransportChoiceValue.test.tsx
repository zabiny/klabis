import {describe, expect, it} from 'vitest';
import {render, screen} from '@testing-library/react';
import {TransportChoiceValue} from './TransportChoiceValue';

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
});
