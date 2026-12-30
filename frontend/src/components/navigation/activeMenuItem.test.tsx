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

describe('Sidebar active item on pages outside the address of their entry', () => {
    const ENTRIES = [
        item('event-settings', '/event-settings/disciplines', 'Nastavení akcí', 'admin'),
        item('membership-fees', '/membership-fee-types', 'Členské příspěvky', 'admin'),
        item('legalGuardianGroups', '/legal-guardian-groups', 'Zákonní zástupci', 'admin'),
        item('settings', '/settings/notifications', 'Nastavení'),
    ];

    const currentAt = (path: string, menuItems: NavigationItem[] = ENTRIES) => {
        render(
            <MemoryRouter initialEntries={[path]}>
                <Sidebar menuItems={menuItems} isLoading={false} error={null}/>
            </MemoryRouter>,
        );
        return screen.queryAllByRole('link')
            .filter(link => link.getAttribute('aria-current') === 'page')
            .map(link => link.textContent);
    };

    it.each([
        ['/event-settings/disciplines', 'Nastavení akcí'],
        ['/event-settings/event-types', 'Nastavení akcí'],
        ['/event-settings/category-presets', 'Nastavení akcí'],
        ['/fee-selection-campaigns/1', 'Členské příspěvky'],
        ['/membership-fee-groups/1', 'Členské příspěvky'],
        ['/legal-guardians/1', 'Zákonní zástupci'],
    ])('marks the entry of %s', (path, label) => {
        expect(currentAt(path)).toEqual([label]);
    });

    it.each([
        '/event-settings/event-types',
        '/fee-selection-campaigns/1',
        '/membership-fee-groups/1',
        '/legal-guardians/1',
    ])('marks nothing on %s for a user without the entry', path => {
        expect(currentAt(path, [item('members', '/members', 'Členové')])).toEqual([]);
    });

    it('marks nothing on a page without a menu destination', () => {
        expect(currentAt('/notifications')).toEqual([]);
    });
});
