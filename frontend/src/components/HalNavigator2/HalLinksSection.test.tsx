import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {BrowserRouter} from 'react-router-dom';
import {HalLinksSection} from './HalLinksSection.tsx';
import {useHalPageData} from '../../hooks/useHalPageData';
import {vi} from 'vitest';
import {labels} from '../../localization';
import type {Link} from '../../api/types';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const TestWrapper = ({children}: { children: React.ReactNode }) => (
    <BrowserRouter>
        {children}
    </BrowserRouter>
);

const renderWithRouter = (component: React.ReactElement) => {
    return render(component, {wrapper: TestWrapper});
};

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

describe('HalLinksSection Component', () => {
    beforeEach(() => {
        const mockUseHalPageData = vi.mocked(useHalPageData);
        mockUseHalPageData.mockReturnValue(createMockPageData() as unknown as ReturnType<typeof useHalPageData>);
    });

    afterEach(() => {
        vi.clearAllMocks();
    });

    describe('Rendering', () => {
        it('should not render when links are not provided (no resourceData._links)', () => {
            const {container} = renderWithRouter(
                <HalLinksSection/>
            );
            expect(container.firstChild).toBeNull();
        });

        it('should render when resourceData._links is provided automatically', () => {
            const mockUseHalPageData = vi.mocked(useHalPageData);
            mockUseHalPageData.mockReturnValue(createMockPageData({
                resourceData: {
                    _links: {
                        next: {href: '/api/items?page=1'},
                    },
                },
            }) as unknown as ReturnType<typeof useHalPageData>);

            const {container} = renderWithRouter(
                <HalLinksSection/>
            );
            expect(container.querySelector('div')).toBeInTheDocument();
        });

        it('should not render when links object is empty', () => {
            const {container} = renderWithRouter(
                <HalLinksSection links={{}} onNavigate={() => {
                }}/>
            );
            expect(container.firstChild).toBeNull();
        });
    });

    describe('Link Filtering', () => {
        it('should render only non-self links', () => {
            const links = {
                self: {href: '/api/items/1'},
                prev: {href: '/api/items?page=0', title: 'Previous'},
                next: {href: '/api/items?page=1', title: 'Next'},
            };
            renderWithRouter(
                <HalLinksSection links={links} onNavigate={() => {
                }}/>
            );
            const buttons = screen.getAllByRole('button');
            expect(buttons).toHaveLength(2); // prev and next, not self
            expect(screen.getByRole('heading', {level: 3})).toBeInTheDocument();
        });

        it('should render empty fragment when only self link exists', () => {
            const links = {
                self: {href: '/api/items/1'},
            };
            const {container} = renderWithRouter(
                <HalLinksSection links={links} onNavigate={() => {
                }}/>
            );
            // Should render a fragment (empty)
            expect(container.querySelector('button')).not.toBeInTheDocument();
        });
    });

    describe('Link Rendering', () => {
        it('should use link title as button text when available', () => {
            const links = {
                next: {href: '/api/items?page=1', title: 'Go to Next'},
            };
            renderWithRouter(
                <HalLinksSection links={links} onNavigate={() => {
                }}/>
            );
            expect(screen.getByText('Go to Next')).toBeInTheDocument();
        });

        it('should use link rel as button text when title not available', () => {
            const links = {
                next: {href: '/api/items?page=1'},
            };
            renderWithRouter(
                <HalLinksSection links={links} onNavigate={() => {
                }}/>
            );
            expect(screen.getByText('next')).toBeInTheDocument();
        });
    });

    describe('Navigation', () => {
        it('should call onNavigate with correct href for array links', async () => {
            const user = userEvent.setup();
            const mockOnNavigate = vi.fn();
            const links = {
                item: [
                    {href: '/api/items/1', title: 'Item 1'},
                    {href: '/api/items/2', title: 'Item 2'},
                ],
            };
            renderWithRouter(
                <HalLinksSection links={links} onNavigate={mockOnNavigate}/>
            );
            const button2 = screen.getByText('Item 2');
            await user.click(button2);
            expect(button2.closest('button')).toHaveAttribute('title', 'item');
            expect(mockOnNavigate).toHaveBeenCalledWith('/api/items/2');
        });
    });

    describe('Edge Cases', () => {
        it('should handle links with no href', () => {
            const links = {
                broken: {title: 'Broken Link'} as unknown as Link,
            };
            const mockOnNavigate = vi.fn();
            renderWithRouter(
                <HalLinksSection links={links} onNavigate={mockOnNavigate}/>
            );
            expect(screen.getByText('Broken Link')).toBeInTheDocument();
        });
    });

    describe('Link labels', () => {
        it('shows the localized label of a known relation and the raw name of an unknown one', () => {
            renderWithRouter(
                <HalLinksSection
                    links={{trainingGroup: {href: '/api/a'}, members: {href: '/api/b'}, somethingElse: {href: '/api/c'}}}
                    onNavigate={vi.fn()}
                />
            );

            expect(screen.getByRole('button', {name: labels.links.trainingGroup})).toBeInTheDocument();
            expect(screen.getByRole('button', {name: labels.nav.members})).toBeInTheDocument();
            expect(screen.getByRole('button', {name: 'somethingElse'})).toBeInTheDocument();
        });
    });
});
