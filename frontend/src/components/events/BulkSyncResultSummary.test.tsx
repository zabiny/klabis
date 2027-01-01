import {render, screen, within} from '@testing-library/react';
import {BulkSyncResultSummary} from './BulkSyncResultSummary';
import {labels} from '../../localization';

describe('BulkSyncResultSummary', () => {
    it('says the result is not available when the response had no body', () => {
        render(<BulkSyncResultSummary result={null}/>);

        expect(screen.getByText(labels.bulkSync.noResult)).toBeInTheDocument();
    });
});

const emptyResult = {
    totalProcessed: 0, successCount: 0, failureCount: 0, awaitingDecisionCount: 0, stoppedByFailureCount: 0,
    results: [], awaitingDecision: [], stoppedByFailure: [],
};

describe('BulkSyncResultSummary — counts and lists', () => {
    it('shows both counts even without any failure', () => {
        render(<BulkSyncResultSummary result={{...emptyResult, totalProcessed: 5, successCount: 5}}/>);

        expect(screen.getByText('5 úspěšně synchronizováno, 0 chyb')).toBeInTheDocument();
    });

    it.each([
        [2, '0 úspěšně synchronizováno, 2 chyby'],
        [4, '0 úspěšně synchronizováno, 4 chyby'],
        [5, '0 úspěšně synchronizováno, 5 chyb'],
    ])('declines the failure count %i', (failureCount, summary) => {
        render(<BulkSyncResultSummary result={{...emptyResult, totalProcessed: failureCount, failureCount}}/>);

        expect(screen.getByText(summary)).toBeInTheDocument();
    });

    it('lists the name and reason of a failed event', () => {
        render(<BulkSyncResultSummary result={{
            ...emptyResult,
            totalProcessed: 5,
            successCount: 4,
            failureCount: 1,
            results: [
                {eventId: '1', name: 'Jarní závod', status: 'SUCCESS'},
                {eventId: '2', name: 'Letní pohár', status: 'FAILED', error: 'ORIS returned 404'},
            ],
        }}/>);

        expect(screen.getByText('4 úspěšně synchronizováno, 1 chyba')).toBeInTheDocument();
        expect(screen.getByText('Letní pohár')).toBeInTheDocument();
        expect(screen.getByText('ORIS returned 404')).toBeInTheDocument();
        expect(screen.queryByText('Jarní závod')).not.toBeInTheDocument();
    });

    it('lists events waiting for a decision and stopped by failures separately', () => {
        render(<BulkSyncResultSummary result={{
            ...emptyResult,
            totalProcessed: 2,
            awaitingDecisionCount: 1,
            stoppedByFailureCount: 1,
            awaitingDecision: [{eventId: '3', name: 'Podzimní tour'}],
            stoppedByFailure: [{eventId: '4', name: 'Zimní liga'}],
        }}/>);

        const waiting = screen.getByRole('list', {name: labels.bulkSync.awaitingDecisionHeading});
        const stopped = screen.getByRole('list', {name: labels.bulkSync.stoppedByFailureHeading});
        expect(within(waiting).getByText('Podzimní tour')).toBeInTheDocument();
        expect(within(waiting).queryByText('Zimní liga')).not.toBeInTheDocument();
        expect(within(stopped).getByText('Zimní liga')).toBeInTheDocument();
        expect(screen.queryByRole('list', {name: labels.bulkSync.failuresHeading})).not.toBeInTheDocument();
    });
});
