import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {vi} from 'vitest';
import {CalendarMonthGrid} from './CalendarMonthGrid';
import type {CalendarItem} from './calendarItem';

const item = {name: 'Jarní závod', startDate: '2026-03-10', endDate: '2026-03-10'} as CalendarItem;

describe('CalendarMonthGrid', () => {
    it('changes the background of an entry under the mouse pointer', () => {
        render(<CalendarMonthGrid year={2026} month={2} todayDay={null} items={[item]} onItemClick={vi.fn()}/>);

        expect(screen.getByText('Jarní závod').parentElement).toHaveClass('bg-primary-subtle', 'hover:bg-primary-subtle-hover');
    });
});
