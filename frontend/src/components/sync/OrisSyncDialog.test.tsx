import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {labels} from '../../localization';
import {OrisSyncDialog} from './OrisSyncDialog';

type Sync = Parameters<typeof OrisSyncDialog>[0]['sync'];

const idle = {isPending: false, isSuccess: false, isError: false, data: undefined, error: null} as unknown as Sync;
const pending = {...idle, isPending: true} as Sync;
const succeeded = {...idle, isSuccess: true, data: {data: 'Hotovo'}} as unknown as Sync;

const dialog = (sync: Sync, onClose: () => void) => (
    <OrisSyncDialog title="Synchronizace" sync={sync} onClose={onClose}>
        {(result) => <p>{String(result)}</p>}
    </OrisSyncDialog>
);

describe('OrisSyncDialog', () => {
    it('cannot be closed while the synchronisation runs and shows its result afterwards', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        const {rerender} = render(dialog(pending, onClose));

        await user.keyboard('{Escape}');

        expect(onClose).not.toHaveBeenCalled();
        expect(screen.queryByRole('button', {name: labels.ui.closeDialog})).not.toBeInTheDocument();

        rerender(dialog(succeeded, onClose));
        expect(screen.getByRole('dialog')).toHaveTextContent('Hotovo');
    });

    it('closes by Escape when no synchronisation runs', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        render(dialog(succeeded, onClose));

        await user.keyboard('{Escape}');

        expect(onClose).toHaveBeenCalledTimes(1);
    });
});
