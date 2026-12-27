import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {BackLink} from './BackLink';

describe('BackLink', () => {
    it('changes colour under the mouse pointer', () => {
        render(<MemoryRouter><BackLink parent={{path: '/events', title: 'Akce'}}/></MemoryRouter>);

        expect(screen.getByRole('link', {name: '← Akce'})).toHaveClass('hover:text-primary-hover');
    });
});
