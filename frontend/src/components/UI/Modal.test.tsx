import {useState} from 'react';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {Modal} from './Modal';
import {vi} from 'vitest';

describe('Modal Component', () => {
    describe('Visibility', () => {
        it('should not render when isOpen is false', () => {
            const {container} = render(
                <Modal isOpen={false} onClose={() => {
                }}>
                    Modal content
                </Modal>,
            );
            expect(container.firstChild).toBeNull();
        });

        it('should render when isOpen is true', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Modal content
                </Modal>,
            );
            expect(screen.getByText('Modal content')).toBeInTheDocument();
        });

        it('should render dialog role when open', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            const dialog = container.querySelector('dialog');
            expect(dialog).toBeInTheDocument();
        });
    });

    describe('Click outside', () => {
        const renderOpen = (closeOnOutsideClick?: boolean) => {
            const onClose = vi.fn();
            render(
                <Modal isOpen={true} onClose={onClose} title="Title" closeOnOutsideClick={closeOnOutsideClick}>
                    Content
                </Modal>,
            );
            return onClose;
        };

        it('keeps the dialog open by default', async () => {
            const onClose = renderOpen();

            await userEvent.click(screen.getByRole('dialog'));

            expect(onClose).not.toHaveBeenCalled();
        });

        it('closes the dialog when asked to', async () => {
            const onClose = renderOpen(true);

            await userEvent.click(screen.getByRole('dialog'));

            expect(onClose).toHaveBeenCalledTimes(1);
        });

        it.each([true, false])('never closes by a click inside (closeOnOutsideClick: %s)', async closeOnOutsideClick => {
            const onClose = renderOpen(closeOnOutsideClick);

            await userEvent.click(screen.getByText('Content'));
            await userEvent.click(screen.getByText('Title'));

            expect(onClose).not.toHaveBeenCalled();
        });
    });

    describe('Title', () => {
        it('should render title when provided', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }} title="Test Title">
                    Content
                </Modal>,
            );
            expect(screen.getByText('Test Title')).toBeInTheDocument();
        });

        it('should not render title when not provided', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            const titleElement = screen.queryByRole('heading');
            expect(titleElement).not.toBeInTheDocument();
        });

        it('should render the title element', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }} title="Test">
                    Content
                </Modal>,
            );
            const title = screen.getByTestId('modal-title');
            expect(title).toBeInTheDocument();
            expect(title?.textContent).toBe('Test');
        });
    });

    describe('Close Button', () => {
        it('should render close button by default', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            const closeButton = screen.getByRole('button', {name: 'Zavřít dialog'});
            expect(closeButton).toBeInTheDocument();
        });

        it('should not render close button when closeButton is false', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }} closeButton={false}>
                    Content
                </Modal>,
            );
            const closeButton = screen.queryByRole('button', {name: 'Zavřít dialog'});
            expect(closeButton).not.toBeInTheDocument();
        });

        it('should call onClose when close button is clicked', async () => {
            const user = userEvent.setup();
            const mockOnClose = vi.fn();
            render(
                <Modal isOpen={true} onClose={mockOnClose}>
                    Content
                </Modal>,
            );
            const closeButton = screen.getByRole('button', {name: 'Zavřít dialog'});
            await user.click(closeButton);
            expect(mockOnClose).toHaveBeenCalledTimes(1);
        });
    });

    describe('Inside a clickable row', () => {
        it('does not let a click in the dialog reach the row', async () => {
            const user = userEvent.setup();
            const onRowClick = vi.fn();
            const onButtonClick = vi.fn();
            render(
                <div onClick={onRowClick}>
                    <Modal isOpen onClose={() => {
                    }}>
                        <button type="button" onClick={onButtonClick}>Potvrdit</button>
                    </Modal>
                </div>,
            );

            await user.click(screen.getByRole('button', {name: 'Potvrdit'}));
            await user.click(screen.getByRole('dialog'));

            expect(onButtonClick).toHaveBeenCalledTimes(1);
            expect(onRowClick).not.toHaveBeenCalled();
        });
    });

    describe('Backdrop', () => {
        it('should render backdrop when open', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('dialog')).toHaveClass('bg-overlay');
        });

        it('should not call onClose when the backdrop is clicked', async () => {
            const user = userEvent.setup();
            const mockOnClose = vi.fn();
            render(
                <Modal isOpen={true} onClose={mockOnClose}>
                    Content
                </Modal>,
            );
            await user.click(screen.getByRole('dialog'));
            expect(mockOnClose).not.toHaveBeenCalled();
        });
    });

    describe('Size Variants', () => {
        it('should apply sm size class', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }} size="sm">
                    Content
                </Modal>,
            );
            const modal = container.querySelector('.md\\:max-w-sm');
            expect(modal).toBeInTheDocument();
        });

        it('should apply md size class by default', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            const modal = container.querySelector('.md\\:max-w-md');
            expect(modal).toBeInTheDocument();
        });

        it('should apply lg size class', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }} size="lg">
                    Content
                </Modal>,
            );
            const modal = container.querySelector('.md\\:max-w-lg');
            expect(modal).toBeInTheDocument();
        });

        it('should apply xl size class', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }} size="xl">
                    Content
                </Modal>,
            );
            const modal = container.querySelector('.md\\:max-w-xl');
            expect(modal).toBeInTheDocument();
        });
    });

    describe('Footer', () => {
        it('should not render footer when not provided', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            const footerBorders = container.querySelectorAll('.border-t');
            expect(footerBorders.length).toBe(0); // No footer border when footer not provided
        });

        it('should render footer when provided', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }} footer={<button>OK</button>}>
                    Content
                </Modal>,
            );
            const footerButton = screen.getByText('OK');
            expect(footerButton).toBeInTheDocument();
        });

        it('should render footer content correctly', () => {
            render(
                <Modal
                    isOpen={true}
                    onClose={() => {
                    }}
                    footer={
                        <div>
                            <button>Cancel</button>
                            <button>Confirm</button>
                        </div>
                    }
                >
                    Content
                </Modal>,
            );
            expect(screen.getByText('Cancel')).toBeInTheDocument();
            expect(screen.getByText('Confirm')).toBeInTheDocument();
        });
    });

    describe('Content', () => {
        it('should render children content', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    <p>Test content</p>
                </Modal>,
            );
            expect(screen.getByText('Test content')).toBeInTheDocument();
        });

        it('should render complex children', () => {
            render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    <div>
                        <h3>Form Title</h3>
                        <input placeholder="Name"/>
                        <button>Submit</button>
                    </div>
                </Modal>,
            );
            expect(screen.getByPlaceholderText('Name')).toBeInTheDocument();
            expect(screen.getByText('Submit')).toBeInTheDocument();
        });
    });

    describe('Accessibility', () => {
        it('leaves the dialog semantics to the native element', () => {
            render(<Modal isOpen onClose={() => {}}>Content</Modal>);

            const dialog = screen.getByRole('dialog');
            expect(dialog.tagName).toBe('DIALOG');
            expect(dialog).not.toHaveAttribute('role');
            expect(dialog).not.toHaveAttribute('aria-modal');
        });

        it('names each of two stacked dialogs by its own title', () => {
            render(
                <>
                    <Modal isOpen onClose={() => {}} title="Spodní">A</Modal>
                    <Modal isOpen onClose={() => {}} title="Horní">B</Modal>
                </>,
            );

            expect(screen.getByRole('dialog', {name: 'Spodní'})).toHaveTextContent('A');
            expect(screen.getByRole('dialog', {name: 'Horní'})).toHaveTextContent('B');
        });

        it('does not override the hidden state of a closed dialog', () => {
            render(<Modal isOpen onClose={() => {}}>Content</Modal>);

            const classes = screen.getByRole('dialog').className.split(' ');
            expect(classes).toContain('open:flex');
            expect(classes).not.toContain('flex');
        });

        it('should not have aria-labelledby when title is not provided', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }}>
                    Content
                </Modal>,
            );
            const dialog = container.querySelector('dialog');
            expect(dialog).not.toHaveAttribute('aria-labelledby');
        });
    });

    describe('Custom Styling', () => {
        it('should apply custom className', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {
                }} className="custom-modal">
                    Content
                </Modal>,
            );
            const modal = container.querySelector('.custom-modal');
            expect(modal).toBeInTheDocument();
        });
    });

    describe('Extended Size Variants', () => {
        it('should apply max-w-2xl when size is 2xl', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} size="2xl">
                    Content
                </Modal>
            )
            expect(container.querySelector('.md\\:max-w-2xl')).toBeInTheDocument()
        })

        it('should apply max-w-4xl when size is 4xl', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} size="4xl">
                    Content
                </Modal>
            )
            expect(container.querySelector('.md\\:max-w-4xl')).toBeInTheDocument()
        })
    });

    describe('Header Icon Prop', () => {
        it('should render icon before the title', () => {
            render(
                <Modal isOpen={true} onClose={() => {}} title="Nadpis" headerIcon={<svg data-testid="header-icon"/>}>
                    Content
                </Modal>,
            );
            const icon = screen.getByTestId('header-icon');
            const title = screen.getByTestId('modal-title');
            expect(icon).toBeInTheDocument();
            expect(icon.compareDocumentPosition(title!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
        });

        it('should tint the header with primary-subtle when headerIcon is provided', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} title="Nadpis" headerIcon={<svg/>}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('[data-testid="modal-header"]')).toHaveClass('bg-primary-subtle');
        });

        it('should keep base header background without headerIcon', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} title="Nadpis">
                    Content
                </Modal>,
            );
            expect(container.querySelector('[data-testid="modal-header"]')).toBeInTheDocument();
            expect(container.querySelector('[data-testid="modal-header"]')).not.toHaveClass('bg-primary-subtle');
        });

        it('should render compact close button with header icon', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} title="Nadpis" headerIcon={<svg/>}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('[data-testid="modal-close-button"]')).toHaveClass('h-control-sm', 'w-control-sm');
        });
    });

    describe('Context Strip Prop', () => {
        it('should render context strip above the content inside scroll area', () => {
            render(
                <Modal isOpen={true} onClose={() => {}} context={<div data-testid="context-content">Event name</div>}>
                    Form content
                </Modal>,
            );
            const strip = screen.getByTestId('modal-context');
            expect(strip).toBeInTheDocument();
            expect(strip).toHaveTextContent('Event name');
            const scrollArea = strip.parentElement!;
            expect(scrollArea).toHaveClass('overflow-y-auto');
            expect(scrollArea).toContainElement(screen.getByText('Form content'));
        });

        it('should style context strip with subtle background and bottom border', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} context={<div>ctx</div>}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('[data-testid="modal-context"]')).toHaveClass('bg-surface-sunken', 'border-b', 'border-border');
        });

        it('should not render context strip when not provided', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('[data-testid="modal-context"]')).not.toBeInTheDocument();
        });
    });

    describe('Footer Note Prop', () => {
        it('should render footer note in the left slot', () => {
            render(
                <Modal isOpen={true} onClose={() => {}} footerNote={<span>Poznámka</span>}>
                    Content
                </Modal>,
            );
            expect(screen.getByTestId('modal-footer-note')).toHaveTextContent('Poznámka');
        });

        it('should render footer when only footerNote is provided', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}} footerNote={<span>Poznámka</span>}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('.border-t')).toBeInTheDocument();
        });

        it('should not render footer area when neither footer nor footerNote provided', () => {
            const {container} = render(
                <Modal isOpen={true} onClose={() => {}}>
                    Content
                </Modal>,
            );
            expect(container.querySelector('.border-t')).not.toBeInTheDocument();
        });
    });

    describe('Keyboard and focus', () => {
        const Harness = ({onClose}: {onClose: () => void}) => {
            const [open, setOpen] = useState(false);
            return (
                <>
                    <button type="button" onClick={() => setOpen(true)}>Otevřít</button>
                    <Modal isOpen={open} onClose={() => {
                        onClose();
                        setOpen(false);
                    }} title="Nadpis">
                        <input aria-label="Jméno" autoFocus/>
                    </Modal>
                </>
            );
        };

        it('calls onClose on Escape', async () => {
            const user = userEvent.setup();
            const onClose = vi.fn();
            render(<Harness onClose={onClose}/>);
            await user.click(screen.getByRole('button', {name: 'Otevřít'}));

            await user.keyboard('{Escape}');

            expect(onClose).toHaveBeenCalledTimes(1);
            expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        });

        it('moves focus into the dialog and back to the trigger after closing', async () => {
            const user = userEvent.setup();
            render(<Harness onClose={vi.fn()}/>);
            const trigger = screen.getByRole('button', {name: 'Otevřít'});

            await user.click(trigger);
            expect(screen.getByRole('dialog')).toContainElement(document.activeElement as HTMLElement);

            await user.click(screen.getByRole('button', {name: 'Zavřít dialog'}));
            expect(trigger).toHaveFocus();
        });

        it('opens as a modal dialog', () => {
            const showModal = vi.spyOn(HTMLDialogElement.prototype, 'showModal');
            render(<Modal isOpen onClose={vi.fn()}>Content</Modal>);

            expect(showModal).toHaveBeenCalled();
            showModal.mockRestore();
        });
    });
});
