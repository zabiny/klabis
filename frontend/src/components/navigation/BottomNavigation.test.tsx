import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {BottomNavigation} from './BottomNavigation';

describe('BottomNavigation', () => {
    it('changes the colour of an inactive link under the mouse pointer in both modes', () => {
        render(
            <MemoryRouter initialEntries={['/']}>
                <BottomNavigation menuItems={[{rel: 'events', href: '/events', label: 'Akce', section: 'main'}]}
                                  isLoading={false} error={null}/>
            </MemoryRouter>,
        );

        expect(screen.getByRole('link', {name: 'Akce'}))
            .toHaveClass('hover:text-zinc-600', 'dark:hover:text-zinc-300');
    });
});
