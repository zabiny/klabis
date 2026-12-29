import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {BackLink} from './BackLink';

describe('BackLink', () => {
    it('leads to its parent when the origin is unknown', () => {
        render(<MemoryRouter><BackLink parent={{path: '/events', title: 'Akce'}}/></MemoryRouter>);

        expect(screen.getByRole('link', {name: '← Akce'})).toHaveAttribute('href', '/events');
    });
});
