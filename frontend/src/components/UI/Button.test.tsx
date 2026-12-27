import {render, screen} from '@testing-library/react';
import {Button} from './Button';

describe('Button Component', () => {
    describe('Variants', () => {
        it('should render primary variant by default', () => {
            render(<Button>Click me</Button>);
            expect(screen.getByRole('button', {name: 'Click me'})).toHaveClass('bg-primary');
        });

        it('should render secondary variant', () => {
            render(<Button variant="secondary">Click me</Button>);
            expect(screen.getByRole('button', {name: 'Click me'})).toHaveClass('bg-surface');
        });

        it('should render ghost variant', () => {
            render(<Button variant="ghost">Click me</Button>);
            expect(screen.getByRole('button', {name: 'Click me'})).toHaveClass('bg-transparent');
        });

        it('should render danger variant', () => {
            render(<Button variant="danger">Click me</Button>);
            expect(screen.getByRole('button', {name: 'Click me'})).toHaveClass('bg-error');
        });

        it('should render warning variant', () => {
            render(<Button variant="warning">Odhlásit se</Button>);
            expect(screen.getByRole('button', {name: 'Odhlásit se'})).toHaveClass('bg-warning');
        });

        it('should render danger-ghost variant with error text on soft background', () => {
            render(<Button variant="danger-ghost">Odhlásit</Button>);
            const btn = screen.getByRole('button', {name: 'Odhlásit'});
            expect(btn).toHaveClass('text-error', 'bg-error-bg');
        });

        it('should render primary-ghost variant with primary text on subtle background', () => {
            render(<Button variant="primary-ghost">Přihlásit se</Button>);
            const btn = screen.getByRole('button', {name: 'Přihlásit se'});
            expect(btn).toHaveClass('text-primary-on-subtle');
            expect(btn).toHaveClass('bg-primary-subtle');
        });

        it('should render warning-ghost variant with warning text on subtle background', () => {
            render(<Button variant="warning-ghost">Odhlásit se</Button>);
            const btn = screen.getByRole('button', {name: 'Odhlásit se'});
            expect(btn).toHaveClass('text-warning');
            expect(btn).toHaveClass('bg-warning-bg');
        });
    });

    describe('Hover', () => {
        it.each([
            ['primary', 'hover:bg-primary-solid-hover'],
            ['danger', 'hover:bg-error-solid-hover'],
            ['warning', 'hover:bg-warning-solid-hover'],
            ['primary-ghost', 'hover:bg-primary-subtle-hover'],
            ['warning-ghost', 'hover:bg-warning-bg-hover'],
            ['danger-ghost', 'hover:bg-error-bg-hover'],
            ['ghost', 'hover:bg-primary-subtle'],
            ['secondary', 'hover:bg-primary-subtle-hover'],
        ] as const)('%s variant uses %s', (variant, hoverClass) => {
            render(<Button variant={variant}>Akce</Button>);
            expect(screen.getByRole('button', {name: 'Akce'})).toHaveClass(hoverClass);
        });
    });

    it('lets a caller replace the background of the primary variant, also under the mouse pointer', () => {
        render(<Button className="bg-red-600 hover:bg-red-700">Vybrat</Button>);
        const classes = screen.getByRole('button', {name: 'Vybrat'}).className;
        expect(classes).not.toMatch(/bg-primary/);
    });

    it('outlines the danger-ghost variant under the mouse pointer', () => {
        render(<Button variant="danger-ghost">Akce</Button>);
        expect(screen.getByRole('button', {name: 'Akce'})).toHaveClass('hover:ring-1', 'hover:ring-error');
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
        it('should apply sm size classes', () => {
            render(<Button size="sm">Small</Button>);
            expect(screen.getByRole('button', {name: 'Small'})).toHaveClass('px-3', 'py-1.5', 'text-sm');
        });

        it('should apply lg size classes', () => {
            render(<Button size="lg">Large</Button>);
            expect(screen.getByRole('button', {name: 'Large'})).toHaveClass('px-6', 'py-3', 'text-lg');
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
