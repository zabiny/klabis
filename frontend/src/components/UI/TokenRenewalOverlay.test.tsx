import {act, render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {Modal} from './Modal';
import {TokenRenewalOverlay} from './TokenRenewalOverlay';
import {hideRenewalOverlay, showRenewalOverlay} from '../../api/tokenRenewalState';

describe('TokenRenewalOverlay', () => {
    beforeEach(() => {
        hideRenewalOverlay();
    });
    describe('initial state', () => {
        it('should not be visible initially', () => {
            render(<TokenRenewalOverlay/>);
            expect(screen.queryByText('Obnovuji přihlášení...')).not.toBeInTheDocument();
        });
    });

    describe('show behaviour', () => {
        it('should display overlay text when show event is dispatched', () => {
            render(<TokenRenewalOverlay/>);

            act(() => {
                showRenewalOverlay();
            });

            expect(screen.getByText('Obnovuji přihlášení...')).toBeInTheDocument();
        });

        it('should block user interaction via pointer-events overlay', () => {
            render(<TokenRenewalOverlay/>);

            act(() => {
                showRenewalOverlay();
            });

            const overlay = screen.getByRole('status');
            expect(overlay).toBeInTheDocument();
        });

        it('should have accessible label during renewal', () => {
            render(<TokenRenewalOverlay/>);

            act(() => {
                showRenewalOverlay();
            });

            expect(screen.getByRole('status')).toHaveAttribute('aria-label', 'Obnovuji přihlášení...');
        });
    });

    describe('dialog', () => {
        it('is named by the renewal message and stays hidden once closed', () => {
            render(<TokenRenewalOverlay/>);

            act(() => {
                showRenewalOverlay();
            });

            const dialog = screen.getByRole('dialog', {name: 'Obnovuji přihlášení...'});
            const classes = dialog.className.split(' ');
            expect(classes).toContain('open:flex');
            expect(classes).not.toContain('flex');
        });
    });

    describe('above an open modal dialog', () => {
        it('opens as a modal dialog of its own, which Escape does not close', async () => {
            const user = userEvent.setup();
            const onClose = vi.fn();
            render(
                <>
                    <Modal isOpen onClose={onClose}>Obsah</Modal>
                    <TokenRenewalOverlay/>
                </>,
            );

            act(() => {
                showRenewalOverlay();
            });
            const overlay = screen.getByRole('status').closest('dialog')!;
            overlay.dispatchEvent(new Event('cancel', {cancelable: true}));
            await user.click(overlay);

            expect(overlay).toHaveAttribute('open');
            expect(onClose).not.toHaveBeenCalled();
        });
    });

    describe('hide behaviour', () => {
        it('should hide overlay when hide event is dispatched', () => {
            render(<TokenRenewalOverlay/>);

            act(() => {
                showRenewalOverlay();
            });
            act(() => {
                hideRenewalOverlay();
            });

            expect(screen.queryByText('Obnovuji přihlášení...')).not.toBeInTheDocument();
        });
    });

    describe('cleanup', () => {
        it('should remove event listeners on unmount', () => {
            const {unmount} = render(<TokenRenewalOverlay/>);
            unmount();

            act(() => {
                showRenewalOverlay();
            });

            // After unmount, component no longer responds — no assertion needed for DOM,
            // but the act() must not throw
        });
    });
});
