import '@testing-library/jest-dom';
import {act, render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, type NavigateFunction, useLocation, useNavigate} from 'react-router-dom';
import {BottomNavigation} from './BottomNavigation';
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin';
import {useAuth} from '../../contexts/authContext';
import {ThemeProvider} from '../../theme/ThemeContext';
import type {NavigationMenuProps} from './types';
import {vi} from 'vitest';

const logout = vi.fn();

vi.mock('../../contexts/authContext', () => ({useAuth: vi.fn()}));

const item = (rel: string, label: string, section: 'main' | 'admin' | 'personal' = 'main') =>
    ({rel, href: `/${rel}`, label, section});

const ITEMS = [
    item('calendar', 'Kalendář'), item('events', 'Akce'), item('members', 'Členové'), item('groups', 'Skupiny'),
    item('account', 'Finance'), item('settings', 'Nastavení'), item('profile', 'Můj profil', 'personal'),
];

let location: ReturnType<typeof useLocation>;
let navigate: NavigateFunction;

const RouterProbe = () => {
    location = useLocation();
    navigate = useNavigate();
    return null;
};

const renderAt = (path: string, menuItems = ITEMS, state: Partial<NavigationMenuProps> = {}) => render(
    <ThemeProvider>
        <MemoryRouter initialEntries={[path]}>
            <BottomNavigation menuItems={menuItems} isLoading={false} error={null} {...state}/>
            <RouterProbe/>
        </MemoryRouter>
    </ThemeProvider>,
);

beforeEach(() => {
    logout.mockClear();
    vi.mocked(useAuth).mockReturnValue({logout} as unknown as ReturnType<typeof useAuth>);
});

const bar = () => screen.getByRole('navigation', {name: 'Navigace'});
const barItems = () => Array.from(bar().querySelectorAll('a, button')).map(element => element.textContent);
const moreButton = () => within(bar()).getByRole('button', {name: 'Více'});
const panel = () => screen.getByRole('dialog', {name: 'Více'});
const panelLinks = () => within(panel()).getAllByRole('link').map(link => link.textContent);

const openMore = () => userEvent.click(moreButton());

describe('BottomNavigation', () => {
    it('shows the everyday destinations in a fixed order, followed by "Více"', () => {
        renderAt('/events');

        expect(barItems()).toEqual(['Akce', 'Finance', 'Členové', 'Kalendář', 'Více']);
    });

    it('leaves out a destination the user is not authorized for', () => {
        renderAt('/events', [item('events', 'Akce')]);

        expect(barItems()).toEqual(['Akce', 'Více']);
    });

    it('changes the colour of an inactive link under the mouse pointer', () => {
        renderAt('/notifications', [item('events', 'Akce')]);

        expect(screen.getByRole('link', {name: 'Akce'}))
            .toHaveClass('hover:text-text');
    });
});

describe('BottomNavigation "Více"', () => {
    it('is a button that opens a panel', async () => {
        renderAt('/events');
        expect(moreButton()).toHaveAttribute('aria-haspopup', 'dialog');
        expect(moreButton()).toHaveAttribute('aria-expanded', 'false');

        await openMore();

        expect(panel()).toBeInTheDocument();
        expect(moreButton()).toHaveAttribute('aria-expanded', 'true');
        expect(moreButton()).not.toHaveAttribute('aria-current');
    });

    it('offers the home page and the destinations that are not in the bar', async () => {
        renderAt('/events');

        await openMore();

        expect(panelLinks()).toEqual(['Domů', 'Skupiny', 'Nastavení']);
    });

    it.each([
        ['Domů', '/'],
        ['Skupiny', '/groups'],
    ])('opens "%s" as from the main menu and closes', async (label, path) => {
        renderAt('/events');
        await openMore();

        await userEvent.click(within(panel()).getByRole('link', {name: label}));

        expect(location.pathname).toBe(path);
        expect(location.state).toEqual(MENU_NAVIGATION_STATE);
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it.each([
        ['its close button', () => userEvent.click(screen.getByRole('button', {name: 'Zavřít dialog'}))],
        ['Escape', () => userEvent.keyboard('{Escape}')],
        ['a tap outside', () => userEvent.click(panel())],
    ])('closes by %s and stays on the page', async (_means, close) => {
        renderAt('/events');
        await openMore();

        await close();

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        expect(location.pathname).toBe('/events');
    });

    it('closes when the page is left by the history of the browser', async () => {
        renderAt('/groups');
        act(() => {
            void navigate('/events');
        });
        await openMore();

        act(() => {
            void navigate(-1);
        });

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
});

describe('BottomNavigation on the current page', () => {
    const activeItems = () => Array.from(bar().querySelectorAll('[aria-current="page"]'))
        .map(element => element.textContent);

    it.each([
        ['the event list', '/events', ['Akce', 'Finance', 'Členové', 'Kalendář'], 'Akce',
            ['Domů', 'Skupiny', 'Nastavení']],
        ['the home page', '/', ['Akce', 'Finance', 'Členové', 'Domů'], 'Domů',
            ['Kalendář', 'Skupiny', 'Nastavení']],
        ['the home page under its file name', '/index.html', ['Akce', 'Finance', 'Členové', 'Domů'], 'Domů',
            ['Kalendář', 'Skupiny', 'Nastavení']],
        ['a group detail', '/groups/1', ['Akce', 'Finance', 'Členové', 'Skupiny'], 'Skupiny',
            ['Domů', 'Kalendář', 'Nastavení']],
        ['the settings', '/settings/notifications', ['Akce', 'Finance', 'Členové', 'Nastavení'], 'Nastavení',
            ['Domů', 'Kalendář', 'Skupiny']],
        ['the notifications', '/notifications', ['Akce', 'Finance', 'Členové', 'Kalendář'], undefined,
            ['Domů', 'Skupiny', 'Nastavení']],
    ])('keeps it in the bar on %s', async (_page, path, items, active, more) => {
        renderAt(path);

        expect(barItems()).toEqual([...items, 'Více']);
        expect(activeItems()).toEqual(active ? [active] : []);
        await openMore();
        expect(panelLinks()).toEqual(more);
    });

    it('returns to the default bar after the page is left', async () => {
        renderAt('/groups');

        await userEvent.click(within(bar()).getByRole('link', {name: 'Akce'}));

        expect(barItems()).toEqual(['Akce', 'Finance', 'Členové', 'Kalendář', 'Více']);
        expect(activeItems()).toEqual(['Akce']);
    });

    it('replaces the last default destination the user has', async () => {
        renderAt('/groups', [item('events', 'Akce'), item('account', 'Finance'), item('groups', 'Skupiny')]);

        expect(barItems()).toEqual(['Akce', 'Skupiny', 'Více']);
        await openMore();
        expect(panelLinks()).toEqual(['Domů', 'Finance']);
    });

    const everyDestination = [
        ...ITEMS,
        item('training-groups', 'Tréninkové skupiny', 'admin'),
    ];

    it.each([
        ['/', 'Domů'],
        ['/calendar', 'Kalendář'],
        ['/events/1', 'Akce'],
        ['/members/me', 'Členové'],
        ['/account', 'Finance'],
        ['/groups', 'Skupiny'],
        ['/settings', 'Nastavení'],
        ['/training-groups/1', 'Tréninkové skupiny'],
    ])('marks exactly one item on %s', (path, label) => {
        renderAt(path, everyDestination);

        expect(activeItems()).toEqual([label]);
        expect(within(bar()).getByRole('link', {name: label})).toHaveAttribute('aria-current', 'page');
    });
});

describe('BottomNavigation "Více" administration', () => {
    const WITH_ADMIN = [
        ...ITEMS,
        item('training-groups', 'Tréninkové skupiny', 'admin'),
        item('legalGuardianGroups', 'Zákonní zástupci', 'admin'),
        item('tags', 'Štítky', 'admin'),
    ];

    const listed = (list: HTMLElement) => within(list).getAllByRole('link').map(link => link.textContent);
    const adminList = () => within(panel()).getByRole('list', {name: 'Administrace'});

    it('lists the administrative destinations under their heading, below the others', async () => {
        renderAt('/events', WITH_ADMIN);

        await openMore();

        expect(within(panel()).getByRole('heading', {name: 'Administrace'})).toBeInTheDocument();
        expect(listed(adminList())).toEqual(['Tréninkové skupiny', 'Zákonní zástupci', 'Štítky']);
        expect(panelLinks()).toEqual(
            ['Domů', 'Skupiny', 'Nastavení', 'Tréninkové skupiny', 'Zákonní zástupci', 'Štítky']);
    });

    it('shows no heading to a user without administrative destinations', async () => {
        renderAt('/events');

        await openMore();

        expect(within(panel()).queryByText('Administrace')).not.toBeInTheDocument();
    });

    it.each(['main', 'admin'] as const)('offers a destination it does not know (%s)', async section => {
        renderAt('/events', [...ITEMS, item('something-new', 'Novinka', section)]);

        await openMore();

        expect(within(panel()).getByRole('link', {name: 'Novinka'})).toHaveAttribute('href', '/something-new');
    });

    it('leaves the open administrative page to the bar', async () => {
        renderAt('/tags', WITH_ADMIN);

        expect(barItems()).toEqual(['Akce', 'Finance', 'Členové', 'Štítky', 'Více']);
        await openMore();
        expect(listed(adminList())).toEqual(['Tréninkové skupiny', 'Zákonní zástupci']);
    });
});

describe('BottomNavigation "Více" theme and logout', () => {
    afterEach(() => {
        localStorage.clear();
        document.documentElement.classList.remove('dark');
    });

    const dark = () => within(panel()).getByRole('button', {name: 'Tmavý'});
    const logoutButton = () => within(panel()).getByRole('button', {name: 'Odhlásit'});

    it('changes the theme and stays open', async () => {
        renderAt('/events');
        await openMore();

        await userEvent.click(dark());

        expect(document.documentElement).toHaveClass('dark');
        expect(dark()).toHaveAttribute('aria-pressed', 'true');
        expect(panel()).toBeInTheDocument();
    });

    it('logs the user out', async () => {
        renderAt('/events');
        await openMore();

        await userEvent.click(logoutButton());

        expect(logout).toHaveBeenCalledTimes(1);
    });

    it.each<[string, typeof ITEMS, Partial<NavigationMenuProps>, string]>([
        ['is loading', [], {isLoading: true}, 'Načítání'],
        ['failed to load', [], {error: new Error('failed')}, 'Chyba při načítání menu'],
        ['failed to reload', ITEMS, {error: new Error('failed')}, 'Chyba při načítání menu'],
        ['is empty', [], {}, 'Žádné položky menu nejsou dostupné'],
    ])('is in the bar while the menu %s', async (_state, menuItems, state, message) => {
        renderAt('/', menuItems, state);

        expect(barItems()).toEqual(['Více']);
        expect(bar()).toHaveTextContent(message);
        await openMore();
        expect(panelLinks()).toEqual(['Domů']);
        expect(dark()).toBeInTheDocument();
        expect(logoutButton()).toBeInTheDocument();
    });
});
