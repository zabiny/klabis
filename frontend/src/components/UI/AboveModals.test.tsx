import {useEffect, useState} from 'react';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {AboveModals} from './AboveModals';
import {Modal} from './Modal';

describe('AboveModals', () => {
    it('moves its content into the open modal dialog and back, without remounting it', async () => {
        const user = userEvent.setup();
        const mounted = vi.fn();
        const Content = () => {
            useEffect(() => mounted(), []);
            return <p>Oznámení</p>;
        };
        const Harness = () => {
            const [open, setOpen] = useState(false);
            return (
                <>
                    <button type="button" onClick={() => setOpen(true)}>Otevřít</button>
                    <AboveModals><Content/></AboveModals>
                    <Modal isOpen={open} onClose={() => setOpen(false)}>Obsah</Modal>
                </>
            );
        };
        render(<Harness/>);

        await user.click(screen.getByRole('button', {name: 'Otevřít'}));
        expect(screen.getByRole('dialog')).toContainElement(screen.getByText('Oznámení'));

        await user.click(screen.getByRole('button', {name: 'Zavřít dialog'}));
        expect(screen.getByText('Oznámení')).toBeInTheDocument();
        expect(mounted).toHaveBeenCalledTimes(1);
    });
});
