import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import {HalFormsSection} from './HalFormsSection.tsx';
import type {HalFormsTemplate} from '../../api';
import {mockHalFormsTemplate} from '../../__mocks__/halData.ts';
import {useHalPageData} from '../../hooks/useHalPageData';
import {vi} from 'vitest';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

// Mock the HalFormButton component since we're testing HalFormsSection in isolation
vi.mock('./HalFormButton.tsx', () => ({
    HalFormButton: ({name}: { name: string }) => (
        <button data-testid={`hal-form-button-${name}`}>
            {name}
        </button>
    ),
}));

const createMockPageData = (overrides: Record<string, unknown> = {}) => ({
    resourceData: null,
    isLoading: false,
    error: null,
    navigateToResource: vi.fn(),
    refetch: async () => {
    },
    getResourceLink: vi.fn(),
    ...overrides,
});

describe('HalFormsSection Component', () => {
    const mockTemplate = (overrides = {}): HalFormsTemplate => mockHalFormsTemplate(overrides);

    beforeEach(() => {
        const mockUseHalPageData = vi.mocked(useHalPageData);
        mockUseHalPageData.mockReturnValue(createMockPageData() as unknown as ReturnType<typeof useHalPageData>);
    });

    afterEach(() => {
        vi.clearAllMocks();
    });

    describe('Rendering', () => {
        it('should not render when the page resource has no templates', () => {
            const {container} = render(<HalFormsSection/>);
            expect(container.firstChild).toBeNull();
        });

        it('should render when resourceData._templates is provided automatically', () => {
            const mockUseHalPageData = vi.mocked(useHalPageData);
            mockUseHalPageData.mockReturnValue(createMockPageData({
                resourceData: {
                    _templates: {
                        create: mockTemplate({title: 'Create'}),
                    },
                },
            }) as unknown as ReturnType<typeof useHalPageData>);

            render(<HalFormsSection/>);

            const heading = screen.getByRole('heading', {level: 3});
            expect(heading).toBeInTheDocument();
        });

        it('should not render when the resource has no templates', () => {
            const {container} = render(<HalFormsSection resource={{_templates: {}}}/>);
            expect(container.firstChild).toBeNull();
        });

        it('should render section when a resource with templates is provided', () => {
            const templates = {
                create: mockTemplate({title: 'Create'}),
            };
            render(<HalFormsSection resource={{_templates: templates}}/>);

            const heading = screen.getByRole('heading', {level: 3});
            expect(heading).toBeInTheDocument();
            expect(heading).toHaveTextContent('Dostupné formuláře');
        });

        it('should render HalFormButton for each template', () => {
            const templates = {
                create: mockTemplate({title: 'Create'}),
                update: mockTemplate({title: 'Update', method: 'PUT'}),
                delete: mockTemplate({title: 'Delete', method: 'DELETE'}),
            };
            render(<HalFormsSection resource={{_templates: templates}}/>);

            expect(screen.getByTestId('hal-form-button-create')).toBeInTheDocument();
            expect(screen.getByTestId('hal-form-button-update')).toBeInTheDocument();
            expect(screen.getByTestId('hal-form-button-delete')).toBeInTheDocument();
        });
    });
});
