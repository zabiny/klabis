import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {describe, expect, it} from 'vitest';
import type {NavigationItem} from '../../hooks/useRootNavigation';
import {BottomNavigation} from './BottomNavigation';
import {Sidebar} from './Sidebar';

const item = (rel: string, href: string, label: string, section: NavigationItem['section'] = 'main'): NavigationItem =>
    ({rel, href, label, section});

const ITEMS = [
    item('members', '/members', 'Členové'),
    item('account', '/members/me/account', 'Finance'),
    item('profile', '/members/me', 'Můj profil', 'personal'),
];

describe.each([
    ['Sidebar', Sidebar],
    ['BottomNavigation', BottomNavigation],
])('%s active item', (_name, Menu) => {
    const currentAt = (path: string) => {
        render(
            <MemoryRouter initialEntries={[path]}>
                <Menu menuItems={ITEMS} isLoading={false} error={null}/>
            </MemoryRouter>,
        );
        return screen.getAllByRole('link')
            .filter(link => link.getAttribute('aria-current') === 'page')
            .map(link => link.textContent);
    };

    it('marks only the most specific item matching the address', () => {
        expect(currentAt('/members/me/account')).toEqual(['Finance']);
    });

    it('keeps the list item active on another member\'s account', () => {
        expect(currentAt('/members/other/account')).toEqual(['Členové']);
    });

    it('keeps the list item active on the own profile, which is no menu item', () => {
        expect(currentAt('/members/me')).toEqual(['Členové']);
    });
});
