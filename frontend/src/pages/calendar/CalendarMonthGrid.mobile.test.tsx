import '@testing-library/jest-dom';
import {fireEvent, render, screen, within} from '@testing-library/react';
import {vi} from 'vitest';
import {CalendarMonthGrid} from './CalendarMonthGrid.tsx';

vi.mock('../../hooks/useMediaQuery', () => ({useMediaQuery: () => true}));

describe('CalendarMonthGrid on a small screen', () => {
    const item = {
        id: '1', name: 'Jarní závod', description: null, startDate: '2027-01-22', endDate: '2027-01-23',
        eventId: null, _links: {self: {href: '/api/calendar-items/1'}},
    };

    it('lists every day of the month with its items', () => {
        const onItemClick = vi.fn();
        render(<CalendarMonthGrid year={2027} month={0} todayDay={null} items={[item]} onItemClick={onItemClick}/>);

        const days = screen.getAllByRole('listitem');
        expect(days).toHaveLength(31);
        expect(within(days[21]).getByText('pá 22.')).toBeInTheDocument();
        expect(within(days[22]).getByText('Jarní závod')).toBeInTheDocument();
        fireEvent.click(within(days[21]).getByRole('button', {name: /Jarní závod/}));
        expect(onItemClick).toHaveBeenCalledWith(item);
    });
});
