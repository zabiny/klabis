import {render, screen} from '@testing-library/react';
import {BulkSyncResultSummary} from './BulkSyncResultSummary';
import {labels} from '../../localization';

describe('BulkSyncResultSummary', () => {
    it('says the result is not available when the response had no body', () => {
        render(<BulkSyncResultSummary result={null}/>);

        expect(screen.getByText(labels.bulkSync.noResult)).toBeInTheDocument();
    });
});
