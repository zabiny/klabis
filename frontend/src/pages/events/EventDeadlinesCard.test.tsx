import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {vi} from 'vitest';
import {EventDeadlinesCard} from './EventDeadlinesCard';

const renderCard = (deadlines: string[]) => render(<EventDeadlinesCard deadlines={deadlines}/>);

describe('EventDeadlinesCard', () => {
    beforeEach(() => {
        vi.useFakeTimers();
        vi.setSystemTime(new Date('2025-05-09'));
    });

    afterEach(() => {
        vi.useRealTimers();
    });

    it('shows all deadlines formatted', () => {
        renderCard(['2025-03-01', '2025-04-01', '2025-04-10']);

        expect(screen.getByText('1. 3. 2025')).toBeInTheDocument();
        expect(screen.getByText('1. 4. 2025')).toBeInTheDocument();
        expect(screen.getByText('10. 4. 2025')).toBeInTheDocument();
    });

    it.each([
        ['future', '2099-12-31', '31. 12. 2099'],
        ['past', '2025-04-01', '1. 4. 2025'],
        ['long past', '2020-01-01', '1. 1. 2020'],
    ])('marks a %s single deadline as "aktuální"', (_case, deadline, formatted) => {
        renderCard([deadline]);

        expect(screen.getByText(formatted)).toBeInTheDocument();
        expect(screen.getByText('aktuální')).toBeInTheDocument();
    });

    it.each([
        ['first future deadline', ['2025-03-01', '2099-12-31'], '31. 12. 2099'],
        ['last deadline when all have passed', ['2020-01-01', '2021-06-01'], '1. 6. 2021'],
    ])('marks the %s as "aktuální"', (_case, deadlines, formatted) => {
        renderCard(deadlines);

        expect(screen.getByText('aktuální').closest('li')).toHaveTextContent(formatted);
    });

    it('highlights the relevant deadline with bold text', () => {
        renderCard(['2099-12-31']);

        expect(screen.getByText('31. 12. 2099')).toHaveClass('font-bold');
    });

    it('prefixes each deadline with its ordinal position', () => {
        renderCard(['2025-03-01', '2099-12-31']);

        expect(screen.getByText('1. termín:')).toBeInTheDocument();
        expect(screen.getByText('2. termín:')).toBeInTheDocument();
    });
});
