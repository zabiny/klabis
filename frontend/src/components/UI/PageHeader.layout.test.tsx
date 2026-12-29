import {render, screen} from '@testing-library/react';
import {describe, expect, it} from 'vitest';
import {PageHeader} from './PageHeader';

describe('PageHeader with many actions', () => {
    it('lets the actions wrap below the title instead of squeezing it away', () => {
        render(<PageHeader title="Jana Nováková" actions={<button>Upravit</button>}/>);

        const actions = screen.getByRole('button').parentElement!;
        expect(actions.parentElement).toHaveClass('sm:flex-wrap');
        expect(actions).not.toHaveClass('sm:flex-shrink-0');
    });
});
