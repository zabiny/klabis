import {render, screen} from '@testing-library/react';
import {Card} from './Card';

describe('Card', () => {
    it('lets the caller replace its background', () => {
        render(<Card className="bg-primary-subtle" data-testid="card">Obsah</Card>);

        expect(screen.getByTestId('card')).toHaveClass('bg-primary-subtle');
        expect(screen.getByTestId('card')).not.toHaveClass('bg-surface-raised');
    });
});
