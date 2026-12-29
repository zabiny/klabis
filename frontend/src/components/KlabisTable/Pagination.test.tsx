import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {describe, expect, it, vi} from 'vitest';
import {Pagination} from './Pagination';

describe('Pagination', () => {
    it('names the rows-per-page select even where its visible label is hidden', () => {
        render(<Pagination count={30} page={0} rowsPerPage={10} onPageChange={vi.fn()} onRowsPerPageChange={vi.fn()}/>);

        expect(screen.getByRole('combobox')).toHaveAttribute('aria-label', 'Řádků na stránku:');
    });
});
