import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {vi} from 'vitest';
import type {GetEventResource} from '../../api';
import {ApiError} from '../../api/apiError';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';
import {EventSharedServicesCard} from './EventSharedServicesCard';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn()}));

const TRANSPORT = '/api/events/1/transport';
const ACCOMMODATION = '/api/events/1/accommodation';

type Overview = Record<string, unknown> | 'loading' | 'failed';

const answer = (overviews: Record<string, Overview>) => {
    vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined) => {
        const overview = url === undefined ? undefined : overviews[url];
        return {
            data: typeof overview === 'object' ? {totals: overview} : undefined,
            isLoading: overview === 'loading',
            error: overview === 'failed' ? new ApiError(500, {}) : null,
        };
    }) as unknown as typeof useAuthorizedQuery);
};

const event = (links: string[], status = 'ACTIVE') => ({
    status,
    _links: Object.fromEntries([
        ['transport', {href: TRANSPORT}],
        ['accommodation', {href: ACCOMMODATION}],
        ['registeredList', {href: '/api/events/1/registered-list'}],
    ].filter(([rel]) => links.includes(rel as string))),
}) as unknown as GetEventResource;

const allLinks = ['transport', 'accommodation', 'registeredList'];
const totals = {count: 5, interested: 5, missing: 0};

const renderCard = (cardEvent: GetEventResource) => render(<EventSharedServicesCard event={cardEvent}/>);

const renderSummary = ({sharedTransport, sharedAccommodation}: {
    sharedTransport?: Record<string, unknown>;
    sharedAccommodation?: Record<string, unknown>;
}) => {
    answer({
        ...(sharedTransport && {[TRANSPORT]: sharedTransport}),
        ...(sharedAccommodation && {[ACCOMMODATION]: sharedAccommodation}),
    });
    return renderCard(event([
        'registeredList',
        ...(sharedTransport ? ['transport'] : []),
        ...(sharedAccommodation ? ['accommodation'] : []),
    ]));
};

const heading = () => screen.queryByText(labels.sections.sharedServices);
const requestedUrls = () => vi.mocked(useAuthorizedQuery).mock.calls.map(([url]) => url).filter(Boolean);

describe('EventSharedServicesCard', () => {
    beforeEach(() => vi.clearAllMocks());

    it.each([
        [{count: 2, capacity: 2, free: 0, interested: 3, missing: 1, substitutesWaiting: 1}, '⚠ Doprava: zajištěno 2 z 3 zájemců, chybí 1 místo'],
        [{count: 4, capacity: 4, free: 0, interested: 6, missing: 2, substitutesWaiting: 0}, '⚠ Doprava: zajištěno 4 z 6 zájemců, chybí 2 místa'],
        [{count: 0, capacity: 0, free: 0, interested: 3, missing: 3, substitutesWaiting: 0}, '⚠ Doprava: zajištěno 0 z 3 zájemců, chybí 3 místa'],
        [{count: 8, capacity: 8, free: 0, interested: 13, missing: 5, substitutesWaiting: 0}, '⚠ Doprava: zajištěno 8 z 13 zájemců, chybí 5 míst'],
        [{count: 0, capacity: 0, free: 0, interested: 1, missing: 1, substitutesWaiting: 0}, '⚠ Doprava: zajištěno 0 z 1 zájemce, chybí 1 místo'],
    ])('tells missing places %#', (sharedTransport, expected) => {
        renderSummary({sharedTransport});

        expect(screen.getByText(expected)).toBeInTheDocument();
    });

    it('tells members not yet seated while places are free', () => {
        renderSummary({sharedTransport: {count: 4, capacity: 5, free: 1, interested: 5, missing: 0, substitutesWaiting: 0}});

        expect(screen.getByText('ℹ Doprava: zajištěno 4 z 5 zájemců, zatím neusazeno 1 (volných míst 1)')).toBeInTheDocument();
    });

    it.each([
        [{count: 12, capacity: 15, free: 3, interested: 12, missing: 0, substitutesWaiting: 0}, '✔ Doprava: zajištěni všichni (12 z 12 zájemců, volných míst 3)'],
        [{count: 0, capacity: 5, free: 5, interested: 0, missing: 0, substitutesWaiting: 0}, '✔ Doprava: zatím nikdo nemá zájem'],
    ])('tells everybody is placed %#', (sharedTransport, expected) => {
        renderSummary({sharedTransport});

        expect(screen.getByText(expected)).toBeInTheDocument();
    });

    it.each([
        [{count: 8, interested: 8, missing: 0, substitutesWaiting: 0}, '✔ Doprava: zajištěno všech 8 zájemců (bez omezení)'],
        [{count: 0, interested: 0, missing: 0, substitutesWaiting: 0}, '✔ Doprava: zatím nikdo nemá zájem'],
    ])('tells unlimited offer %#', (sharedTransport, expected) => {
        renderSummary({sharedTransport});

        expect(screen.getByText(expected)).toBeInTheDocument();
    });

    it('renders accommodation sentences', () => {
        renderSummary({
            sharedAccommodation: {count: 4, capacity: 4, free: 0, interested: 5, missing: 1, substitutesWaiting: 1},
        });

        expect(screen.getByText('⚠ Ubytování: zajištěno 4 z 5 zájemců, chybí 1 místo')).toBeInTheDocument();
        expect(screen.queryByText(/Doprava:/)).not.toBeInTheDocument();
    });

    it('renders accommodation without a limit', () => {
        renderSummary({sharedAccommodation: {count: 5, interested: 5, missing: 0, substitutesWaiting: 0}});

        expect(screen.getByText('✔ Ubytování: zajištěno všech 5 zájemců (bez omezení)')).toBeInTheDocument();
    });

    it('shows one sentence per turned-on offer', () => {
        renderSummary({sharedTransport: totals, sharedAccommodation: totals});

        expect(screen.getAllByRole('listitem').map(item => item.textContent)).toEqual([
            '✔ Doprava: zajištěno všech 5 zájemců (bez omezení)',
            '✔ Ubytování: zajištěno všech 5 zájemců (bez omezení)',
        ]);
        expect(heading()).toBeInTheDocument();
    });

    it.each([
        {who: 'a member without the link registeredList', cardEvent: event(['transport', 'accommodation'])},
        {who: 'a DRAFT event', cardEvent: event(allLinks, 'DRAFT')},
        {who: 'a CANCELLED event', cardEvent: event(allLinks, 'CANCELLED')},
        {who: 'a FINISHED event', cardEvent: event(allLinks, 'FINISHED')},
        {who: 'an event without offers', cardEvent: event(['registeredList'])},
    ])('shows nothing and loads no overview for $who', ({cardEvent}) => {
        answer({[TRANSPORT]: totals, [ACCOMMODATION]: totals});

        const {container} = renderCard(cardEvent);

        expect(container).toBeEmptyDOMElement();
        expect(requestedUrls()).toEqual([]);
    });

    it.each(['loading', 'failed'] as const)('leaves out only the sentence of a %s overview', (state) => {
        answer({[TRANSPORT]: state, [ACCOMMODATION]: totals});

        renderCard(event(allLinks));

        expect(screen.getByText(/Ubytování:/)).toBeInTheDocument();
        expect(screen.queryByText(/Doprava:/)).not.toBeInTheDocument();
    });

    it('shows no block until the first sentence is loaded', () => {
        answer({[TRANSPORT]: 'loading', [ACCOMMODATION]: 'failed'});

        renderCard(event(allLinks));

        expect(heading()).not.toBeInTheDocument();
    });
});
