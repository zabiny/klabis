import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {Sidebar} from './Sidebar';
import type {NavigationMenuProps} from './types';

const item = (rel: string, href: string, label: string, section: 'main' | 'admin') => ({rel, href, label, section});

const renderSidebar = (props: Partial<NavigationMenuProps>) => render(
    <MemoryRouter>
        <Sidebar menuItems={[]} isLoading={false} error={null} {...props}/>
    </MemoryRouter>,
);

describe('Sidebar menu states', () => {
    it('should display loading state when menu is loading', () => {
        renderSidebar({isLoading: true});

        expect(screen.getByText('Načítání menu...')).toBeInTheDocument();
    });

    it('should display error state when menu fails to load', () => {
        renderSidebar({error: new Error('Failed to load menu')});

        expect(screen.getByText('Chyba při načítání menu: Došlo k neočekávané chybě. Zkuste to prosím znovu.'))
            .toBeInTheDocument();
    });

    it('should display no menu items message when list is empty', () => {
        renderSidebar({});

        expect(screen.getByText('Žádné položky menu nejsou dostupné')).toBeInTheDocument();
    });
});

describe('Sidebar sections', () => {
    it('renders both main heading and Administrace heading when both sections are present, and groups items correctly', () => {
        renderSidebar({
            menuItems: [
                item('events', '/events', 'Akce', 'main'),
                item('training-groups', '/training-groups', 'Tréninkové skupiny', 'admin'),
                item('category-presets', '/category-presets', 'Šablony', 'admin'),
                item('legalGuardianGroups', '/legal-guardian-groups', 'Zákonní zástupci', 'admin'),
            ],
        });

        expect(screen.getByText('Administrace')).toBeInTheDocument();
        expect(screen.getByText('Akce')).toBeInTheDocument();
        expect(screen.getByText('Tréninkové skupiny')).toBeInTheDocument();
        expect(screen.getByText('Šablony')).toBeInTheDocument();
        expect(screen.getByText('Zákonní zástupci')).toBeInTheDocument();
    });

    it('renders only the main heading and no Administrace heading when there are no admin items', () => {
        renderSidebar({
            menuItems: [
                item('events', '/events', 'Akce', 'main'),
                item('members', '/members', 'Členové', 'main'),
            ],
        });

        expect(screen.getByText('Akce')).toBeInTheDocument();
        expect(screen.queryByText('Administrace')).not.toBeInTheDocument();
    });

    it('renders both main heading (empty) and Administrace heading when only admin items are present', () => {
        renderSidebar({menuItems: [item('training-groups', '/training-groups', 'Tréninkové skupiny', 'admin')]});

        expect(screen.getByText('Tréninkové skupiny')).toBeInTheDocument();
        expect(screen.getByText('Administrace')).toBeInTheDocument();
    });

    it('renders items within each section in the order they came from the hook', () => {
        renderSidebar({
            menuItems: [
                item('members', '/members', 'Členové', 'main'),
                item('events', '/events', 'Akce', 'main'),
                item('legalGuardianGroups', '/legal-guardian-groups', 'Zákonní zástupci', 'admin'),
                item('training-groups', '/training-groups', 'Tréninkové skupiny', 'admin'),
            ],
        });

        expect(screen.getAllByRole('link').map(link => link.textContent?.trim()))
            .toEqual(['Klabis', 'Členové', 'Akce', 'Zákonní zástupci', 'Tréninkové skupiny']);
    });
});
