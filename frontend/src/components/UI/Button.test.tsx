import {render, screen} from '@testing-library/react';
import {Button} from './Button';

describe('Button Component', () => {
    it.each(['primary', 'secondary', 'ghost', 'danger', 'warning', 'danger-ghost', 'primary-ghost', 'warning-ghost'] as const)(
        'renders the %s variant as a button named by its text', (variant) => {
            render(<Button variant={variant}>Akce</Button>);
            expect(screen.getByRole('button', {name: 'Akce'})).toBeEnabled();
        });

    it('lets a caller replace the background of the primary variant, also under the mouse pointer', () => {
        render(<Button className="bg-red-600 hover:bg-red-700">Vybrat</Button>);
        const classes = screen.getByRole('button', {name: 'Vybrat'}).className;
        expect(classes).not.toMatch(/bg-primary/);
    });

    describe('Loading state', () => {
        it('should show spinner when loading', () => {
            const {container} = render(<Button loading>Saving</Button>);
            const spinner = container.querySelector('.animate-spin');
            expect(spinner).toBeInTheDocument();
        });

        it('should be disabled when loading', () => {
            render(<Button loading>Saving</Button>);
            expect(screen.getByRole('button', {name: 'Saving'})).toBeDisabled();
        });
    });

    describe('Sizes', () => {
        it.each(['sm', 'md', 'lg'] as const)('renders the %s size as a button named by its text', (size) => {
            render(<Button size={size}>Akce</Button>);
            expect(screen.getByRole('button', {name: 'Akce'})).toBeInTheDocument();
        });
    });

    describe('Full width', () => {
        it('should apply w-full when fullWidth is true', () => {
            render(<Button fullWidth>Full Width</Button>);
            expect(screen.getByRole('button', {name: 'Full Width'})).toHaveClass('w-full');
        });
    });

    describe('Children', () => {
        it('should render children text', () => {
            render(<Button>Submit</Button>);
            expect(screen.getByText('Submit')).toBeInTheDocument();
        });
    });
});
