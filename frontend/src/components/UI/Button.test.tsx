import {render, screen} from '@testing-library/react';
import {Button} from './Button';

describe('Button Component', () => {
    it.each([
        ['primary', ['bg-primary', 'text-on-primary']],
        ['secondary', ['bg-surface', 'text-text', 'border-border-strong']],
        ['ghost', ['bg-transparent', 'text-text']],
        ['danger', ['bg-danger', 'text-on-danger']],
        ['warning', ['bg-warning', 'text-surface']],
        ['danger-ghost', ['bg-transparent', 'text-danger', 'border-border-strong']],
        ['primary-ghost', ['bg-primary-subtle', 'text-primary-subtle-text']],
        ['warning-ghost', ['bg-warning-subtle', 'text-warning']],
    ] as const)('colours the %s variant', (variant, classes) => {
        render(<Button variant={variant}>Akce</Button>);
        expect(screen.getByRole('button', {name: 'Akce'})).toHaveClass(...classes);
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
        it.each([
            ['sm', 'min-h-control-sm', 'text-sm'],
            ['md', 'min-h-control-md', 'text-sm'],
            ['lg', 'min-h-control-lg', 'text-base'],
        ] as const)('sizes the %s button', (size, height, fontSize) => {
            render(<Button size={size}>Akce</Button>);
            expect(screen.getByRole('button', {name: 'Akce'})).toHaveClass(height, fontSize);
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
