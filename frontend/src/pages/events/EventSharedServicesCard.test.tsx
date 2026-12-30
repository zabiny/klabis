import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import type {GetEventResource} from '../../api';
import {EventSharedServicesCard} from './EventSharedServicesCard';

const renderSummary = (summary: Record<string, unknown>) =>
    render(<EventSharedServicesCard
        summary={summary as NonNullable<GetEventResource['sharedServicesSummary']>}/>);

describe('EventSharedServicesCard', () => {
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
});
