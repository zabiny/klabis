import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {useHalPageData} from '../../hooks/useHalPageData';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {makePageData} from '../../__mocks__/pageData';
import type {EventTypeCatalogItem} from '../../hooks/useEventTypes.ts';
import type {GetEventResource} from '../../api';
import {EventDetailHeader} from './EventDetailHeader';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));

const renderHeader = (overrides: Record<string, unknown> = {}, eventType?: EventTypeCatalogItem) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData());
    return render(
        <QueryClientProvider client={new QueryClient()}>
            <ToastProvider>
                <MemoryRouter>
                    <EventDetailHeader
                        event={{name: 'Jarní závod 2025', status: 'ACTIVE', ...overrides} as unknown as GetEventResource}
                        eventType={eventType}
                        canEdit={false}
                        onEdit={vi.fn()}
                        onRegister={vi.fn()}
                    />
                </MemoryRouter>
            </ToastProvider>
        </QueryClientProvider>,
    );
};

const heading = () => screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'});

const CANCELLATION_REASON = 'Zrušeno kvůli počasí';

describe('EventDetailHeader', () => {
    it('renders the event status badge', () => {
        renderHeader();

        expect(screen.getByText('Aktivní')).toBeInTheDocument();
    });

    it('shows the event type name badge when the event type is given', () => {
        renderHeader({}, {id: 'type-abc', name: 'Pohárový závod', color: '#3366FF', sortOrder: 1});

        expect(screen.getByText('Pohárový závod')).toBeInTheDocument();
    });

    it('shows no event type badge without an event type', () => {
        renderHeader();

        expect(screen.queryByText('Pohárový závod')).not.toBeInTheDocument();
    });

    describe('cancelled event marking (D6)', () => {
        it('leaves a non-cancelled event unmarked', () => {
            renderHeader();

            expect(heading()).not.toHaveClass('line-through');
        });

        it('strikes through the name and keeps the prominent Zrušeno badge', () => {
            renderHeader({status: 'CANCELLED', cancellationReason: CANCELLATION_REASON});

            expect(heading()).toHaveClass('line-through');
            expect(screen.getByText('Zrušeno')).toBeInTheDocument();
        });

        it('renders the cancellation reason under the name, inside the header block', () => {
            renderHeader({status: 'CANCELLED', cancellationReason: CANCELLATION_REASON});

            // The reason must be a sibling of the row carrying the name, which is what
            // "directly under the name" means structurally.
            expect(screen.getByText(CANCELLATION_REASON).previousElementSibling).toContainElement(heading());
        });

        it('shows the struck name and the badge but no reason text when no reason was given', () => {
            renderHeader({status: 'CANCELLED', cancellationReason: undefined});

            expect(heading()).toHaveClass('line-through');
            expect(screen.getByText('Zrušeno')).toBeInTheDocument();
        });
    });
});
