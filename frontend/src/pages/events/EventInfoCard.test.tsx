import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';
import type {GetEventResource} from '../../api';
import {EventInfoCard, EventMemberInfoCard} from './EventInfoCard';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn()}));

const renderCard = (overrides: Record<string, unknown> = {}) => render(
    <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
            <EventInfoCard event={{
                name: 'Jarní závod 2025',
                eventDate: '2025-04-15',
                location: 'Brno - Bystrc',
                organizer: 'OB Brno',
                websiteUrl: 'https://obbrno.cz/zavody/jaro2025',
                _links: {self: {href: 'http://localhost:8443/api/events/1'}},
                ...overrides,
            } as unknown as GetEventResource}/>
        </MemoryRouter>
    </QueryClientProvider>,
);

describe('EventInfoCard', () => {
    beforeEach(() => {
        vi.mocked(useAuthorizedQuery).mockReturnValue({
            data: {firstName: 'Jan', lastName: 'Novák', _links: {self: {href: '/api/members/42'}}},
            isLoading: false,
            error: null,
        } as unknown as ReturnType<typeof useAuthorizedQuery>);
    });

    it.each([
        ['date formatted', '15. 4. 2025'],
        ['location', 'Brno - Bystrc'],
        ['organizer', 'OB Brno'],
    ])('renders the event %s', (_field, text) => {
        renderCard();

        expect(screen.getByText(text)).toBeInTheDocument();
    });

    it('renders the website URL as a link when present', () => {
        renderCard();

        expect(screen.getByRole('link', {name: /obbrno\.cz/i}))
            .toHaveAttribute('href', 'https://obbrno.cz/zavody/jaro2025');
    });

    it('does not render a website link when websiteUrl is absent', () => {
        renderCard({websiteUrl: undefined});

        expect(screen.queryByRole('link', {name: /http/i})).not.toBeInTheDocument();
    });

    it('renders the coordinator name as a link to the member detail', () => {
        renderCard({_links: {coordinator: {href: 'http://localhost:8443/api/members/42'}}});

        expect(screen.getByText(labels.fields.coordinators)).toBeInTheDocument();
        expect(screen.getByRole('link', {name: 'Jan Novák'})).toHaveAttribute('href', '/members/42');
    });

    it('does not render the coordinator row when the coordinator link is absent', () => {
        renderCard({coordinators: undefined});

        expect(screen.queryByText(labels.fields.coordinators)).not.toBeInTheDocument();
        expect(screen.queryByRole('link', {name: 'Jan Novák'})).not.toBeInTheDocument();
    });

    it('shows the ranking row with shortName and name when ranking is present', () => {
        renderCard({ranking: {shortName: 'ČŽ', name: 'Český žebříček'}});

        expect(screen.getByText('Žebříček')).toBeInTheDocument();
        expect(screen.getByText('ČŽ')).toBeInTheDocument();
        expect(screen.getByText('Český žebříček')).toBeInTheDocument();
    });

    it.each([null, undefined])('does not show the ranking row when ranking is %s', (ranking) => {
        renderCard({ranking});

        expect(screen.queryByText('Žebříček')).not.toBeInTheDocument();
    });

    it.each([
        ['1650 CZK', '1 650 Kč'],
        ['100 CZK', '100 Kč'],
    ])('shows the entry fee row for %s', (baseEntryFee, formatted) => {
        renderCard({baseEntryFee});

        expect(screen.getByText('Startovné')).toBeInTheDocument();
        expect(screen.getByText(formatted)).toBeInTheDocument();
    });

    it.each([null, undefined])('does not show the entry fee row when baseEntryFee is %s', (baseEntryFee) => {
        renderCard({baseEntryFee});

        expect(screen.queryByText('Startovné')).not.toBeInTheDocument();
    });

    it('shows a badge per category using its name', () => {
        renderCard({categories: [{id: 'cat-1', name: 'H21'}, {id: 'cat-2', name: 'D21'}]});

        expect(screen.getByText('H21')).toBeInTheDocument();
        expect(screen.getByText('D21')).toBeInTheDocument();
    });

    it('does not show the categories row when the event has no categories', () => {
        renderCard({categories: []});

        expect(screen.queryByText('Kategorie')).not.toBeInTheDocument();
    });

    it('displays the category fee next to the category', () => {
        renderCard({categories: [{id: 'cat-1', name: 'H21', fee: '200 CZK'}]});

        expect(screen.getByText('H21')).toBeInTheDocument();
        expect(screen.getByText('200 Kč')).toBeInTheDocument();
    });
});

describe('EventMemberInfoCard', () => {
    it('shows the section with line breaks preserved', () => {
        render(<EventMemberInfoCard memberInfo={'Sraz v 8:00\nKlubové stany'}/>);

        expect(screen.getByText(labels.sections.memberInfo)).toBeInTheDocument();
        const text = screen.getByText(/Sraz v 8:00/);
        expect(text.textContent).toBe('Sraz v 8:00\nKlubové stany');
        expect(text).toHaveClass('whitespace-pre-line');
    });
});
