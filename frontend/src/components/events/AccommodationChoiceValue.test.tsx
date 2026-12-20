import {describe, expect, it} from 'vitest';
import {render, screen} from '@testing-library/react';
import {AccommodationChoiceValue} from './AccommodationChoiceValue';

describe('AccommodationChoiceValue', () => {
    it('shows Ano with the status when accommodation is wanted', () => {
        const {container} = render(<AccommodationChoiceValue choice="WANTS_ACCOMMODATION" status="SUBSTITUTE"/>);
        expect(container).toHaveTextContent('Ano (náhradník)');
        expect(screen.getByTestId('accommodation-status')).toHaveTextContent('náhradník');
    });

    it('shows Ne without status when accommodation is not wanted', () => {
        const {container} = render(<AccommodationChoiceValue choice="NONE" status="PLACE"/>);
        expect(container).toHaveTextContent('Ne');
        expect(screen.queryByTestId('accommodation-status')).not.toBeInTheDocument();
    });
});
