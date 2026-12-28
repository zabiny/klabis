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
        it.each(['default', 'primary', 'success', 'warning', 'error', 'info', 'orange', 'blue'] as const)(
            'renders the %s variant', (variant) => {
                render(<Badge variant={variant}>Štítek</Badge>);
                expect(screen.getByText('Štítek')).toBeInTheDocument();
            });

        it.each(['sm', 'md', 'lg'] as const)('renders the %s size', (size) => {
            render(<Badge size={size}>Štítek</Badge>);
            expect(screen.getByText('Štítek')).toBeInTheDocument();
        });
    });

    describe('Custom className', () => {
        it('should apply custom className', () => {
            render(<Badge className="my-custom-class">Label</Badge>);
            expect(screen.getByText('Label')).toHaveClass('my-custom-class');
        });
    });
});
