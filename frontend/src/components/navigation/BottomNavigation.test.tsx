import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {BottomNavigation} from './BottomNavigation';

const item = (rel: string, label: string, section: 'main' | 'admin' = 'main') =>
    ({rel, href: `/${rel}`, label, section});

describe('BottomNavigation', () => {
    it('shows exactly the five everyday destinations in a fixed order', () => {
        render(
            <MemoryRouter initialEntries={['/']}>
                <BottomNavigation menuItems={[
                    item('members', 'Členové'), item('groups', 'Skupiny'), item('account', 'Finance'),
                    item('events', 'Akce'), item('calendar', 'Kalendář'), item('settings', 'Nastavení'),
                    item('tags', 'Štítky', 'admin'),
                ]} isLoading={false} error={null}/>
            </MemoryRouter>,
        );

        expect(screen.getAllByRole('link').map(link => link.textContent))
            .toEqual(['Domů', 'Kalendář', 'Akce', 'Finance', 'Členové']);
    });

    it('leaves out a destination the user is not authorized for', () => {
        render(
            <MemoryRouter initialEntries={['/']}>
                <BottomNavigation menuItems={[item('events', 'Akce')]} isLoading={false} error={null}/>
            </MemoryRouter>,
        );

        expect(screen.getAllByRole('link').map(link => link.textContent)).toEqual(['Domů', 'Akce']);
    });

    it('changes the colour of an inactive link under the mouse pointer', () => {
        render(
            <MemoryRouter initialEntries={['/']}>
                <BottomNavigation menuItems={[{rel: 'events', href: '/events', label: 'Akce', section: 'main'}]}
                                  isLoading={false} error={null}/>
            </MemoryRouter>,
        );

        expect(screen.getByRole('link', {name: 'Akce'}))
            .toHaveClass('hover:text-text');
    });
});
