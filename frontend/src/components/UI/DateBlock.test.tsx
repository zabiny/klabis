import '@testing-library/jest-dom';
import {render} from '@testing-library/react';
import {DateBlock} from './DateBlock.tsx';

describe('DateBlock', () => {
    it('shows the day and the short Czech month, hidden from screen readers', () => {
        const {container} = render(<DateBlock date="2027-01-10"/>);

        expect(container.firstElementChild).toHaveAttribute('aria-hidden', 'true');
        expect(container.firstElementChild).toHaveTextContent('led10');
    });
});
