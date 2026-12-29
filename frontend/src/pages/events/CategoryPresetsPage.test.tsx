import '@testing-library/jest-dom';
import {render, screen, fireEvent, within, waitFor} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {useEventSettingsTabs} from '../../hooks/useRootNavigation';
import {useHalPageData} from '../../hooks/useHalPageData';
import type {UseHalPageDataReturn} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {CategoryPresetsPage} from './CategoryPresetsPage';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {ToastProvider} from '../../contexts/ToastContext.tsx';

vi.mock('../../hooks/useRootNavigation', () => ({
    useEventSettingsTabs: vi.fn(),
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../contexts/HalFormContext.tsx', () => ({
    HalFormProvider: ({children}: {children: React.ReactNode}) => children,
}));

vi.mock('../../contexts/halFormContext.ts', () => ({
    useHalForm: vi.fn().mockReturnValue({
        displayHalForm: vi.fn(),
        currentFormRequest: null,
        closeForm: vi.fn(),
    }),
}));

vi.mock('../../hooks/useHalFormData', () => ({
    useHalFormData: (_template: unknown, resourceData: Record<string, unknown>) => ({
        formData: resourceData ?? {},
        isLoadingTargetData: false,
        targetFetchError: null,
        refetchTargetData: vi.fn(),
    }),
}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn().mockReturnValue({data: undefined, error: null}),
    useAuthorizedMutation: vi.fn().mockReturnValue({
        mutate: vi.fn(),
        isPending: false,
        error: null,
    }),
}));

vi.mock('../../api/authorizedFetch', () => ({
    authorizedFetch: vi.fn(),
    ApiError: class ApiError extends Error {
        public status: number;
        public fieldErrors: Record<string, string>;
        constructor(status: number, details: {fieldErrors?: Record<string, string>} = {}) {
            super(`HTTP ${status}`);
            this.status = status;
            this.fieldErrors = details.fieldErrors ?? {};
        }
    },
}));

const createMockPageData = (resourceData: HalResponse | null, overrides: Partial<UseHalPageDataReturn> = {}) =>
    makePageData({
        resourceData,
        getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost/api/category-presets'}),
        ...overrides,
    });

const renderPage = (pageData: UseHalPageDataReturn) => {
    vi.mocked(useHalPageData).mockReturnValue(pageData);
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}});
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/category-presets']}>
                <ToastProvider>
                <CategoryPresetsPage />
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>,
    );
};

const buildPresetRow = (overrides?: Record<string, unknown>) => ({
    id: 'preset-1',
    name: 'Základní šablona',
    categories: ['A', 'B'],
    _links: {self: {href: '/api/category-presets/preset-1'}},
    ...overrides,
});

const mockRootItems = (items: {rel: string; href: string; label: string; section: string}[]) => {
    vi.mocked(useEventSettingsTabs).mockReturnValue({data: items} as unknown as ReturnType<typeof useEventSettingsTabs>);
};

const renderPageWithPresets = (presets: unknown[]) => {
    const resourceData: HalResponse = {
        _links: {self: {href: 'http://localhost/api/category-presets'}},
        _embedded: {categoryPresetDtoList: presets},
        page: {size: 10, totalElements: presets.length, totalPages: 1, number: 0},
    };
    vi.mocked(useAuthorizedQuery).mockReturnValue({data: resourceData, error: null} as unknown as ReturnType<typeof useAuthorizedQuery>);
    const pageData = createMockPageData(resourceData);
    return renderPage(pageData);
};

describe('CategoryPresetsPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        mockRootItems([{rel: 'category-presets', href: '/category-presets', label: 'Šablony', section: 'admin'}]);
    });

    describe('access control', () => {
        it('shows access denied and no presets content when root resource lacks category-presets link', () => {
            mockRootItems([{rel: 'events', href: '/events', label: 'Akce', section: 'main'}]);
            renderPage(createMockPageData({_links: {self: {href: '/api/category-presets'}}}));

            expect(screen.getByText('Přístup odepřen')).toBeInTheDocument();
            expect(screen.queryByRole('heading', {name: 'Seznam šablon'})).not.toBeInTheDocument();
            expect(useAuthorizedQuery).not.toHaveBeenCalled();
        });

        it('shows no content while root navigation is loading', () => {
            vi.mocked(useEventSettingsTabs).mockReturnValue({data: undefined} as unknown as ReturnType<typeof useEventSettingsTabs>);
            renderPage(createMockPageData(null));

            expect(screen.queryByText('Přístup odepřen')).not.toBeInTheDocument();
            expect(screen.queryByRole('heading', {name: 'Seznam šablon'})).not.toBeInTheDocument();
        });
    });

    it('renders page title "Šablony kategorií"', () => {
        renderPage(createMockPageData(null));
        expect(screen.getByRole('heading', {name: 'Seznam šablon'})).toBeInTheDocument();
    });

    describe('"Přidat šablonu" button', () => {
        it('shows button when createCategoryPreset template exists', () => {
            const resourceData: HalResponse = {
                _links: {self: {href: '/api/category-presets'}},
                _templates: {
                    createCategoryPreset: mockHalFormsTemplate({
                        method: 'POST',
                        target: '/api/category-presets',
                        title: 'Přidat šablonu',
                    }),
                },
            };
            renderPage(createMockPageData(resourceData));
            expect(screen.getByRole('button', {name: /přidat šablonu/i})).toBeInTheDocument();
        });

        it('does NOT show button when createCategoryPreset template is absent', () => {
            const resourceData: HalResponse = {
                _links: {self: {href: '/api/category-presets'}},
            };
            renderPage(createMockPageData(resourceData));
            expect(screen.queryByRole('button', {name: /přidat šablonu/i})).not.toBeInTheDocument();
        });
    });

    describe('row click behaviour', () => {
        it('does not call navigateToResource when a row is clicked', () => {
            const navigateToResource = vi.fn();
            const resourceData: HalResponse = {
                _links: {self: {href: 'http://localhost/api/category-presets'}},
                _embedded: {categoryPresetDtoList: [buildPresetRow()]},
                page: {size: 10, totalElements: 1, totalPages: 1, number: 0},
            };
            vi.mocked(useAuthorizedQuery).mockReturnValue({data: resourceData, error: null} as unknown as ReturnType<typeof useAuthorizedQuery>);
            renderPage(createMockPageData(resourceData, {navigateToResource, refetch: async () => {}, getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost/api/category-presets'})}));

            fireEvent.click(screen.getByText('Základní šablona'));

            expect(navigateToResource).not.toHaveBeenCalled();
        });
    });

    describe('Akce column — action buttons on preset rows', () => {
        it('renders Akce column header', () => {
            renderPage(createMockPageData({_links: {self: {href: '/api/category-presets'}}}));
            expect(screen.getByText('Akce')).toBeInTheDocument();
        });

        it('shows edit button when _templates.updateCategoryPreset is present on a row', () => {
            const preset = buildPresetRow({
                _templates: {updateCategoryPreset: mockHalFormsTemplate({method: 'PUT', title: 'Upravit šablonu'})},
            });
            renderPageWithPresets([preset]);
            expect(screen.getByRole('button', {name: 'Upravit'})).toBeInTheDocument();
        });

        it('does NOT show edit button when _templates.updateCategoryPreset is absent', () => {
            renderPageWithPresets([buildPresetRow()]);
            expect(screen.queryByRole('button', {name: 'Upravit'})).not.toBeInTheDocument();
        });

        it('shows delete button when _templates.deleteCategoryPreset is present on a row', () => {
            const preset = buildPresetRow({
                _templates: {deleteCategoryPreset: mockHalFormsTemplate({method: 'DELETE', title: 'Smazat šablonu'})},
            });
            renderPageWithPresets([preset]);
            expect(screen.getByRole('button', {name: 'Smazat šablonu'})).toBeInTheDocument();
        });

        it('does NOT show delete button when _templates.deleteCategoryPreset is absent', () => {
            renderPageWithPresets([buildPresetRow()]);
            expect(screen.queryByRole('button', {name: 'Smazat šablonu'})).not.toBeInTheDocument();
        });

        it('shows empty action cell when row has neither updateCategoryPreset nor deleteCategoryPreset', () => {
            renderPageWithPresets([buildPresetRow()]);
            expect(screen.queryByRole('button', {name: 'Upravit'})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: 'Smazat šablonu'})).not.toBeInTheDocument();
        });

        it('opens dialog titled by the template when edit button is clicked', () => {
            const row = buildPresetRow({
                _templates: {updateCategoryPreset: mockHalFormsTemplate({method: 'PUT', title: 'Upravit šablonu'})},
            });
            renderPageWithPresets([row]);

            fireEvent.click(screen.getByRole('button', {name: 'Upravit'}));

            expect(screen.getByRole('dialog')).toBeInTheDocument();
            expect(within(screen.getByRole('dialog')).getAllByRole('heading', {name: 'Upravit šablonu'})[0]).toBeInTheDocument();
        });

        it('opens dialog titled by the template when delete button is clicked', () => {
            const row = buildPresetRow({
                _templates: {deleteCategoryPreset: mockHalFormsTemplate({method: 'DELETE', title: 'Smazat šablonu'})},
            });
            renderPageWithPresets([row]);

            fireEvent.click(screen.getByRole('button', {name: 'Smazat šablonu'}));

            expect(screen.getByRole('dialog')).toBeInTheDocument();
            expect(within(screen.getByRole('dialog')).getAllByRole('heading', {name: 'Smazat šablonu'})[0]).toBeInTheDocument();
        });

        it('submits to the item self link path when the template has no target', () => {
            const mutate = vi.fn();
            vi.mocked(useAuthorizedMutation).mockReturnValue({mutate, isPending: false, error: null} as unknown as ReturnType<typeof useAuthorizedMutation>);
            const row = buildPresetRow({
                _links: {self: {href: 'https://localhost:8443/api/category-presets/preset-1'}},
                _templates: {updateCategoryPreset: mockHalFormsTemplate({method: 'PUT', title: 'Upravit šablonu', target: undefined, properties: []})},
            });
            renderPageWithPresets([row]);

            fireEvent.click(screen.getByRole('button', {name: 'Upravit'}));
            fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', {name: /uložit|odeslat|potvrdit/i}));

            return waitFor(() => expect(mutate).toHaveBeenCalledWith(expect.objectContaining({url: expect.stringMatching(/\/api\/category-presets\/preset-1$/)}), expect.anything()));
        });
    });

    describe('on a phone', () => {
        const viewport = (mobile: boolean) => vi.mocked(window.matchMedia).mockImplementation((query: string) => ({
            matches: mobile && query === '(max-width: 639px)',
            media: query,
            addEventListener: vi.fn(),
            removeEventListener: vi.fn(),
        }) as unknown as MediaQueryList);

        beforeEach(() => {
            viewport(true);
        });

        afterEach(() => {
            viewport(false);
        });

        it('offers the row action the template allows and opens its dialog', () => {
            renderPageWithPresets([buildPresetRow({
                _templates: {updateCategoryPreset: mockHalFormsTemplate({method: 'PUT', title: 'Upravit'})},
            })]);

            expect(screen.queryByRole('table')).not.toBeInTheDocument();
            expect(screen.getByText('Základní šablona')).toBeInTheDocument();
            expect(screen.getByText('A')).toBeInTheDocument();
            fireEvent.click(screen.getByRole('button', {name: 'Upravit'}));

            expect(screen.getByRole('dialog')).toBeInTheDocument();
        });

        it('offers no row action without the template', () => {
            renderPageWithPresets([buildPresetRow()]);

            expect(screen.queryByRole('table')).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: 'Upravit'})).not.toBeInTheDocument();
        });
    });
});
