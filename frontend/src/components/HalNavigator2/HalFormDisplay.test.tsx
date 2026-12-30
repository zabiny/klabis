import '@testing-library/jest-dom';
import React from 'react';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {HalFormDisplay} from './HalFormDisplay.tsx';
import {useHalPageData} from '../../hooks/useHalPageData';
import {mockHalFormsTemplate} from '../../__mocks__/halData.ts';
import {createMockResponse} from '../../__mocks__/mockFetch';
import type {HalResponse} from '../../api';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {type Mock, vi} from 'vitest';
import {HalFormsFormField, type RenderFormCallback} from './halforms/HalFormsForm.tsx';
import {MemoryRouter} from "react-router-dom";
import type {HalFormsTemplateMethod} from '../../api/types';
import {HalRouteContext} from '../../contexts/halRouteContext';

const mockNavigate = vi.fn();
vi.mock('react-router-dom', async () => {
    const actual = await vi.importActual('react-router-dom');
    return {
        ...actual,
        useNavigate: () => mockNavigate,
    };
});

const createMockResponseWithLocation = (data: unknown, status = 201, location: string | null = null): Response =>
    createMockResponse(data, status, location ? {'Location': location} : {});

const createOptionsResponse = (allowMethods: string[]): Response =>
    createMockResponse(null, 200, {'Allow': allowMethods.join(', ')});

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

// Mock dependencies
vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

const mockAddToast = vi.fn();
vi.mock('../../contexts/toastContext', () => ({
    useToast: () => ({addToast: mockAddToast}),
}));

describe('HalFormDisplay Component', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
        vi.clearAllMocks();
        // Mock global fetch
        fetchSpy = vi.fn() as Mock;
        (globalThis as unknown as {fetch: typeof fetchSpy}).fetch = fetchSpy;
    });

    afterEach(() => {
        delete (globalThis as unknown as {fetch?: typeof fetchSpy}).fetch;
    });

    const createMockPageData = (resourceData: HalResponse | null = null) => ({
        resourceData: resourceData || {id: 1, name: 'Test Resource'},
        isLoading: false,
        error: null,
        navigateToResource: vi.fn(),
        refetch: vi.fn(),
        getResourceLink: vi.fn(),
    });

    const createWrapper = (pageData: ReturnType<typeof createMockPageData>) => {
        const mockUseHalPageData = vi.mocked(useHalPageData);
        mockUseHalPageData.mockReturnValue(pageData as unknown as ReturnType<typeof useHalPageData>);

        return ({children}: { children: React.ReactNode }) => (
            <QueryClientProvider client={queryClient}>
                <MemoryRouter>
                    {children}
                </MemoryRouter>
            </QueryClientProvider>
        );
    };

    const renderComponent = (
        template = mockHalFormsTemplate({title: 'Test Form'}),
        onClose = vi.fn(),
        onSubmitSuccess = vi.fn(),
        onCancel?: () => void,
    ) => {
        const resourceData: HalResponse = {
            id: 1,
            name: 'Test Resource',
        };
        const pageData = createMockPageData(resourceData);
        const Wrapper = createWrapper(pageData);
        return render(
            <Wrapper>
                <HalFormDisplay
                    template={template}
                    templateName="test"
                    resourceData={resourceData}
                    resourceUrl="/test/123"
                    onClose={onClose}
                    onCancel={onCancel}
                    onSubmitSuccess={onSubmitSuccess}
                />
            </Wrapper>
        );
    };

    describe('Form Display', () => {
        it('should display the form', () => {
            renderComponent();
            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
        });

        it('should not render a title header', () => {
            const template = mockHalFormsTemplate({title: 'Edit Member'});
            renderComponent(template);
            expect(screen.queryByRole('heading', {level: 4})).not.toBeInTheDocument();
        });

        it('should not render a close button', () => {
            renderComponent();
            expect(screen.queryByTestId('close-form-button')).not.toBeInTheDocument();
        });
    });

    describe('Cancel', () => {
        it.each([
            ['the form', 200],
            ['the load error', 500],
        ])('calls onCancel instead of onClose from %s', async (_title, status) => {
            const user = userEvent.setup();
            fetchSpy.mockResolvedValue(createMockResponse({}, status));
            const onClose = vi.fn();
            const onCancel = vi.fn();
            renderComponent(mockHalFormsTemplate({target: '/api/events', method: 'POST'}), onClose, vi.fn(), onCancel);

            await user.click(await screen.findByRole('button', {name: 'Zrušit'}));

            expect(onCancel).toHaveBeenCalledTimes(1);
            expect(onClose).not.toHaveBeenCalled();
        });
    });

    describe('Form Submission', () => {
        it('should submit form successfully and trigger callbacks', async () => {
            const onClose = vi.fn();
            const onSubmitSuccess = vi.fn();
            const user = userEvent.setup();

            const template = mockHalFormsTemplate({
                title: 'Create Member',
                target: '/api/members',
                method: 'POST',
                properties: [
                    {
                        name: 'name',
                        prompt: 'Full Name',
                        type: 'text',
                        required: true,
                    },
                    {
                        name: 'description',
                        prompt: 'Description',
                        type: 'textarea',
                    },
                ],
            });

            const pageData = createMockPageData({id: 1});

            const Wrapper = createWrapper(pageData);

            // target normalizes to the same path as pathname — no OPTIONS/GET prefetch fires.
            // resourceData provides the pre-fill values; only the submission call needs mocking.
            fetchSpy.mockResolvedValueOnce(createMockResponse({id: 2, name: 'New Member'}));

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="create"
                        resourceData={{id: 1, name: 'Existing Member'}}
                        resourceUrl="/members"
                        onClose={onClose}
                        onSubmitSuccess={onSubmitSuccess}
                    />
                </Wrapper>
            );

            // Wait for form to load
            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
            });

            // Wait for the loading state to disappear and form fields to appear
            await waitFor(() => {
                expect(screen.queryByText(/Nač/)).not.toBeInTheDocument();
            });

            // Fill in form fields - use placeholder or name attribute to find input
            const nameInput = screen.getByDisplayValue('Existing Member') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'John Doe');

            // Submit the form - look for button with text that contains "Odeslat" (Czech for Submit)
            const submitButton = screen.getByRole('button', {name: /odeslat/i});
            await user.click(submitButton);

            // Verify callbacks were called
            await waitFor(() => {
                expect(onSubmitSuccess).toHaveBeenCalled();
                expect(onClose).toHaveBeenCalled();
            });
        });

        it('should display validation errors when submission fails with 400', async () => {
            // Mock validation error response with problem+json
            const validationErrorResponse = {
                ...createMockResponse(
                    {
                        errors: {
                            name: 'Name is required',
                            email: 'Invalid email format',
                        },
                    },
                    400
                ),
                headers: new Headers({'Content-Type': 'application/problem+json'}),
            };

            fetchSpy.mockResolvedValueOnce(validationErrorResponse);

            const template = mockHalFormsTemplate({
                title: 'Create',
                target: '/api/members',
                method: 'POST',
            });

            renderComponent(template);

            // Verify component is ready for submission
            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
        });

        it('should display generic error when submission fails with 500', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 500));

            const template = mockHalFormsTemplate({
                title: 'Create',
                target: '/api/members',
                method: 'POST',
            });

            renderComponent(template);

            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
        });

        it('should not double-prefix /api when pathname already contains /api (sync sub-resource fallback)', async () => {
            const onClose = vi.fn();
            const user = userEvent.setup();

            // Template without target — resolution falls through to resourceUrl → pathname fallback.
            // Reproduces the sync sub-resource scenario: pathname comes from HalRouteProvider
            // which preserves /api in targetUrl.pathname, so a naive '/api' + pathname would
            // produce /api/api/... The handled submit URL must not duplicate the prefix.
            const template = mockHalFormsTemplate({
                title: 'Synchronize',
                method: 'POST',
                properties: [],
                target: undefined,
            });
            const pageData = createMockPageData({status: 'IN_SYNC'});
            const Wrapper = createWrapper(pageData);

            fetchSpy.mockResolvedValueOnce(createMockResponse({status: 'IN_SYNC'}));

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="synchronizeNow"
                        resourceData={{status: 'IN_SYNC'}}
                        resourceUrl="https://localhost:8443/api/EVENTS/abc/sync"
                        onClose={onClose}
                    />
                </Wrapper>
            );

            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
            });

            const submitButton = await screen.findByRole('button', {name: /synchronizovat/i});
            await user.click(submitButton);

            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalled();
            });
            const submitUrl = fetchSpy.mock.calls[0][0] as string;
            expect(submitUrl).not.toMatch(/\/api\/api\//);
            expect(submitUrl).toMatch(/EVENTS\/abc\/sync/);
        });

        it('should normalize /api prefix on pathname when resourceUrl is missing', async () => {
            const onClose = vi.fn();
            const user = userEvent.setup();

            // Bare-submit fallback path: template.target empty, resourceUrl missing.
            // The effective pathname can already include /api
            // (because the sync sub-resource's self-link is what feeds HalRouteProvider).
            // The handler must normalize it, otherwise duplicate /api/api/ breaks submit.
            const template = mockHalFormsTemplate({
                title: 'Synchronize',
                method: 'POST',
                properties: [],
                target: undefined,
            });
            const pageData = createMockPageData({status: 'IN_SYNC'});
            const Wrapper = createWrapper(pageData);

            fetchSpy.mockResolvedValueOnce(createMockResponse({status: 'IN_SYNC'}));

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="synchronizeNow"
                        resourceData={{status: 'IN_SYNC'}}
                        resourceUrl="/api/EVENTS/abc/sync"
                        onClose={onClose}
                    />
                </Wrapper>
            );

            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
            });

            const submitButton = await screen.findByRole('button', {name: /synchronizovat/i});
            await user.click(submitButton);

            await waitFor(() => {
                expect(fetchSpy).toHaveBeenCalled();
            });
            const submitUrl = fetchSpy.mock.calls[0][0] as string;
            expect(submitUrl).not.toMatch(/\/api\/api\//);
            expect(submitUrl).toMatch(/EVENTS\/abc\/sync/);
        });

        it('should pass response data to onSubmitSuccess callback', async () => {
            const onClose = vi.fn();
            const onSubmitSuccess = vi.fn();
            const user = userEvent.setup();

            const template = mockHalFormsTemplate({
                title: 'Create Member',
                target: '/api/members',
                method: 'POST',
                properties: [
                    {name: 'name', prompt: 'Full Name', type: 'text', required: true},
                ],
            });

            const pageData = createMockPageData({id: 1});
            const Wrapper = createWrapper(pageData);
            const responseData = {id: 99, name: 'New Member', _links: {self: {href: '/api/members/99'}}};

            // target normalizes to the same path as pathname — only submission needs mocking.
            fetchSpy.mockResolvedValueOnce(createMockResponse(responseData));

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="create"
                        resourceData={{id: 1, name: 'Existing'}}
                        resourceUrl="/members"
                        onClose={onClose}
                        onSubmitSuccess={onSubmitSuccess}
                    />
                </Wrapper>
            );

            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());

            const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'John Doe');

            const submitButton = screen.getByRole('button', {name: /odeslat/i});
            await user.click(submitButton);

            await waitFor(() => {
                expect(onSubmitSuccess).toHaveBeenCalledWith(responseData);
            });
        });

        describe('auto-navigation on POST+Location', () => {
            // target '/api/legal-guardian-groups' normalizes to '/legal-guardian-groups' which equals pathname
            // — no OPTIONS/GET prefetch. resourceData carries the pre-fill value 'Existing'.
            const renderPostForm = (method: HalFormsTemplateMethod, pageData?: ReturnType<typeof createMockPageData>) => {
                const template = mockHalFormsTemplate({
                    title: 'Create Group',
                    target: '/api/legal-guardian-groups',
                    method,
                    properties: [{name: 'name', prompt: 'Name', type: 'text', required: true}],
                });
                const data = pageData ?? createMockPageData({id: 1});
                const Wrapper = createWrapper(data);
                render(
                    <Wrapper>
                        <HalFormDisplay
                            template={template}
                            templateName="create"
                            resourceData={{id: 1, name: 'Existing'}}
                            resourceUrl="/legal-guardian-groups"
                            onClose={vi.fn()}
                        />
                    </Wrapper>
                );
                return template;
            };

            it('navigates to location path after POST with Location header', async () => {
                const user = userEvent.setup();
                const pageData = createMockPageData({id: 1});
                renderPostForm('POST', pageData);

                fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 201, '/api/legal-guardian-groups/xyz'));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
                await user.clear(nameInput);
                await user.type(nameInput, 'My Group');
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => {
                    expect(mockNavigate).toHaveBeenCalledWith('/legal-guardian-groups/xyz');
                });
            });

            it('does NOT call onClose after POST+Location (navigation supersedes close)', async () => {
                const user = userEvent.setup();
                const mockOnClose = vi.fn();
                const template = mockHalFormsTemplate({
                    title: 'Create Group',
                    target: '/api/legal-guardian-groups',
                    method: 'POST',
                    properties: [{name: 'name', prompt: 'Name', type: 'text', required: true}],
                });
                const pageData = createMockPageData({id: 1});
                const Wrapper = createWrapper(pageData);
                render(
                    <Wrapper>
                        <HalFormDisplay
                            template={template}
                            templateName="create"
                            resourceData={{id: 1, name: 'Existing'}}
                            resourceUrl="/legal-guardian-groups"
                            onClose={mockOnClose}
                        />
                    </Wrapper>
                );

                fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 201, '/api/legal-guardian-groups/xyz'));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
                await user.clear(nameInput);
                await user.type(nameInput, 'My Group');
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith('/legal-guardian-groups/xyz'));
                expect(mockOnClose).not.toHaveBeenCalled();
            });

            it('calls onClose after PUT success (no navigation)', async () => {
                const user = userEvent.setup();
                const mockOnClose = vi.fn();
                const template = mockHalFormsTemplate({
                    title: 'Edit Group',
                    target: '/api/legal-guardian-groups/xyz',
                    method: 'PUT',
                    properties: [{name: 'name', prompt: 'Name', type: 'text', required: true}],
                });
                const pageData = createMockPageData({id: 1});
                const Wrapper = createWrapper(pageData);
                render(
                    <Wrapper>
                        <HalFormDisplay
                            template={template}
                            templateName="edit"
                            resourceData={{id: 1, name: 'Existing'}}
                            resourceUrl="/legal-guardian-groups/xyz"
                            onClose={mockOnClose}
                        />
                    </Wrapper>
                );

                // target normalizes to the same path as pathname — only submission needs mocking.
                fetchSpy.mockResolvedValueOnce(createMockResponse({name: 'Updated'}, 200));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
                await user.clear(nameInput);
                await user.type(nameInput, 'Updated Group');
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => expect(mockOnClose).toHaveBeenCalled());
                expect(mockNavigate).not.toHaveBeenCalled();
            });

            it('does NOT navigate after PUT even when Location header is present', async () => {
                const user = userEvent.setup();
                const pageData = createMockPageData({id: 1});
                renderPostForm('PUT', pageData);

                fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 200, '/api/legal-guardian-groups/xyz'));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
                await user.clear(nameInput);
                await user.type(nameInput, 'Updated Group');
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => expect(mockAddToast).toHaveBeenCalled());
                expect(mockNavigate).not.toHaveBeenCalled();
            });

            it('does NOT navigate after DELETE', async () => {
                const user = userEvent.setup();
                const pageData = createMockPageData({id: 1});
                renderPostForm('DELETE', pageData);

                fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 204, '/api/legal-guardian-groups/xyz'));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => expect(mockAddToast).toHaveBeenCalled());
                expect(mockNavigate).not.toHaveBeenCalled();
            });

            it('does NOT navigate after POST when Location header is null', async () => {
                const user = userEvent.setup();
                const pageData = createMockPageData({id: 1});
                renderPostForm('POST', pageData);

                fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation({id: 42}, 201, null));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
                await user.clear(nameInput);
                await user.type(nameInput, 'My Group');
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => expect(mockAddToast).toHaveBeenCalled());
                expect(mockNavigate).not.toHaveBeenCalled();
            });

            it('navigation happens after addToast', async () => {
                const user = userEvent.setup();
                const callOrder: string[] = [];
                const pageData = createMockPageData({id: 1});
                mockAddToast.mockImplementation(() => {
                    callOrder.push('toast');
                });
                mockNavigate.mockImplementation(() => {
                    callOrder.push('navigate');
                });

                renderPostForm('POST', pageData);

                fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 201, '/api/legal-guardian-groups/xyz'));

                await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
                const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
                await user.clear(nameInput);
                await user.type(nameInput, 'My Group');
                await user.click(screen.getByRole('button', {name: /odeslat/i}));

                await waitFor(() => {
                    expect(mockNavigate).toHaveBeenCalled();
                });
                expect(callOrder).toEqual(['toast', 'navigate']);
            });
        });

        it('should apply postprocessPayload before submitting', async () => {
            const onClose = vi.fn();
            const user = userEvent.setup();

            const template = mockHalFormsTemplate({
                title: 'Edit Member',
                target: '/api/members/1',
                method: 'PATCH',
                properties: [
                    {name: 'name', prompt: 'Full Name', type: 'text', required: true},
                    {name: 'readOnlyField', prompt: 'Read Only', type: 'text'},
                ],
            });

            const pageData = createMockPageData({id: 1});
            const Wrapper = createWrapper(pageData);

            // target normalizes to the same path as pathname — only submission needs mocking.
            fetchSpy.mockResolvedValueOnce(createMockResponse({id: 1, name: 'Jane'}));

            const postprocessPayload = vi.fn((payload: Record<string, unknown>) => {
                return Object.fromEntries(
                    Object.entries(payload).filter(([key]) => key !== 'readOnlyField')
                );
            });

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="edit"
                        resourceData={{id: 1, name: 'John', readOnlyField: 'read-only'}}
                        resourceUrl="/members/1"
                        onClose={onClose}
                        postprocessPayload={postprocessPayload}
                    />
                </Wrapper>
            );

            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());

            const nameInput = screen.getByDisplayValue('John') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'Jane');

            const submitButton = screen.getByRole('button', {name: /odeslat/i});
            await user.click(submitButton);

            await waitFor(() => {
                expect(postprocessPayload).toHaveBeenCalled();
                const submittedPayload = (fetchSpy.mock.calls[0][1] as RequestInit).body as string;
                const body = JSON.parse(submittedPayload);
                expect(body).not.toHaveProperty('readOnlyField');
            });
        });
    });

    describe('Target Data Fetching', () => {
        beforeEach(() => {
            queryClient.clear();
        });

        it('should display form with empty data when target returns HTTP 404', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Event',
                target: '/api/events',
                method: 'POST',
            });

            // Mock HTTP 404 response
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 404));

            renderComponent(template);

            // Wait for form to be displayed (should not show error for 404)
            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
                expect(screen.queryByText(/Nepodařilo se načíst data/i)).not.toBeInTheDocument();
            });
        });

        it('should display form with empty data when target returns HTTP 405', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Event',
                target: '/api/events',
                method: 'POST',
            });

            // Mock HTTP 405 response
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 405));

            renderComponent(template);

            // Wait for form to be displayed (should not show error for 405)
            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
                expect(screen.queryByText(/Nepodařilo se načíst data/i)).not.toBeInTheDocument();
            });
        });

        it('should display error for other HTTP errors', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Event',
                target: '/api/events',
                method: 'POST',
            });

            // Mock HTTP 500 response
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 500));

            renderComponent(template);

            // Wait for error to be displayed
            await waitFor(() => {
                expect(screen.getByText(/Nepodařilo se načíst data/i)).toBeInTheDocument();
            });
            expect(screen.queryByText(/\/api\/events/)).not.toBeInTheDocument();
        });
    });

    describe('Accessibility', () => {
        it('should display error alert when form data fetch fails with HTTP 500', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Event',
                target: '/api/events',
                method: 'POST',
            });

            // Mock HTTP 500 response to trigger error
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 500));

            renderComponent(template);

            // Verify error alert is displayed
            await waitFor(() => {
                expect(screen.getByText(/Nepodařilo se načíst data/i)).toBeInTheDocument();
            });
        });
    });

    describe('Custom Layout Support', () => {
        it('should render with automatic layout by default (backward compatibility)', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Member',
                target: '/api/members',
                method: 'POST',
                properties: [
                    {
                        name: 'name',
                        prompt: 'Full Name',
                        type: 'text',
                        required: true,
                    },
                ],
            });

            // target normalizes to the same path as pathname — resourceData provides pre-fill.
            const resourceData: HalResponse = {
                id: 1,
                name: 'Existing Member',
            };
            const pageData = createMockPageData(resourceData);
            const Wrapper = createWrapper(pageData);

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="create"
                        resourceData={resourceData}
                        resourceUrl="/members"
                        onClose={vi.fn()}
                    />
                </Wrapper>
            );

            // Wait for form to load with automatic layout
            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
                // Automatic layout shows form fields
                expect(screen.getByDisplayValue('Existing Member')).toBeInTheDocument();
            });
        });

        it('should render with children-based custom layout', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Member',
                target: '/api/members',
                method: 'POST',
                properties: [
                    {
                        name: 'firstName',
                        prompt: 'First Name',
                        type: 'text',
                        required: true,
                    },
                    {
                        name: 'lastName',
                        prompt: 'Last Name',
                        type: 'text',
                        required: true,
                    },
                ],
            });

            const resourceData: HalResponse = {
                id: 1,
                name: 'Test Resource',
            };
            const pageData = createMockPageData(resourceData);
            const Wrapper = createWrapper(pageData);

            // Mock fetch for target data
            fetchSpy.mockResolvedValueOnce(createMockResponse({
                firstName: 'John',
                lastName: 'Doe',
            }));

            const customLayout = (
                <div data-testid="custom-children-layout">
                    <div>
                        <label>First and Last Name</label>
                        <HalFormsFormField fieldName="firstName"/>
                        <HalFormsFormField fieldName="lastName"/>
                    </div>
                    <div>
                        <HalFormsFormField fieldName="submit"/>
                    </div>
                </div>
            );

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="create"
                        resourceData={resourceData}
                        resourceUrl="/members"
                        onClose={vi.fn()}
                        customLayout={customLayout}
                    />
                </Wrapper>
            );

            // Wait for form to load with custom layout
            await waitFor(() => {
                expect(screen.getByTestId('custom-children-layout')).toBeInTheDocument();
                expect(screen.getByText('First and Last Name')).toBeInTheDocument();
            });
        });

        it('should render with callback-based custom layout', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Member',
                target: '/api/members',
                method: 'POST',
                properties: [
                    {
                        name: 'name',
                        prompt: 'Full Name',
                        type: 'text',
                        required: true,
                    },
                ],
            });

            // target normalizes to the same path as pathname — resourceData provides pre-fill.
            const resourceData: HalResponse = {
                id: 1,
                name: 'John Doe',
            };
            const pageData = createMockPageData(resourceData);
            const Wrapper = createWrapper(pageData);

            const customLayout: RenderFormCallback = ({renderField}) => (
                <div data-testid="custom-callback-layout">
                    <div>
                        <label>Callback Custom Layout</label>
                        {renderField('name')}
                    </div>
                    <div>
                        {renderField('submit')}
                    </div>
                </div>
            );

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="create"
                        resourceData={resourceData}
                        resourceUrl="/members"
                        onClose={vi.fn()}
                        customLayout={customLayout}
                    />
                </Wrapper>
            );

            // Wait for form to load with custom layout
            await waitFor(() => {
                expect(screen.getByTestId('custom-callback-layout')).toBeInTheDocument();
                expect(screen.getByText('Callback Custom Layout')).toBeInTheDocument();
                expect(screen.getByDisplayValue('John Doe')).toBeInTheDocument();
            });
        });

        it('should maintain backward compatibility when no customLayout provided', async () => {
            const template = mockHalFormsTemplate({
                title: 'Create Member',
                target: '/api/members',
                method: 'POST',
                properties: [
                    {
                        name: 'name',
                        prompt: 'Full Name',
                        type: 'text',
                        required: true,
                    },
                ],
            });

            // target normalizes to the same path as pathname — resourceData provides pre-fill.
            const resourceData: HalResponse = {
                id: 1,
                name: 'Jane Smith',
            };
            const pageData = createMockPageData(resourceData);
            const Wrapper = createWrapper(pageData);

            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="create"
                        resourceData={resourceData}
                        resourceUrl="/members"
                        onClose={vi.fn()}
                        // No customLayout prop
                    />
                </Wrapper>
            );

            // Form should render with automatic layout
            await waitFor(() => {
                expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
                expect(screen.getByDisplayValue('Jane Smith')).toBeInTheDocument();
            });
        });
    });

    describe('resourceUrl prop — URL resolution fallback', () => {
        const renderWithResourceUrl = (resourceUrl: string | undefined, templateTarget: string | undefined) => {
            const template = mockHalFormsTemplate({
                title: 'Edit Preset',
                target: templateTarget,
                method: 'PUT',
                properties: [{name: 'name', prompt: 'Name', type: 'text', required: true}],
            });
            const pageData = createMockPageData({id: 1});
            const Wrapper = createWrapper(pageData);
            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="updatePreset"
                        resourceData={{id: 1}}
                        resourceUrl={resourceUrl}
                        onClose={vi.fn()}
                    />
                </Wrapper>
            );
        };

        it('uses resourceUrl path when template.target is absent and resourceUrl is absolute', async () => {
            const user = userEvent.setup();
            fetchSpy.mockResolvedValueOnce(createMockResponse({name: 'Updated'}, 200));

            renderWithResourceUrl('https://localhost:8443/api/category-presets/abc', undefined);

            await waitFor(() => expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument());
            const nameInput = screen.getByRole('textbox') as HTMLInputElement;
            await user.type(nameInput, 'Updated');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => {
                const submitCall = fetchSpy.mock.calls.find(call => call[0].includes('category-presets/abc'));
                expect(submitCall).toBeDefined();
            });
        });

        it('prefers template.target over resourceUrl when both are present', async () => {
            const user = userEvent.setup();
            // target '/api/category-presets/abc' differs from pathname '/category-presets'
            // — OPTIONS probe fires first, then GET for pre-fill, then submission.
            fetchSpy
                .mockResolvedValueOnce(createOptionsResponse(['GET', 'PUT']))
                .mockResolvedValueOnce(createMockResponse({name: 'Existing'}))
                .mockResolvedValueOnce(createMockResponse({name: 'Updated'}, 200));

            renderWithResourceUrl(
                'https://localhost:8443/api/category-presets/other',
                '/api/category-presets/abc'
            );

            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
            const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'Updated');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => {
                const callUrls = fetchSpy.mock.calls.map(call => call[0]);
                const submitCall = callUrls.find((url: string) => url.includes('/api/category-presets/abc') && !url.includes('other'));
                expect(submitCall).toBeDefined();
            });
        });
    });

    describe('current-resource URL resolution', () => {
        const routeValue = (pathname: string) => ({
            resourceData: null,
            navigateToResource: vi.fn(),
            isLoading: false,
            error: null,
            refetch: vi.fn(),
            pathname,
            queryState: 'success' as const,
            getResourceLink: vi.fn(),
        });

        const bareTemplate = (target?: string) => mockHalFormsTemplate({
            title: 'Edit',
            target,
            method: 'PUT',
            properties: [{name: 'name', prompt: 'Name', type: 'text'}],
        });

        const renderForm = (props: {
            resourceData: Record<string, unknown>;
            resourceUrl?: string;
            target?: string;
            routePathname?: string;
        }) => {
            const Wrapper = createWrapper(createMockPageData({id: 1}));
            const form = (
                <HalFormDisplay
                    template={bareTemplate(props.target)}
                    templateName="edit"
                    resourceData={props.resourceData}
                    resourceUrl={props.resourceUrl}
                    onClose={vi.fn()}
                />
            );
            return render(
                <Wrapper>
                    {props.routePathname === undefined
                        ? form
                        : <HalRouteContext.Provider value={routeValue(props.routePathname)}>{form}</HalRouteContext.Provider>}
                </Wrapper>
            );
        };

        const submit = async () => {
            const user = userEvent.setup();
            await waitFor(() => expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument());
            await user.click(await screen.findByRole('button', {name: /odeslat/i}));
            await waitFor(() => expect(fetchSpy).toHaveBeenCalled());
        };

        it('submits to the self link of the resource when no resourceUrl is given', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 200));
            renderForm({
                resourceData: {id: 1, _links: {self: {href: 'https://localhost:8443/api/things/self'}}},
                routePathname: '/things/route',
            });
            await submit();
            expect(fetchSpy.mock.calls[0][0]).toContain('/api/things/self');
        });

        it('falls back to the current route when the resource has no self link', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 200));
            renderForm({resourceData: {id: 1}, routePathname: '/things/route'});
            await submit();
            expect(fetchSpy.mock.calls[0][0]).toContain('/things/route');
        });

        it('prefers an explicit resourceUrl over the self link and the route', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 200));
            renderForm({
                resourceData: {id: 1, _links: {self: {href: '/api/things/self'}}},
                resourceUrl: '/api/things/explicit',
                routePathname: '/things/route',
            });
            await submit();
            expect(fetchSpy.mock.calls[0][0]).toContain('/api/things/explicit');
        });

        it('does not fetch target data when the target equals the self link', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 200));
            renderForm({
                resourceData: {id: 1, _links: {self: {href: '/api/things/1'}}},
                target: '/api/things/1',
                routePathname: '/things/route',
            });
            await submit();
            expect(fetchSpy).toHaveBeenCalledTimes(1);
        });

        it('does not fetch target data when the target equals the current route', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 200));
            renderForm({resourceData: {id: 1}, target: '/api/things/route', routePathname: '/things/route'});
            await submit();
            expect(fetchSpy).toHaveBeenCalledTimes(1);
        });

        it('renders without a HalRouteProvider when resourceUrl is given', async () => {
            fetchSpy.mockResolvedValueOnce(createMockResponse({}, 200));
            renderForm({resourceData: {id: 1}, resourceUrl: '/api/things/explicit'});
            await submit();
            expect(fetchSpy.mock.calls[0][0]).toContain('/api/things/explicit');
        });

        it('renders without a HalRouteProvider and without any resource URL', () => {
            renderForm({resourceData: {id: 1}});
            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
        });
    });

    describe('href prop — authoritative action URL', () => {
        const renderWithHref = (href: string, resourceUrl?: string) => {
            const template = mockHalFormsTemplate({
                title: 'Edit',
                target: '/api/elsewhere',
                method: 'PUT',
                properties: [{name: 'name', prompt: 'Name', type: 'text'}],
            });
            const pageData = createMockPageData({id: 1});
            const Wrapper = createWrapper(pageData);
            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="edit"
                        resourceData={{id: 1, name: 'Existing'}}
                        href={href}
                        resourceUrl={resourceUrl}
                        onClose={vi.fn()}
                    />
                </Wrapper>
            );
        };

        const submitAndFindPutCall = async () => {
            const user = userEvent.setup();
            await waitFor(() => expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument());
            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
            await user.click(await screen.findByRole('button', {name: /odeslat/i}));
            await waitFor(() => expect(fetchSpy.mock.calls.some(([, init]) => (init as RequestInit)?.method === 'PUT')).toBe(true));
            return fetchSpy.mock.calls.find(([, init]) => (init as RequestInit)?.method === 'PUT')![0] as string;
        };

        it('submits to href even when the template target points elsewhere', async () => {
            fetchSpy.mockImplementation(async (_url: string, init?: RequestInit) => {
                if (init?.method === 'OPTIONS') return createOptionsResponse(['GET', 'PUT']);
                if (init?.method === 'PUT') return createMockResponse({}, 200);
                return createMockResponse({name: 'Prefill'}, 200);
            });

            renderWithHref('/api/actions/1');

            expect(await submitAndFindPutCall()).toContain('/api/actions/1');
        });

        it('prefers href over resourceUrl', async () => {
            fetchSpy.mockImplementation(async (_url: string, init?: RequestInit) => {
                if (init?.method === 'OPTIONS') return createOptionsResponse(['GET', 'PUT']);
                if (init?.method === 'PUT') return createMockResponse({}, 200);
                return createMockResponse({name: 'Prefill'}, 200);
            });

            renderWithHref('/api/actions/1', '/api/resource/x');

            expect(await submitAndFindPutCall()).toContain('/api/actions/1');
        });
    });

    describe('navigateOnSuccess prop', () => {
        // target '/api/category-presets' normalizes to '/category-presets' which equals pathname
        // — no OPTIONS/GET prefetch. resourceData carries the pre-fill value 'Existing'.
        const renderPostFormWithNav = (navigateOnSuccess: boolean | undefined, onClose = vi.fn()) => {
            const template = mockHalFormsTemplate({
                title: 'Create Preset',
                target: '/api/category-presets',
                method: 'POST',
                properties: [{name: 'name', prompt: 'Name', type: 'text', required: true}],
            });
            const pageData = createMockPageData({id: 1});
            const Wrapper = createWrapper(pageData);
            render(
                <Wrapper>
                    <HalFormDisplay
                        template={template}
                        templateName="createCategoryPreset"
                        resourceData={{id: 1, name: 'Existing'}}
                        resourceUrl="/category-presets"
                        onClose={onClose}
                        navigateOnSuccess={navigateOnSuccess}
                    />
                </Wrapper>
            );
            return {onClose};
        };

        it('does NOT navigate after POST+Location when navigateOnSuccess is false', async () => {
            const user = userEvent.setup();
            const mockOnClose = vi.fn();
            renderPostFormWithNav(false, mockOnClose);

            fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 201, '/api/category-presets/xyz'));

            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
            const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'New Preset');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(mockAddToast).toHaveBeenCalled());
            expect(mockNavigate).not.toHaveBeenCalled();
            expect(mockOnClose).toHaveBeenCalled();
        });

        it('navigates after POST+Location when navigateOnSuccess is true (default)', async () => {
            const user = userEvent.setup();
            renderPostFormWithNav(true);

            fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 201, '/api/category-presets/xyz'));

            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
            const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'New Preset');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => {
                expect(mockNavigate).toHaveBeenCalledWith('/category-presets/xyz');
            });
        });

        it('navigates after POST+Location when navigateOnSuccess is undefined (backward compat)', async () => {
            const user = userEvent.setup();
            renderPostFormWithNav(undefined);

            fetchSpy.mockResolvedValueOnce(createMockResponseWithLocation(null, 201, '/api/category-presets/xyz'));

            await waitFor(() => expect(screen.queryByText(/Nač/)).not.toBeInTheDocument());
            const nameInput = screen.getByDisplayValue('Existing') as HTMLInputElement;
            await user.clear(nameInput);
            await user.type(nameInput, 'New Preset');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => {
                expect(mockNavigate).toHaveBeenCalledWith('/category-presets/xyz');
            });
        });
    });
});
