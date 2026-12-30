import '@testing-library/jest-dom';
import {act, render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, type NavigateFunction, useLocation, useNavigate} from 'react-router-dom';
import {BottomNavigation} from './BottomNavigation';
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin';

const item = (rel: string, label: string, section: 'main' | 'admin' = 'main') =>
    ({rel, href: `/${rel}`, label, section});

const ITEMS = [
    item('calendar', 'Kalendář'), item('events', 'Akce'), item('members', 'Členové'), item('groups', 'Skupiny'),
    item('account', 'Finance'), item('settings', 'Nastavení'),
];

let location: ReturnType<typeof useLocation>;
let navigate: NavigateFunction;

const RouterProbe = () => {
    location = useLocation();
    navigate = useNavigate();
    return null;
};

const renderAt = (path: string, menuItems = ITEMS) => render(
    <MemoryRouter initialEntries={[path]}>
        <BottomNavigation menuItems={menuItems} isLoading={false} error={null}/>
        <RouterProbe/>
    </MemoryRouter>,
);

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
