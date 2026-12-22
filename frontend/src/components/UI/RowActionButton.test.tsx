import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {Pencil} from 'lucide-react';
import {vi} from 'vitest';
import {RowActionButton} from './RowActionButton';

describe('RowActionButton', () => {
    it('is named and hinted by its label', () => {
        render(<RowActionButton icon={Pencil} label="Upravit" onClick={vi.fn()}/>);

        expect(screen.getByRole('button', {name: 'Upravit'})).toHaveAttribute('title', 'Upravit');
    });

    it('runs its action without passing the click to the row', async () => {
        const onRowClick = vi.fn();
        const onClick = vi.fn();
        render(
            <div onClick={onRowClick}>
                <RowActionButton icon={Pencil} label="Upravit" onClick={onClick}/>
            </div>,
        );

        await userEvent.click(screen.getByRole('button', {name: 'Upravit'}));

        expect(onClick).toHaveBeenCalledOnce();
        expect(onRowClick).not.toHaveBeenCalled();
    });
});
