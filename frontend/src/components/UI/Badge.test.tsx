import {render, screen} from '@testing-library/react';
import {Badge} from './Badge';

describe('Badge Component', () => {
    describe('Rendering', () => {
        it('should render children', () => {
            render(<Badge>Active</Badge>);
            expect(screen.getByText('Active')).toBeInTheDocument();
        });

        it('should render as inline span element', () => {
            render(<Badge>Label</Badge>);
            expect(screen.getByText('Label').tagName).toBe('SPAN');
        });
    });

    describe('Variants and sizes', () => {
        it.each([
            ['default', 'bg-surface-sunken', 'text-text-muted'],
            ['primary', 'bg-primary-subtle', 'text-primary-subtle-text'],
            ['success', 'bg-success-subtle', 'text-success'],
            ['warning', 'bg-warning-subtle', 'text-warning'],
            ['error', 'bg-danger-subtle', 'text-danger'],
            ['info', 'bg-info-subtle', 'text-info'],
        ] as const)('colours the %s variant with %s and %s', (variant, background, text) => {
            render(<Badge variant={variant}>Štítek</Badge>);
            expect(screen.getByText('Štítek')).toHaveClass(background, text);
        });

        it.each([
            ['sm', 'h-[22px]', 'text-xs'],
            ['md', 'h-[22px]', 'text-xs'],
            ['lg', 'h-7', 'text-sm'],
        ] as const)('sizes the %s badge', (size, height, fontSize) => {
            render(<Badge size={size}>Štítek</Badge>);
            expect(screen.getByText('Štítek')).toHaveClass(height, fontSize);
        });
    });

    describe('Custom className', () => {
        it('should apply custom className', () => {
            render(<Badge className="my-custom-class">Label</Badge>);
            expect(screen.getByText('Label')).toHaveClass('my-custom-class');
        });
    });
});
