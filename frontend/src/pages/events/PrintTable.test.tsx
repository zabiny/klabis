import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {vi} from 'vitest';
import {labels} from '../../localization';
import {PrintTable} from './PrintTable';

describe('PrintTable on a small screen', () => {
    const matchMedia = () => vi.spyOn(window, 'matchMedia').mockImplementation((query) => (
        {matches: query === '(max-width: 639px)', addEventListener: vi.fn(), removeEventListener: vi.fn()} as unknown as MediaQueryList));

    afterEach(() => vi.restoreAllMocks());

    it('says that there is nothing to list, keeping the headers for printing', () => {
        matchMedia();
        render(<PrintTable headers={['Jméno', 'Příjmení']} rows={[]} mobileLines={[]}/>);

        expect(screen.getByText(labels.tables.empty)).toBeInTheDocument();
        expect(screen.queryByRole('list')).not.toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Jméno'})).toBeInTheDocument();
    });
});
