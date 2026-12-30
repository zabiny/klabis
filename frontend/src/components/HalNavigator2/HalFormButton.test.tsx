import '@testing-library/jest-dom';
import React from 'react';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {HalFormButton} from './HalFormButton.tsx';
import {mockHalFormsTemplate} from '../../__mocks__/halData.ts';
import type {HalResponse} from '../../api';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {useHalPageData} from '../../hooks/useHalPageData';
import {HalRouteContext} from '../../contexts/halRouteContext.ts';
import {vi} from 'vitest';
import type {HalFormDisplayProps} from './HalFormDisplay.tsx';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const createMockPageData = (resourceData: HalResponse | null, pathname: string = '/members/123') => ({
    resourceData,
    isLoading: false,
    error: null,
    pathname,
    navigateToResource: vi.fn(),
    refetch: async () => {
    },
    getResourceLink: vi.fn(),
});

beforeEach(() => {
    const mockUseHalPageData = vi.mocked(useHalPageData);
    mockUseHalPageData.mockReturnValue(createMockPageData(null) as unknown as ReturnType<typeof useHalPageData>);
});

// Mock dependencies
vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

vi.mock('../../api/hateoas', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../api/hateoas')>()),
    submitHalFormsData: vi.fn(),
}));

vi.mock('./HalFormDisplay.tsx', () => ({
    HalFormDisplay: ({template, templateName}: HalFormDisplayProps) => (
        <div data-testid="hal-forms-display">
            <h3>{template.title || templateName}</h3>
        </div>
    ),
}));

vi.mock('../UI/Modal.tsx', () => ({
    Modal: ({isOpen, children, onClose, title}: {isOpen: boolean; children: React.ReactNode; onClose: () => void; title?: string}) => (
        isOpen ? (
            <div data-testid="modal-overlay" role="dialog">
                {title && <h4 data-testid="modal-overlay-title">{title}</h4>}
                {children}
                <button onClick={onClose} data-testid="modal-close-button">Close Modal</button>
            </div>
        ) : null
    ),
}));

describe('HalFormButton Component', () => {
    let queryClient: QueryClient;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
        vi.clearAllMocks();
    });

    const renderWithPageData = (
        ui: React.ReactElement,
        pageData: ReturnType<typeof createMockPageData>,
        initialEntries: string[] = ['/members/123']
    ) => {
        const mockUseHalPageData = vi.mocked(useHalPageData);
        mockUseHalPageData.mockReturnValue(pageData as unknown as ReturnType<typeof useHalPageData>);

        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter initialEntries={initialEntries}>
                    <HalRouteContext.Provider value={{
                        resourceData: pageData.resourceData,
                        pathname: pageData.pathname,
                    } as unknown as React.ContextType<typeof HalRouteContext>}>
                        {ui}
                    </HalRouteContext.Provider>
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    describe('Template Existence Check', () => {
        it.each<[string, HalResponse | null]>([
            ['resourceData is null', null],
            ['_templates is undefined', {id: 1, name: 'Test Resource'}],
            ['template with given name does not exist', {
                id: 1,
                name: 'Test Resource',
                _templates: {update: mockHalFormsTemplate({title: 'Update'})},
            }],
        ])('should render nothing when %s', (_case, resourceData) => {
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );
            expect(screen.queryByTestId('form-template-button-create')).not.toBeInTheDocument();
        });
    });

    describe('Button Rendering', () => {
        it('should display template title as button text', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create Member'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );
            expect(screen.getByText('Create Member')).toBeInTheDocument();
        });

        it('should display template name when title is not provided', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: undefined}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );
            expect(screen.getByText('create')).toBeInTheDocument();
        });

        it('should be named by its visible text without aria-label', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create Member'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );
            const button = screen.getByRole('button', {name: 'Create Member'});
            expect(button).not.toHaveAttribute('aria-label');
        });

        it('should name icon-only button by the template label', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create Member'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create" hideLabel icon={<svg/>}/>,
                createMockPageData(resourceData)
            );
            expect(screen.getByRole('button', {name: 'Create Member'})).toBeInTheDocument();
        });

        it('should have data-testid attribute', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );
            expect(screen.getByTestId('form-template-button-create')).toBeInTheDocument();
        });
    });

    describe('Modal', () => {
        it('should render modal overlay when form is requested', async () => {
            const user = userEvent.setup();
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );

            // Modal should not be visible initially
            expect(screen.queryByTestId('modal-overlay')).not.toBeInTheDocument();

            // Click button to open modal
            const button = screen.getByRole('button', {name: /create/i});
            await user.click(button);

            // Modal should be displayed
            expect(screen.getByTestId('modal-overlay')).toBeInTheDocument();
            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
        });

        it('should close modal when close button is clicked', async () => {
            const user = userEvent.setup();
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );

            // Open modal
            const button = screen.getByRole('button', {name: /create/i});
            await user.click(button);

            expect(screen.getByTestId('modal-overlay')).toBeInTheDocument();

            // Close modal via close button in overlay
            const closeButton = screen.getByTestId('modal-close-button');
            await user.click(closeButton);

            // Modal should be closed
            expect(screen.queryByTestId('modal-overlay')).not.toBeInTheDocument();
        });
    });

    describe('Accessibility', () => {
        it('should have title attribute', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create New Member'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create"/>,
                createMockPageData(resourceData)
            );
            const button = screen.getByRole('button');
            expect(button).toHaveAttribute('title', 'Create New Member');
        });
    });

    describe('Label Prop', () => {
        it('should display explicit label instead of template title', () => {
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    create: mockHalFormsTemplate({title: 'Create Member'}),
                },
            };
            renderWithPageData(
                <HalFormButton name="create" label="Registrovat člena"/>,
                createMockPageData(resourceData)
            );
            expect(screen.getByText('Registrovat člena')).toBeInTheDocument();
            expect(screen.queryByText('Create Member')).not.toBeInTheDocument();
        });
    });

    describe('Dialog Title (dialogTitle prop)', () => {
        it('should show dialogTitle in modal header when provided', async () => {
            const user = userEvent.setup();
            const resourceData: HalResponse = {
                id: 1,
                _templates: {
                    suspendMember: mockHalFormsTemplate({title: undefined}),
                },
            };
            renderWithPageData(
                <HalFormButton name="suspendMember" dialogTitle="Ukončení členství"/>,
                createMockPageData(resourceData)
            );

            const button = screen.getByRole('button');
            await user.click(button);

            expect(screen.getByText('Ukončení členství')).toBeInTheDocument();
        });
    });
});
