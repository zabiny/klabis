import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {Toast} from './Toast';

describe('Toast', () => {
    it('closes through the button named in Czech', async () => {
        const onClose = vi.fn();
        render(<Toast toast={{id: 't1', message: 'Uloženo', type: 'success'}} onClose={onClose}/>);

        await userEvent.click(screen.getByRole('button', {name: 'Zavřít oznámení'}));

        expect(onClose).toHaveBeenCalledWith('t1');
    });
});
