import '@testing-library/jest-dom';
import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter, Route, Routes, useLocation} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {EventSettingsPage} from './EventSettingsPage';
import {useEventSettingsTabs, type NavigationItem} from '../../hooks/useRootNavigation';

vi.mock('../../hooks/useRootNavigation', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../hooks/useRootNavigation')>()),
    useEventSettingsTabs: vi.fn(),
}));

const tab = (rel: string, href: string): NavigationItem => ({
    rel, href, label: rel, section: 'admin',
});

const ALL_TABS = [
    tab('disciplines', '/disciplines'),
    tab('event-types', '/event-types'),
    tab('category-presets', '/category-presets'),
];

const mockNavigation = (items: NavigationItem[] | undefined, isLoading = false) => {
    vi.mocked(useEventSettingsTabs).mockReturnValue({data: items, isLoading} as never);
};

const Location = () => <div data-testid="location">{useLocation().pathname}</div>;

const renderAt = (path: string) =>
    render(
        <MemoryRouter initialEntries={[path]}>
            <Location/>
            <Routes>
                <Route path="/event-settings" element={<EventSettingsPage/>}>
                    <Route path="disciplines" element={<div>disciplines-content</div>}/>
                    <Route path="event-types" element={<div>event-types-content</div>}/>
                    <Route path="category-presets" element={<div>category-presets-content</div>}/>
                </Route>
            </Routes>
        </MemoryRouter>
    );

describe('EventSettingsPage', () => {
    beforeEach(() => {
        mockNavigation(ALL_TABS);
    });

    it('shows a tab for each available link', () => {
        renderAt('/event-settings/event-types');

        expect(screen.getByRole('link', {name: 'Disciplíny'})).toBeInTheDocument();
        expect(screen.getByRole('link', {name: 'Typy akcí'})).toBeInTheDocument();
        expect(screen.getByRole('link', {name: 'Šablony kategorií'})).toBeInTheDocument();
    });

    it('marks the tab from the URL as selected and renders its content', () => {
        renderAt('/event-settings/category-presets');

        expect(screen.getByRole('link', {name: 'Šablony kategorií'})).toHaveAttribute('aria-current', 'page');
        expect(screen.getByRole('link', {name: 'Disciplíny'})).not.toHaveAttribute('aria-current');
        expect(screen.getByText('category-presets-content')).toBeInTheDocument();
    });

    it('hides tabs without a root link', () => {
        mockNavigation([tab('event-types', '/event-types'), tab('category-presets', '/category-presets')]);

        renderAt('/event-settings/event-types');

        expect(screen.queryByRole('link', {name: 'Disciplíny'})).not.toBeInTheDocument();
        expect(screen.getAllByRole('link')).toHaveLength(2);
    });

    it('redirects from an unavailable tab to the first available one', () => {
        mockNavigation([tab('event-types', '/event-types'), tab('category-presets', '/category-presets')]);

        renderAt('/event-settings/disciplines');

        expect(screen.getByTestId('location')).toHaveTextContent('/event-settings/event-types');
        expect(screen.getByText('event-types-content')).toBeInTheDocument();
    });

    it('redirects the bare address to the first available tab', () => {
        renderAt('/event-settings');

        expect(screen.getByTestId('location')).toHaveTextContent('/event-settings/disciplines');
    });

    it('navigates to another tab address on click', async () => {
        renderAt('/event-settings/disciplines');

        await userEvent.click(screen.getByRole('link', {name: 'Typy akcí'}));

        expect(await screen.findByText('event-types-content')).toBeInTheDocument();
    });

    it('offers one focusable element per tab, operable by keyboard', async () => {
        renderAt('/event-settings/disciplines');

        const navigation = screen.getByRole('navigation', {name: 'Nastavení akcí'});
        expect(within(navigation).getAllByRole('link')).toHaveLength(3);
        expect(within(navigation).queryByRole('button')).not.toBeInTheDocument();

        await userEvent.tab();
        await userEvent.tab();
        expect(screen.getByRole('link', {name: 'Typy akcí'})).toHaveFocus();
        await userEvent.keyboard('{Enter}');

        expect(await screen.findByText('event-types-content')).toBeInTheDocument();
    });

    it('shows ForbiddenPage and no tabs when no tab is available', () => {
        mockNavigation([]);

        renderAt('/event-settings/disciplines');

        expect(screen.getByText('Přístup odepřen')).toBeInTheDocument();
        expect(screen.queryByRole('navigation')).not.toBeInTheDocument();
    });

    it('renders nothing definitive while navigation is loading', () => {
        mockNavigation(undefined, true);

        renderAt('/event-settings/disciplines');

        expect(screen.queryByText('Přístup odepřen')).not.toBeInTheDocument();
        expect(screen.queryByRole('navigation')).not.toBeInTheDocument();
    });
});
