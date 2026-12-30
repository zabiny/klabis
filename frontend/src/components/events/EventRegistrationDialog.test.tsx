import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {HalRouteProvider} from '../../contexts/HalRouteContext';
import {EventRegistrationDialog, type EventRegistrationDialogProps} from './EventRegistrationDialog.tsx';
import {createDelayedMockResponse, createMockResponse} from '../../__mocks__/mockFetch.ts';
import {authorizedFetch} from '../../api/authorizedFetch';
import {ApiError} from '../../api/apiError';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {type Mock, vi} from 'vitest';
import type {HalFormsTemplate} from '../../api/types';
import {labels} from '../../localization';
import {ToastContext} from '../../contexts/toastContext';

vi.mock('../../api/authorizedFetch', () => ({
    authorizedFetch: vi.fn(),
}));

const PREFILL_URL = '/api/events/evt-1/registrations/M001?newRegistration=true';
const EVENT_URL = '/api/events/evt-1';
const EDIT_URL = '/api/events/evt-1/registrations/member-1';

const CATEGORY_OPTIONS = {inline: [{value: 'cat-1', prompt: 'H21'}, {value: 'cat-2', prompt: 'D21'}]};

const eventData = (overrides: Record<string, unknown> = {}) => ({
    name: 'Jarní závod',
    eventDate: '2026-04-15',
    location: 'Brno - Bystrc',
    deadlines: ['2026-01-15', '2026-03-15'],
    transportMode: 'CLUB_BUS',
    sharedAccommodationEnabled: true,
    siUsage: 'REQUIRED',
    siRentalAllowed: false,
    _links: {self: {href: EVENT_URL}},
    ...overrides,
});

const newRegistrationTemplate = (): HalFormsTemplate => mockHalFormsTemplate({
    method: 'POST',
    target: '/api/events/evt-1/registrations/M001',
    title: 'Přihlásit se',
    properties: [
        {name: 'siCardNumber', prompt: 'SI čip', type: 'text', regex: '\\d{6,7}'},
        {name: 'wantsToRentSi', prompt: 'Chci si půjčit čip', type: 'Boolean'},
        {name: 'categoryId', prompt: 'Kategorie', type: 'text', required: true, options: CATEGORY_OPTIONS},
        {name: 'transportChoice', prompt: 'Společná doprava', type: 'Boolean'},
        {name: 'accommodationChoice', prompt: 'Společné ubytování', type: 'AccommodationChoice'},
    ],
});

const editRegistrationTemplate = (): HalFormsTemplate => mockHalFormsTemplate({
    method: 'PUT',
    target: EDIT_URL,
    title: 'Upravit přihlášku',
    properties: [
        {name: 'siCardNumber', prompt: 'SI čip', type: 'text', regex: '\\d{6,7}'},
        {name: 'wantsToRentSi', prompt: 'Chci si půjčit čip', type: 'Boolean'},
        {name: 'categoryId', prompt: 'Kategorie', type: 'text', options: CATEGORY_OPTIONS},
        {name: 'transportChoice', prompt: 'Společná doprava', type: 'Boolean'},
        {name: 'accommodationChoice', prompt: 'Společné ubytování', type: 'AccommodationChoice'},
    ],
});

const prefillData = (overrides: Record<string, unknown> = {}) => ({
    siCardNumber: '1234567',
    firstName: 'Jana',
    lastName: 'Nováková',
    transportChoice: 'NONE',
    accommodationChoice: 'NONE',
    _links: {self: {href: PREFILL_URL}, event: {href: EVENT_URL}},
    _templates: {registerForEvent: newRegistrationTemplate()},
    ...overrides,
});

const editInitialData = (overrides: Record<string, unknown> = {}) => ({
    siCardNumber: '7654321',
    firstName: 'Jana',
    lastName: 'Nováková',
    category: {id: 'cat-2', name: 'D21'},
    transportChoice: 'WANTS_TRANSPORT',
    accommodationChoice: 'NONE',
    _links: {self: {href: EDIT_URL}, event: {href: EVENT_URL}},
    _templates: {editRegistration: editRegistrationTemplate()},
    ...overrides,
});

const jsonOk = (data: unknown) => Promise.resolve(createMockResponse(data));
const writeOk = () => Promise.resolve(createMockResponse({}, 200));

type RouteHandler = (url: string, options?: RequestInit) => Promise<Response> | Response;

const mockRoutes = (handler: RouteHandler) => {
    vi.mocked(authorizedFetch as Mock).mockImplementation(handler as typeof authorizedFetch);
};

describe('EventRegistrationDialog', () => {
    let queryClient: QueryClient;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {queries: {retry: false, gcTime: 0}},
        });
        vi.mocked(authorizedFetch as Mock).mockReset();
    });

    const renderDialog = (props: Partial<EventRegistrationDialogProps> = {}) => {
        const defaultProps: EventRegistrationDialogProps = {
            registration: {href: PREFILL_URL},
            onClose: vi.fn(),
        };
        return render(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter>
                    <HalRouteProvider>
                        <EventRegistrationDialog {...defaultProps} {...props}/>
                    </HalRouteProvider>
                </MemoryRouter>
            </QueryClientProvider>,
        );
    };

    it('shows skeleton while the registration data is loading', () => {
        mockRoutes(() => createDelayedMockResponse(prefillData(), 200));
        renderDialog();

        expect(screen.getByTestId('event-registration-dialog-skeleton')).toBeInTheDocument();
    });

    it('renders new-registration form prefilled with SI chip from member profile', async () => {
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
        renderDialog();

        const siInput = await screen.findByLabelText(/SI čip/);
        expect(siInput).toHaveValue('1234567');
        expect(screen.getByText(labels.events.registrationModal.siChipHelperPrefilled)).toBeInTheDocument();
    });

    it('renders context strip with event name, date and location fetched from the event link', async () => {
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
        renderDialog();

        await screen.findByLabelText(/SI čip/);
        expect(screen.getByTestId('modal-context')).toHaveTextContent('Jarní závod');
        expect(screen.getByTestId('modal-context')).toHaveTextContent('15. 4. 2026');
        expect(screen.getByTestId('modal-context')).toHaveTextContent('Brno - Bystrc');
    });

    it('puts the member name into the header title in new mode', async () => {
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
        renderDialog();

        await screen.findByLabelText(/SI čip/);
        expect(screen.getByTestId('modal-title')).toHaveTextContent('Jana Nováková');
        expect(screen.queryByTestId('registration-member-chip')).not.toBeInTheDocument();
    });

    it('shows deadline chip with the currently relevant deadline', async () => {
        vi.useFakeTimers();
        vi.setSystemTime(new Date('2026-02-01'));
        try {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
            renderDialog();

            await vi.waitFor(() => {
                expect(screen.getByTestId('registration-deadline-chip')).toHaveTextContent('Přihlášky do 15. 3. 2026');
            });
        } finally {
            vi.useRealTimers();
        }
    });

    describe('registration deadline warning', () => {
        const withSystemTime = async (date: string, run: () => Promise<void>) => {
            vi.useFakeTimers();
            vi.setSystemTime(new Date(date));
            try {
                await run();
            } finally {
                vi.useRealTimers();
            }
        };

        it.each([
            ['new registration', PREFILL_URL, prefillData, undefined],
            ['edit', EDIT_URL, editInitialData, {registration: {href: EDIT_URL}}],
        ] as const)('warns on the %s form when all deadlines have passed', async (_name, url, data, options) => {
            await withSystemTime('2026-03-20', async () => {
                mockRoutes((u) => u === url ? jsonOk(data()) : jsonOk(eventData()));
                renderDialog(options);

                await vi.waitFor(() => {
                    expect(screen.getByText(labels.events.registrationModal.deadlinePassedWarning)).toBeInTheDocument();
                });
            });
        });

        it('does not warn while a deadline is still ahead', async () => {
            await withSystemTime('2026-02-01', async () => {
                mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
                renderDialog();

                await vi.waitFor(() => {
                    expect(screen.getByTestId('registration-deadline-chip')).toBeInTheDocument();
                });
                expect(screen.queryByText(labels.events.registrationModal.deadlinePassedWarning)).not.toBeInTheDocument();
            });
        });
    });

    it('edit mode shows member name in the header, prefilled SI chip and category', async () => {
        mockRoutes((url) => url === EDIT_URL ? jsonOk(editInitialData()) : jsonOk(eventData()));
        renderDialog({registration: {href: EDIT_URL}});

        const siInput = await screen.findByLabelText(/SI čip/);
        expect(siInput).toHaveValue('7654321');
        expect(screen.getByTestId('modal-title')).toHaveTextContent('Jana Nováková');
        expect(screen.getByLabelText(/Kategorie/)).toHaveValue('cat-2');
        expect(screen.queryByTestId('modal-footer-note')).not.toBeInTheDocument();
        expect(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit})).toBeInTheDocument();
    });

    it('resets the form when the registration link switches to another registration', async () => {
        const EDIT_URL_2 = '/api/events/evt-1/registrations/member-2';
        mockRoutes((url) => {
            if (url === EDIT_URL) return jsonOk(editInitialData());
            if (url === EDIT_URL_2) {
                return jsonOk(editInitialData({
                    siCardNumber: '1112223',
                    category: {id: 'cat-1', name: 'H21'},
                    lastName: 'Skládaná',
                    _links: {self: {href: EDIT_URL_2}, event: {href: EVENT_URL}},
                }));
            }
            return jsonOk(eventData());
        });
        const view = renderDialog({registration: {href: EDIT_URL}});

        await screen.findByLabelText(/SI čip/);
        expect(screen.getByLabelText(/SI čip/)).toHaveValue('7654321');

        view.rerender(
            <QueryClientProvider client={queryClient}>
                <MemoryRouter>
                    <HalRouteProvider>
                        <EventRegistrationDialog registration={{href: EDIT_URL_2}} onClose={vi.fn()}/>
                    </HalRouteProvider>
                </MemoryRouter>
            </QueryClientProvider>,
        );

        await screen.findByLabelText(/SI čip/);
        expect(screen.getByLabelText(/SI čip/)).toHaveValue('1112223');
        expect(screen.getByLabelText(/Kategorie/)).toHaveValue('cat-1');
        expect(screen.getByTestId('modal-title')).toHaveTextContent('Jana Skládaná');
    });

    it('renders category select and shared-service checkboxes only when template has the properties', async () => {
        const siOnlyTemplate = mockHalFormsTemplate({
            method: 'POST',
            target: '/api/events/evt-1/registrations/M001',
            title: 'Přihlásit se',
            properties: [{name: 'siCardNumber', prompt: 'SI čip', type: 'text', required: true}],
        });
        mockRoutes((url) => url === PREFILL_URL
            ? jsonOk(prefillData({_templates: {registerForEvent: siOnlyTemplate}}))
            : jsonOk(eventData()));
        renderDialog();

        await screen.findByLabelText(/SI čip/);
        expect(screen.queryByLabelText(/Kategorie/)).not.toBeInTheDocument();
        expect(screen.queryByRole('checkbox', {name: labels.fields.transportChoice})).not.toBeInTheDocument();
        expect(screen.queryByRole('checkbox', {name: labels.fields.accommodationChoice})).not.toBeInTheDocument();
    });

    it('hides shared-service checkboxes the event does not offer even when the template has the properties', async () => {
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData({
            transportMode: 'NONE',
            sharedAccommodationEnabled: false,
        })));
        renderDialog();

        await screen.findByLabelText(/SI čip/);
        expect(screen.queryByRole('checkbox', {name: labels.fields.transportChoice})).not.toBeInTheDocument();
        expect(screen.queryByRole('checkbox', {name: labels.fields.accommodationChoice})).not.toBeInTheDocument();
    });

    describe('transport seat hint', () => {
        it.each([
            [{freePlaces: 3, status: 'PLACE'}, 'Volná místa: 3'],
            [{freePlaces: 1, status: 'PLACE'}, 'Volné místo: 1'],
            [{freePlaces: 0, status: 'SUBSTITUTE'}, 'Kapacita je naplněna, budete náhradník'],
            [{freePlaces: 0, status: 'NONE'}, 'již není kapacita pro dopravu'],
        ])('shows %j under the tick box and keeps it enabled', async (transportHint, text) => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData({transportHint})) : jsonOk(eventData()));
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            expect(screen.getByTestId('transport-hint')).toHaveTextContent(text);
            expect(screen.getByRole('checkbox', {name: labels.fields.transportChoice})).toBeEnabled();
        });

        it('shows the hint in the edit dialog', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(editInitialData({transportChoice: 'NONE', transportHint: {freePlaces: 2, status: 'PLACE'}}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await screen.findByLabelText(/SI čip/);
            expect(screen.getByTestId('transport-hint')).toHaveTextContent('Volná místa: 2');
        });

        it('shows no hint when transportHint is absent', async () => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByTestId('transport-hint')).not.toBeInTheDocument();
        });
    });

    describe('accommodation bed hint', () => {
        it.each([
            [{freePlaces: 3, status: 'PLACE'}, 'Zbývá 3 lůžka'],
            [{freePlaces: 1, status: 'PLACE'}, 'Zbývá 1 lůžko'],
            [{freePlaces: 12, status: 'PLACE'}, 'Zbývá 12 lůžek'],
            [{freePlaces: 0, status: 'SUBSTITUTE'}, 'Kapacita je plná, budete náhradník'],
            [{freePlaces: 0, status: 'NONE'}, 'Již není kapacita pro ubytování'],
        ])('shows %j under the tick box and keeps it enabled', async (accommodationHint, text) => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData({accommodationHint})) : jsonOk(eventData()));
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            expect(screen.getByTestId('accommodation-hint')).toHaveTextContent(text);
            expect(screen.getByRole('checkbox', {name: labels.fields.accommodationChoice})).toBeEnabled();
        });

        it('shows the hint in the edit dialog', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(editInitialData({accommodationChoice: 'NONE', accommodationHint: {freePlaces: 2, status: 'PLACE'}}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await screen.findByLabelText(/SI čip/);
            expect(screen.getByTestId('accommodation-hint')).toHaveTextContent('Zbývá 2 lůžka');
        });

        it('shows no hint when accommodationHint is absent', async () => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByTestId('accommodation-hint')).not.toBeInTheDocument();
        });
    });

    it('hides only the shared-service checkbox whose offer is disabled', async () => {
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData({
            sharedAccommodationEnabled: false,
        })));
        renderDialog();

        await screen.findByLabelText(/SI čip/);
        expect(screen.getByRole('checkbox', {name: labels.fields.transportChoice})).toBeInTheDocument();
        expect(screen.queryByRole('checkbox', {name: labels.fields.accommodationChoice})).not.toBeInTheDocument();
    });

    it('omits shared-service fields from the POST body when the event offers neither service', async () => {
        const user = userEvent.setup();
        mockRoutes((url, options) => {
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData({transportMode: 'NONE', sharedAccommodationEnabled: false}));
            if (url === PREFILL_URL) return jsonOk(prefillData());
            return jsonOk({});
        });
        renderDialog();

        await screen.findByLabelText(/SI čip/);
        await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        await waitFor(() => {
            const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                (options as RequestInit | undefined)?.method === 'POST');
            expect(postCall).toBeDefined();
            expect(JSON.parse((postCall?.[1] as RequestInit).body as string)).toEqual({
                siCardNumber: '1234567',
                categoryId: 'cat-1',
            });
        });
    });

    it('edit mode omits hidden shared-service fields from the PUT body', async () => {
        const user = userEvent.setup();
        mockRoutes((url, options) => {
            if (options?.method) return writeOk();
            if (url === EDIT_URL) return jsonOk(editInitialData());
            if (url === EVENT_URL) return jsonOk(eventData({transportMode: 'NONE', sharedAccommodationEnabled: false}));
            return jsonOk({});
        });
        renderDialog({registration: {href: EDIT_URL}});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        await waitFor(() => {
            const putCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                (options as RequestInit | undefined)?.method === 'PUT');
            expect(putCall).toBeDefined();
            expect(JSON.parse((putCall?.[1] as RequestInit).body as string)).toEqual({
                siCardNumber: '7654321',
                categoryId: 'cat-2',
            });
        });
    });

    it('shows validation error and skips submit when SI chip is empty', async () => {
        const user = userEvent.setup();
        const onChanged = vi.fn();
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData({siCardNumber: ''})) : jsonOk(eventData()));
        renderDialog({onChanged});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        expect(await screen.findByText(labels.events.registrationModal.siChipRequired)).toBeInTheDocument();
        expect(authorizedFetch).not.toHaveBeenCalledWith(
            expect.anything(),
            expect.objectContaining({method: 'POST'}),
            expect.anything(),
        );
        expect(onChanged).not.toHaveBeenCalled();
    });

    it('shows validation error when SI chip does not match the template regex', async () => {
        const user = userEvent.setup();
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData({siCardNumber: ''})) : jsonOk(eventData()));
        renderDialog();

        const siInput = await screen.findByLabelText(/SI čip/);
        await user.type(siInput, 'abc');
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        expect(await screen.findByText(labels.events.registrationModal.siChipInvalidFormat)).toBeInTheDocument();
    });

    it('submits POST with only template-present fields to the normalized registerForEvent target', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        const onChanged = vi.fn();
        mockRoutes((url, options) => {
            if (options?.method === 'POST') return writeOk();
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === PREFILL_URL) return jsonOk(prefillData());
            return jsonOk({});
        });
        renderDialog({onClose, onChanged});

        const siInput = await screen.findByLabelText(/SI čip/);
        await user.clear(siInput);
        await user.type(siInput, '1234567');
        await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
        await user.click(screen.getByRole('checkbox', {name: labels.fields.transportChoice}));
        await user.click(screen.getByRole('checkbox', {name: labels.fields.accommodationChoice}));
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        await waitFor(() => {
            expect(onClose).toHaveBeenCalled();
        });
        expect(onChanged).toHaveBeenCalled();

        const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
            (options as RequestInit | undefined)?.method === 'POST');
        expect(postCall?.[0]).toBe('/api/events/evt-1/registrations/M001');
        expect(JSON.parse((postCall?.[1] as RequestInit).body as string)).toEqual({
            siCardNumber: '1234567',
            categoryId: 'cat-1',
            transportChoice: 'WANTS_TRANSPORT',
            accommodationChoice: 'WANTS_ACCOMMODATION',
        });
    });

    it('announces the saved registration when the dialog is closed while the request runs', async () => {
        const user = userEvent.setup();
        const addToast = vi.fn();
        const onClose = vi.fn();
        const onChanged = vi.fn();
        let finishRequest: (response: Response) => void = () => undefined;
        mockRoutes((url, options) => {
            if (options?.method) return new Promise<Response>(resolve => finishRequest = resolve);
            return url === EDIT_URL ? jsonOk(editInitialData()) : jsonOk(eventData());
        });
        const view = render(
            <QueryClientProvider client={queryClient}>
                <ToastContext.Provider value={{toasts: [], addToast, removeToast: vi.fn()}}>
                    <MemoryRouter>
                        <HalRouteProvider>
                            <EventRegistrationDialog registration={{href: EDIT_URL}} onClose={onClose} onChanged={onChanged}/>
                        </HalRouteProvider>
                    </MemoryRouter>
                </ToastContext.Provider>
            </QueryClientProvider>,
        );

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));
        view.unmount();
        finishRequest(createMockResponse({}, 200));

        await waitFor(() => expect(onChanged).toHaveBeenCalled());
        expect(addToast).toHaveBeenCalledWith(expect.any(String), 'success');
        expect(onClose).not.toHaveBeenCalled();
    });

    describe('unregistering from edit mode', () => {
        const unregisterTemplate = () => mockHalFormsTemplate({
            method: 'DELETE',
            target: EDIT_URL,
            title: 'Odhlásit se z akce',
            properties: [],
        });
        const routesWith = (templates: Record<string, unknown>) => mockRoutes((url, options) => {
            if (options?.method) return writeOk();
            if (url === EDIT_URL) return jsonOk(editInitialData({_templates: templates}));
            if (url === EVENT_URL) return jsonOk(eventData());
            return jsonOk({});
        });
        const hasDelete = () => vi.mocked(authorizedFetch).mock.calls.some(([, options]) =>
            (options as RequestInit | undefined)?.method === 'DELETE');

        it('shows the unregister button when the registration has unregisterFromEvent', async () => {
            routesWith({editRegistration: editRegistrationTemplate(), unregisterFromEvent: unregisterTemplate()});
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByRole('button', {name: labels.buttons.unregister})).toBeInTheDocument();
        });

        it('hides the unregister button without the template', async () => {
            routesWith({editRegistration: editRegistrationTemplate()});
            renderDialog({registration: {href: EDIT_URL}});

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByRole('button', {name: labels.buttons.unregister})).not.toBeInTheDocument();
        });

        it('confirming sends DELETE, closes the dialog and calls onChanged', async () => {
            const user = userEvent.setup();
            const onClose = vi.fn();
            const onChanged = vi.fn();
            routesWith({editRegistration: editRegistrationTemplate(), unregisterFromEvent: unregisterTemplate()});
            renderDialog({registration: {href: EDIT_URL}, onClose, onChanged});

            await user.click(await screen.findByRole('button', {name: labels.buttons.unregister}));
            expect(screen.queryByLabelText(/SI čip/)).not.toBeInTheDocument();
            await user.click(await screen.findByRole('button', {name: labels.confirmLabels.unregisterFromEvent}));

            await waitFor(() => expect(onChanged).toHaveBeenCalled());
            expect(hasDelete()).toBe(true);
            expect(onClose).toHaveBeenCalled();
        });

        it('offers unregistering of another member and sends DELETE to the template target', async () => {
            const user = userEvent.setup();
            const onChanged = vi.fn();
            const otherMemberUrl = '/api/events/evt-1/registrations/member-2';
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                if (url === otherMemberUrl) {
                    return jsonOk(editInitialData({
                        _links: {self: {href: otherMemberUrl}, event: {href: EVENT_URL}},
                        _templates: {
                            editRegistration: {...editRegistrationTemplate(), target: otherMemberUrl},
                            unregisterFromEvent: {...unregisterTemplate(), target: otherMemberUrl},
                        },
                    }));
                }
                if (url === EVENT_URL) return jsonOk(eventData());
                return jsonOk({});
            });
            renderDialog({registration: {href: otherMemberUrl}, onChanged});

            await user.click(await screen.findByRole('button', {name: labels.buttons.unregister}));
            await user.click(await screen.findByRole('button', {name: labels.confirmLabels.unregisterFromEvent}));

            await waitFor(() => expect(onChanged).toHaveBeenCalled());
            const deleteCalls = vi.mocked(authorizedFetch).mock.calls.filter(([, options]) =>
                (options as RequestInit | undefined)?.method === 'DELETE');
            expect(deleteCalls).toHaveLength(1);
            expect(deleteCalls[0][0]).toBe('/api/events/evt-1/registrations/member-2');
        });

        describe('reason for unregistering', () => {
            const reasonProperty = (required: boolean) => ({
                name: 'reason', prompt: 'Důvod', type: 'textarea', required, maxLength: 500,
            });
            const withReason = (required: boolean) => ({
                ...unregisterTemplate(),
                properties: [reasonProperty(required)],
            });
            const deleteBody = () => {
                const call = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                    (options as RequestInit | undefined)?.method === 'DELETE');
                const body = (call?.[1] as RequestInit | undefined)?.body;
                return typeof body === 'string' ? JSON.parse(body) : undefined;
            };

            it('requires the reason when the template marks it required', async () => {
                const user = userEvent.setup();
                const onChanged = vi.fn();
                routesWith({editRegistration: editRegistrationTemplate(), unregisterFromEvent: withReason(true)});
                renderDialog({registration: {href: EDIT_URL}, onChanged});

                await user.click(await screen.findByRole('button', {name: labels.buttons.unregister}));
                const reason = await screen.findByLabelText(/Důvod/);
                await user.click(screen.getByRole('button', {name: labels.confirmLabels.unregisterFromEvent}));

                expect(hasDelete()).toBe(false);
                expect(onChanged).not.toHaveBeenCalled();

                await user.type(reason, 'Nemoc');
                await user.click(screen.getByRole('button', {name: labels.confirmLabels.unregisterFromEvent}));

                await waitFor(() => expect(onChanged).toHaveBeenCalled());
                expect(deleteBody()).toEqual({reason: 'Nemoc'});
            });

            it('shows no reason field to the member themself or a guardian, whose template does not require it', async () => {
                const user = userEvent.setup();
                const onChanged = vi.fn();
                routesWith({editRegistration: editRegistrationTemplate(), unregisterFromEvent: withReason(false)});
                renderDialog({registration: {href: EDIT_URL}, onChanged});

                await user.click(await screen.findByRole('button', {name: labels.buttons.unregister}));
                await screen.findByRole('button', {name: labels.confirmLabels.unregisterFromEvent});
                expect(screen.queryByLabelText(/Důvod/)).not.toBeInTheDocument();

                await user.click(screen.getByRole('button', {name: labels.confirmLabels.unregisterFromEvent}));

                await waitFor(() => expect(onChanged).toHaveBeenCalled());
                expect(deleteBody()?.reason).toBeUndefined();
            });
        });

        it('dismissing the confirmation sends nothing and does not call onChanged', async () => {
            const user = userEvent.setup();
            const onChanged = vi.fn();
            routesWith({editRegistration: editRegistrationTemplate(), unregisterFromEvent: unregisterTemplate()});
            renderDialog({registration: {href: EDIT_URL}, onChanged});

            await user.click(await screen.findByRole('button', {name: labels.buttons.unregister}));
            await user.click(await screen.findByRole('button', {name: labels.buttons.cancel}));

            expect(hasDelete()).toBe(false);
            expect(onChanged).not.toHaveBeenCalled();
        });
    });

    describe('excuse actions', () => {
        const excuseTemplate = () => mockHalFormsTemplate({
            method: 'PUT',
            target: `${EDIT_URL}/excuse`,
            title: 'Omluvit',
            properties: [{name: 'reason', type: 'textarea', required: true}],
        });
        const withdrawTemplate = () => mockHalFormsTemplate({
            method: 'DELETE',
            target: `${EDIT_URL}/excuse`,
            title: 'Zrušit omluvenku',
            properties: [],
        });
        const routesWith = (templates: Record<string, unknown>) => mockRoutes((url, options) => {
            if (options?.method) return writeOk();
            if (url === EDIT_URL) return jsonOk(editInitialData({registeredAt: '2026-03-10T10:00:00', _templates: templates}));
            if (url === EVENT_URL) return jsonOk(eventData());
            return jsonOk({});
        });
        const writeCalls = () => vi.mocked(authorizedFetch).mock.calls.filter(([, options]) =>
            (options as RequestInit | undefined)?.method);

        it.each([
            ['editable registration', {editRegistration: editRegistrationTemplate(), excuseRegistration: excuseTemplate()}],
            ['read-only registration', {excuseRegistration: excuseTemplate()}],
        ])('offers "Omluvit" on a %s when the template is present', async (_name, templates) => {
            routesWith(templates);
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByRole('button', {name: labels.templates.excuseRegistration})).toBeInTheDocument();
            expect(screen.queryByRole('button', {name: labels.templates.withdrawExcuse})).not.toBeInTheDocument();
        });

        it('offers neither action without the templates', async () => {
            routesWith({editRegistration: editRegistrationTemplate()});
            renderDialog({registration: {href: EDIT_URL}});

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByRole('button', {name: labels.templates.excuseRegistration})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: labels.templates.withdrawExcuse})).not.toBeInTheDocument();
        });

        it('requires the reason and submits it to the template target', async () => {
            const user = userEvent.setup();
            const onChanged = vi.fn();
            routesWith({editRegistration: editRegistrationTemplate(), excuseRegistration: excuseTemplate()});
            renderDialog({registration: {href: EDIT_URL}, onChanged});

            await user.click(await screen.findByRole('button', {name: labels.templates.excuseRegistration}));
            const reason = await screen.findByLabelText(/Důvod omluvy/);
            expect(reason).toBeRequired();

            await user.click(screen.getByRole('button', {name: labels.confirmLabels.excuseRegistration}));
            expect(await screen.findByText(labels.validation.requiredField)).toBeInTheDocument();
            expect(writeCalls()).toHaveLength(0);
            expect(onChanged).not.toHaveBeenCalled();

            await user.type(reason, 'Nemoc');
            await user.click(screen.getByRole('button', {name: labels.confirmLabels.excuseRegistration}));

            await waitFor(() => expect(onChanged).toHaveBeenCalled());
            expect(writeCalls()).toHaveLength(1);
            const [url, options] = writeCalls()[0];
            expect(url).toBe(`${EDIT_URL}/excuse`);
            expect((options as RequestInit).method).toBe('PUT');
            expect(JSON.parse((options as RequestInit).body as string)).toEqual({reason: 'Nemoc'});
        });

        it('withdraws the excuse with DELETE and reports the change', async () => {
            const user = userEvent.setup();
            const onChanged = vi.fn();
            routesWith({withdrawExcuse: withdrawTemplate()});
            renderDialog({registration: {href: EDIT_URL}, onChanged});

            await user.click(await screen.findByRole('button', {name: labels.templates.withdrawExcuse}));
            await user.click(await screen.findByRole('button', {name: labels.confirmLabels.withdrawExcuse}));

            await waitFor(() => expect(onChanged).toHaveBeenCalled());
            expect(writeCalls()).toHaveLength(1);
            expect((writeCalls()[0][1] as RequestInit).method).toBe('DELETE');
        });
    });

    describe('notes', () => {
        const noteProps = [
            {name: 'internalNote', prompt: 'Interní poznámka', type: 'textarea', maxLength: 255},
            {name: 'orisNote', prompt: 'Poznámka do ORIS', type: 'textarea', maxLength: 255},
        ];
        const withNotes = () => ({
            ...newRegistrationTemplate(),
            properties: [...newRegistrationTemplate().properties, ...noteProps],
        });

        it('shows both note fields, caps length at the template maxLength and submits their values', async () => {
            const user = userEvent.setup();
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                if (url === EVENT_URL) return jsonOk(eventData());
                if (url === PREFILL_URL) return jsonOk(prefillData({_templates: {registerForEvent: withNotes()}}));
                return jsonOk({});
            });
            renderDialog();

            const internal = await screen.findByLabelText(labels.fields.internalNote);
            const oris = screen.getByLabelText(labels.fields.orisNote);
            expect(internal).toHaveAttribute('maxlength', '255');
            await user.type(internal, 'moje poznámka');
            await user.type(oris, 'pro ORIS');
            expect(screen.getByText('13 / 255')).toBeInTheDocument();
            expect(screen.getByText('8 / 255')).toBeInTheDocument();
            await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

            await waitFor(() => {
                expect(vi.mocked(authorizedFetch).mock.calls.some(([, o]) => (o as RequestInit | undefined)?.method === 'POST')).toBe(true);
            });
            const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, o]) => (o as RequestInit | undefined)?.method === 'POST');
            expect(JSON.parse((postCall?.[1] as RequestInit).body as string)).toMatchObject({
                internalNote: 'moje poznámka',
                orisNote: 'pro ORIS',
            });
        });

        it('does not render note fields when the template does not offer them', async () => {
            mockRoutes((url) => url === EVENT_URL ? jsonOk(eventData()) : jsonOk(prefillData()));
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByLabelText(labels.fields.internalNote)).not.toBeInTheDocument();
            expect(screen.queryByLabelText(labels.fields.orisNote)).not.toBeInTheDocument();
        });

        describe('edit mode', () => {
            const editWithNotes = () => ({
                ...editRegistrationTemplate(),
                properties: [...editRegistrationTemplate().properties, ...noteProps],
            });

            const mockEdit = () => mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                if (url === EVENT_URL) return jsonOk(eventData());
                if (url === EDIT_URL) {
                    return jsonOk(editInitialData({
                        internalNote: 'stará interní',
                        orisNote: 'stará oris',
                        _templates: {editRegistration: editWithNotes()},
                    }));
                }
                return jsonOk({});
            });

            const putBody = () => {
                const putCall = vi.mocked(authorizedFetch).mock.calls.find(([, o]) =>
                    (o as RequestInit | undefined)?.method === 'PUT');
                return JSON.parse((putCall?.[1] as RequestInit).body as string);
            };

            it('prefills current notes and saves a changed note', async () => {
                const user = userEvent.setup();
                const onClose = vi.fn();
                mockEdit();
                renderDialog({registration: {href: EDIT_URL}, onClose});

                const internal = await screen.findByLabelText(labels.fields.internalNote);
                expect(internal).toHaveValue('stará interní');
                expect(screen.getByLabelText(labels.fields.orisNote)).toHaveValue('stará oris');

                await user.clear(internal);
                await user.type(internal, 'nová interní');
                await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

                await waitFor(() => expect(onClose).toHaveBeenCalled());
                expect(putBody()).toMatchObject({internalNote: 'nová interní', orisNote: 'stará oris'});
            });

            it('clearing a note does not resend the old value', async () => {
                const user = userEvent.setup();
                const onClose = vi.fn();
                mockEdit();
                renderDialog({registration: {href: EDIT_URL}, onClose});

                await user.clear(await screen.findByLabelText(labels.fields.orisNote));
                await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

                await waitFor(() => expect(onClose).toHaveBeenCalled());
                const body = putBody();
                expect(body.orisNote).not.toBe('stará oris');
                expect(body.orisNote ?? '').toBe('');
                expect(body.internalNote).toBe('stará interní');
            });
        });
    });

    it('edit mode prefills category, notes, SI rental and shared services from the existing registration', async () => {
        const SHARED_EDIT_URL = '/events/evt-1/registrations/member-1';
        const template = {
            ...editRegistrationTemplate(),
            target: SHARED_EDIT_URL,
            properties: [
                ...editRegistrationTemplate().properties,
                {name: 'internalNote', prompt: 'Interní poznámka', type: 'textarea', maxLength: 255},
                {name: 'orisNote', prompt: 'Poznámka do ORIS', type: 'textarea', maxLength: 255},
            ],
        };
        mockRoutes((url) => {
            if (url === EVENT_URL) return jsonOk(eventData({siRentalAllowed: true}));
            if (url === SHARED_EDIT_URL) {
                return jsonOk(editInitialData({
                    wantsToRentSi: true,
                    transportChoice: 'WANTS_TRANSPORT',
                    accommodationChoice: 'WANTS_ACCOMMODATION',
                    internalNote: 'interní',
                    orisNote: 'oris',
                    _templates: {editRegistration: template},
                }));
            }
            return jsonOk({});
        });
        renderDialog({registration: {href: SHARED_EDIT_URL}});

        expect(await screen.findByLabelText(labels.fields.internalNote)).toHaveValue('interní');
        expect(screen.getByLabelText(labels.fields.orisNote)).toHaveValue('oris');
        expect(screen.getByLabelText(/Kategorie/)).toHaveValue('cat-2');
        expect(screen.getByLabelText(/Chci si půjčit čip/)).toBeChecked();
        expect(screen.getByRole('checkbox', {name: labels.fields.transportChoice})).toBeChecked();
        expect(screen.getByRole('checkbox', {name: labels.fields.accommodationChoice})).toBeChecked();
    });

    it('edit mode submits PUT with values from fetched registration', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        mockRoutes((url, options) => {
            if (options?.method === 'PUT') return writeOk();
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === EDIT_URL) return jsonOk(editInitialData());
            return jsonOk({});
        });
        renderDialog({registration: {href: EDIT_URL}, onClose});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('checkbox', {name: labels.fields.accommodationChoice}));
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        await waitFor(() => {
            expect(onClose).toHaveBeenCalled();
        });

        const putCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
            (options as RequestInit | undefined)?.method === 'PUT');
        expect(putCall?.[0]).toBe('/api/events/evt-1/registrations/member-1');
        expect(JSON.parse((putCall?.[1] as RequestInit).body as string)).toEqual({
            siCardNumber: '7654321',
            categoryId: 'cat-2',
            transportChoice: 'WANTS_TRANSPORT',
            accommodationChoice: 'WANTS_ACCOMMODATION',
        });
    });

    it('edit mode submits transportChoice NONE after the transport tick box is unticked', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        mockRoutes((url, options) => {
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === EDIT_URL) return jsonOk(editInitialData());
            return jsonOk({});
        });
        renderDialog({registration: {href: EDIT_URL}, onClose});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('checkbox', {name: labels.fields.transportChoice}));
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        await waitFor(() => expect(onClose).toHaveBeenCalled());
        const putCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
            (options as RequestInit | undefined)?.method === 'PUT');
        expect(JSON.parse((putCall?.[1] as RequestInit).body as string)).toMatchObject({transportChoice: 'NONE'});
    });

    it('maps server-side field validation error onto the SI chip field', async () => {
        const user = userEvent.setup();
        mockRoutes((url, options) => {
            if (options?.method === 'PUT') {
                return Promise.reject(new ApiError(400, {fieldErrors: {siCardNumber: 'SI čip je již zaregistrovaný'}}));
            }
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === EDIT_URL) return jsonOk(editInitialData());
            return jsonOk({});
        });
        renderDialog({registration: {href: EDIT_URL}});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        expect(await screen.findByText('SI čip je již zaregistrovaný')).toBeInTheDocument();
        expect(screen.getByLabelText(/SI čip/)).toHaveClass('border-danger');
    });

    const rejectEditWith = (fieldErrors: Record<string, string>) => mockRoutes((url, options) => {
        if (options?.method === 'PUT') return Promise.reject(new ApiError(400, {fieldErrors}));
        if (options?.method) return writeOk();
        if (url === EVENT_URL) return jsonOk(eventData());
        if (url === EDIT_URL) return jsonOk(editInitialData());
        return jsonOk({});
    });

    it.each([
        {name: 'SI chip', property: 'siCardNumber', change: (user: ReturnType<typeof userEvent.setup>) =>
            user.type(screen.getByLabelText(/SI čip/), '1')},
        {name: 'category', property: 'categoryId', change: (user: ReturnType<typeof userEvent.setup>) =>
            user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1')},
    ])('the $name server error disappears when the value is changed', async ({property, change}) => {
        const user = userEvent.setup();
        rejectEditWith({[property]: 'Hodnotu server odmítl'});
        renderDialog({registration: {href: EDIT_URL}});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));
        // the field and the summary at the form buttons
        await waitFor(() => expect(screen.getAllByText(/Hodnotu server odmítl/)).toHaveLength(2));

        await change(user);

        // only the summary stays, it describes the rejected submit
        await waitFor(() => expect(screen.getAllByText(/Hodnotu server odmítl/)).toHaveLength(1));
    });

    it('names the fields by label in the summary when the templates send no prompt', async () => {
        const user = userEvent.setup();
        // the backend registration templates carry property names only
        const template = mockHalFormsTemplate({
            method: 'PUT',
            target: EDIT_URL,
            properties: [
                'siCardNumber', 'wantsToRentSi', 'categoryId', 'transportChoice', 'offeredCarSeats',
                'accommodationChoice', 'internalNote', 'orisNote',
            ].map(name => ({name, type: 'text', ...(name === 'categoryId' ? {options: CATEGORY_OPTIONS} : {})})),
        });
        mockRoutes((url, options) => {
            if (options?.method === 'PUT') {
                return Promise.reject(new ApiError(400, {
                    type: '/errors/validation-failed',
                    fieldErrors: Object.fromEntries(template.properties.map(p => [p.name, 'chyba'])),
                }));
            }
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData({siRentalAllowed: true}));
            if (url === EDIT_URL) return jsonOk(editInitialData({_templates: {editRegistration: template}}));
            return jsonOk({});
        });
        renderDialog({registration: {href: EDIT_URL}});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        await waitFor(() => expect(screen.getAllByRole('listitem').map(item => item.textContent)).toEqual([
            'SI čip: chyba',
            'Chci si půjčit čip: chyba',
            'Kategorie: chyba',
            'Chci využít společnou dopravu: chyba',
            'Počet nabízených míst v autě: chyba',
            'Chci využít společné ubytování: chyba',
            'Interní poznámka: chyba',
            'Poznámka do ORIS: chyba',
        ]));
    });

    it('shows the Czech text of a typed error bound to the SI chip field at that field', async () => {
        const user = userEvent.setup();
        mockRoutes((url, options) => {
            if (options?.method === 'PUT') {
                return Promise.reject(new ApiError(400, {type: '/errors/si-card-number-required', field: 'siCardNumber'}));
            }
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === EDIT_URL) return jsonOk(editInitialData());
            return jsonOk({});
        });
        renderDialog({registration: {href: EDIT_URL}});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));

        expect(await screen.findByText('Vyplňte číslo SI čipu.')).toBeInTheDocument();
        expect(screen.getByLabelText(/SI čip/)).toHaveClass('border-danger');
    });

    it('shows the Czech text of a duplicate registration in the alert', async () => {
        const user = userEvent.setup();
        mockRoutes((url, options) => {
            if (options?.method === 'POST') {
                return Promise.reject(new ApiError(409, {type: '/errors/duplicate-registration', params: {eventName: 'Jarní závod'}}));
            }
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === PREFILL_URL) return jsonOk(prefillData({siCardNumber: ''}));
            return jsonOk({});
        });
        renderDialog();

        const siInput = await screen.findByLabelText(/SI čip/);
        await user.type(siInput, '1234567');
        await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        expect(await screen.findByText('Na akci „Jarní závod“ již existuje přihláška.')).toBeInTheDocument();
    });

    it('shows alert with Czech message for non-validation errors and keeps entered data', async () => {
        const user = userEvent.setup();
        mockRoutes((url, options) => {
            if (options?.method === 'POST') {
                return Promise.reject(new ApiError(500));
            }
            if (options?.method) return writeOk();
            if (url === EVENT_URL) return jsonOk(eventData());
            if (url === PREFILL_URL) return jsonOk(prefillData({siCardNumber: ''}));
            return jsonOk({});
        });
        renderDialog();

        const siInput = await screen.findByLabelText(/SI čip/);
        await user.type(siInput, '1234567');
        await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        expect(await screen.findByText(labels.errors.unexpectedError)).toBeInTheDocument();
        expect(siInput).toHaveValue('1234567');
    });

    it('blocks submit with client-side error when a required category is not selected', async () => {
        const user = userEvent.setup();
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData({siCardNumber: ''})) : jsonOk(eventData()));
        renderDialog();

        const siInput = await screen.findByLabelText(/SI čip/);
        await user.type(siInput, '1234567');
        await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

        expect(await screen.findByText(labels.events.registrationModal.categoryRequired)).toBeInTheDocument();
        expect(authorizedFetch).not.toHaveBeenCalledWith(
            expect.anything(),
            expect.objectContaining({method: 'POST'}),
            expect.anything(),
        );
    });

    describe('event without categories', () => {
        const templateWithCategory = (categoryProp: Record<string, unknown>) => mockHalFormsTemplate({
            method: 'POST',
            target: '/api/events/evt-1/registrations/M001',
            title: 'Přihlásit se',
            properties: [
                {name: 'siCardNumber', prompt: 'SI čip', type: 'text', regex: '\\d{6,7}'},
                {name: 'categoryId', prompt: 'Kategorie', type: 'text', ...categoryProp},
            ],
        });

        const openWith = (categoryProp: Record<string, unknown>) => {
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                if (url === PREFILL_URL) {
                    return jsonOk(prefillData({_templates: {registerForEvent: templateWithCategory(categoryProp)}}));
                }
                return jsonOk(eventData({transportMode: 'NONE', sharedAccommodationEnabled: false}));
            });
            renderDialog();
        };

        it('hides the category field and submits without categoryId when inline options are empty', async () => {
            const user = userEvent.setup();
            openWith({required: true, options: {inline: []}});

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByLabelText(/Kategorie/)).not.toBeInTheDocument();
            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

            await waitFor(() => {
                const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                    (options as RequestInit | undefined)?.method === 'POST');
                expect(postCall).toBeDefined();
                expect(JSON.parse((postCall?.[1] as RequestInit).body as string)).toEqual({siCardNumber: '1234567'});
            });
        });

        it('hides the category field and omits categoryId when the property has no options at all', async () => {
            const user = userEvent.setup();
            openWith({});

            await screen.findByLabelText(/SI čip/);
            expect(screen.queryByLabelText(/Kategorie/)).not.toBeInTheDocument();
            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

            await waitFor(() => {
                const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                    (options as RequestInit | undefined)?.method === 'POST');
                expect(postCall).toBeDefined();
                expect(JSON.parse((postCall?.[1] as RequestInit).body as string)).toEqual({siCardNumber: '1234567'});
            });
        });

        it('hides the category field when link options resolve to an empty list', async () => {
            const optionsUrl = '/api/events/evt-1/category-options';
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                if (url === optionsUrl) return jsonOk([]);
                if (url === PREFILL_URL) {
                    return jsonOk(prefillData({
                        _templates: {registerForEvent: templateWithCategory({required: true, options: {link: {href: optionsUrl}}})},
                    }));
                }
                return jsonOk(eventData({transportMode: 'NONE', sharedAccommodationEnabled: false}));
            });
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            await waitFor(() => expect(screen.queryByLabelText(/Kategorie/)).not.toBeInTheDocument());
        });

        it('marks the category field as required only when the template property is required', async () => {
            openWith({required: true, options: CATEGORY_OPTIONS});
            const select = await screen.findByLabelText(/Kategorie/);
            expect(document.querySelector(`label[for="${select.id}"]`)).toHaveTextContent('*');
        });

        it('shows no required marker on the category field when the template property is not required', async () => {
            openWith({options: CATEGORY_OPTIONS});
            const select = await screen.findByLabelText(/Kategorie/);
            expect(document.querySelector(`label[for="${select.id}"]`)).not.toHaveTextContent('*');
        });
    });

    it('shows prefill load error alert and no form when the registration fetch fails', async () => {
        mockRoutes(() => Promise.reject(new ApiError(500)));
        renderDialog();

        expect(await screen.findByText(labels.events.registrationModal.prefillLoadError)).toBeInTheDocument();
        expect(screen.queryByLabelText(/SI čip/)).not.toBeInTheDocument();
        expect(screen.queryByRole('button', {name: labels.events.registrationModal.confirmNew})).not.toBeInTheDocument();
    });

    it('shows error alert without submit when the representation carries no registration affordance', async () => {
        const withoutTemplates = {...prefillData(), _templates: undefined};
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(withoutTemplates) : jsonOk(eventData()));
        renderDialog();

        expect(await screen.findByText(labels.events.registrationModal.noRegistrationAffordance)).toBeInTheDocument();
        expect(screen.queryByRole('button', {name: labels.events.registrationModal.confirmNew})).not.toBeInTheDocument();
        expect(screen.queryByRole('button', {name: labels.events.registrationModal.confirmEdit})).not.toBeInTheDocument();
    });

    describe('SI policy', () => {
        const RENT_LABEL = labels.events.registrationModal.rentSi;
        const submit = async (user: ReturnType<typeof userEvent.setup>) =>
            user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));
        const postBody = () => {
            const call = vi.mocked(authorizedFetch).mock.calls.find(([, o]) => (o as RequestInit | undefined)?.method === 'POST');
            return call ? JSON.parse((call[1] as RequestInit).body as string) : undefined;
        };
        const openNew = async (event: Record<string, unknown>, registration: Record<string, unknown> = {}) => {
            mockRoutes((url, options) => {
                if (options?.method === 'POST') return writeOk();
                return url === PREFILL_URL ? jsonOk(prefillData(registration)) : jsonOk(eventData(event));
            });
            renderDialog();
            await screen.findByTestId('event-registration-form');
        };

        it('NOT_USED hides SI field and rental, and does not send the prefilled profile number', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'NOT_USED', siRentalAllowed: true}, {categoryId: undefined, category: {id: 'cat-1'}});
            expect(screen.queryByLabelText(/SI čip/)).not.toBeInTheDocument();
            expect(screen.queryByLabelText(RENT_LABEL)).not.toBeInTheDocument();
            await submit(user);
            await waitFor(() => expect(postBody()).toBeDefined());
            expect(postBody()).not.toHaveProperty('siCardNumber');
            expect(postBody()).not.toHaveProperty('wantsToRentSi');
        });

        it('OPTIONAL shows SI field without required marker, allows empty, rental only when allowed', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'OPTIONAL', siRentalAllowed: false}, {siCardNumber: '', category: {id: 'cat-1'}});
            const input = screen.getByLabelText(/SI čip/);
            expect(input.closest('div')!.parentElement!.querySelector('label span.text-red-600')).toBeNull();
            expect(screen.queryByLabelText(RENT_LABEL)).not.toBeInTheDocument();
            await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
            await submit(user);
            await waitFor(() => expect(postBody()).toBeDefined());
        });

        it('OPTIONAL with rental allowed shows the rental tick box', async () => {
            await openNew({siUsage: 'OPTIONAL', siRentalAllowed: true});
            expect(screen.getByLabelText(RENT_LABEL)).toBeInTheDocument();
        });

        it('REQUIRED without rental shows SI as required and hides rental', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'REQUIRED', siRentalAllowed: false}, {siCardNumber: ''});
            expect(screen.queryByLabelText(RENT_LABEL)).not.toBeInTheDocument();
            await submit(user);
            expect(await screen.findByText(labels.events.registrationModal.siChipRequired)).toBeInTheDocument();
        });

        it('REQUIRED with rental requires SI unless the rental box is ticked', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'REQUIRED', siRentalAllowed: true}, {siCardNumber: ''});
            await submit(user);
            expect(await screen.findByText(labels.events.registrationModal.siChipRequiredUnlessRenting)).toBeInTheDocument();
            expect(postBody()).toBeUndefined();

            await user.click(screen.getByLabelText(RENT_LABEL));
            await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
            await submit(user);
            await waitFor(() => expect(postBody()).toBeDefined());
            expect(postBody().wantsToRentSi).toBe(true);
        });

        it('submits wantsToRentSi as a boolean when the defaults carry no value for it', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'REQUIRED', siRentalAllowed: true}, {siCardNumber: '', wantsToRentSi: undefined});
            await user.click(screen.getByLabelText(RENT_LABEL));
            await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
            await submit(user);
            await waitFor(() => expect(postBody()).toBeDefined());
            expect(postBody().wantsToRentSi).toBe(true);
        });

        it('never submits wantsToRentSi as an array when ticked and unticked again', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'OPTIONAL', siRentalAllowed: true}, {wantsToRentSi: undefined});
            await user.click(screen.getByLabelText(RENT_LABEL));
            await user.click(screen.getByLabelText(RENT_LABEL));
            await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
            await submit(user);
            await waitFor(() => expect(postBody()).toBeDefined());
            expect(postBody().wantsToRentSi).toBe(false);
        });

        it('submits an unticked rental box as boolean false', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'OPTIONAL', siRentalAllowed: true}, {wantsToRentSi: undefined});
            await user.selectOptions(screen.getByLabelText(/Kategorie/), 'cat-1');
            await submit(user);
            await waitFor(() => expect(postBody()).toBeDefined());
            expect(postBody().wantsToRentSi).toBe(false);
        });

        it('still validates the format when a value is entered while renting', async () => {
            const user = userEvent.setup();
            await openNew({siUsage: 'REQUIRED', siRentalAllowed: true}, {siCardNumber: ''});
            await user.click(screen.getByLabelText(RENT_LABEL));
            await user.type(screen.getByLabelText(/SI čip/), 'abc');
            await submit(user);
            expect(await screen.findByText(labels.events.registrationModal.siChipInvalidFormat)).toBeInTheDocument();
        });

        it('edit mode applies the same rules and prefills the rental request', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(editInitialData({siCardNumber: undefined, wantsToRentSi: true}))
                : jsonOk(eventData({siUsage: 'REQUIRED', siRentalAllowed: true})));
            renderDialog({registration: {href: EDIT_URL}});
            expect(await screen.findByLabelText(RENT_LABEL)).toBeChecked();
        });

        describe('edit mode of a registration that does not fit the policy', () => {
            const confirmEdit = (user: ReturnType<typeof userEvent.setup>) =>
                user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));
            const putCalls = () => vi.mocked(authorizedFetch).mock.calls
                .filter(([, o]) => (o as RequestInit | undefined)?.method === 'PUT');
            const openEdit = async (event: Record<string, unknown>, registration: Record<string, unknown>) => {
                mockRoutes((url, options) => {
                    if (options?.method === 'PUT') return writeOk();
                    return url === EDIT_URL ? jsonOk(editInitialData(registration)) : jsonOk(eventData(event));
                });
                renderDialog({registration: {href: EDIT_URL}});
                await screen.findByLabelText(/SI čip/);
            };

            it('REQUIRED without rental: no SI number and no rental shows the required error and blocks submit until a number is entered', async () => {
                const user = userEvent.setup();
                await openEdit({siUsage: 'REQUIRED', siRentalAllowed: false}, {siCardNumber: undefined});
                await confirmEdit(user);
                expect(await screen.findByText(labels.events.registrationModal.siChipRequired)).toBeInTheDocument();
                expect(putCalls()).toHaveLength(0);

                await user.type(screen.getByLabelText(/SI čip/), '1234567');
                await confirmEdit(user);
                await waitFor(() => expect(putCalls()).toHaveLength(1));
            });

            it('REQUIRED with rental allowed: neither number nor tick shows the error', async () => {
                const user = userEvent.setup();
                await openEdit({siUsage: 'REQUIRED', siRentalAllowed: true}, {siCardNumber: undefined, wantsToRentSi: false});
                await confirmEdit(user);
                expect(await screen.findByText(labels.events.registrationModal.siChipRequiredUnlessRenting)).toBeInTheDocument();
                expect(putCalls()).toHaveLength(0);
            });

            it('NOT_USED never shows an SI error', async () => {
                const user = userEvent.setup();
                mockRoutes((url, options) => {
                    if (options?.method === 'PUT') return writeOk();
                    return url === EDIT_URL
                        ? jsonOk(editInitialData({siCardNumber: undefined}))
                        : jsonOk(eventData({siUsage: 'NOT_USED'}));
                });
                renderDialog({registration: {href: EDIT_URL}});
                await screen.findByLabelText(/Kategorie/);
                await confirmEdit(user);
                await waitFor(() => expect(putCalls()).toHaveLength(1));
                expect(screen.queryByText(labels.events.registrationModal.siChipRequired)).not.toBeInTheDocument();
            });
        });

        it('read-only detail shows the rental request', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(editInitialData({registeredAt: '2026-03-10T10:00:00', _templates: undefined, wantsToRentSi: true}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});
            const detail = await screen.findByTestId('event-registration-detail');
            expect(detail).toHaveTextContent(RENT_LABEL);
        });
    });

    describe('read-only detail', () => {
        const readOnlyData = (overrides: Record<string, unknown> = {}) => editInitialData({
            registeredAt: '2026-03-10T10:00:00',
            _templates: undefined,
            ...overrides,
        });

        const expectReadOnlyDetail = async () => {
            expect(await screen.findByTestId('event-registration-detail')).toBeInTheDocument();
            expect(screen.getByText('7654321')).toBeInTheDocument();
            expect(screen.getByText('D21')).toBeInTheDocument();
            expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: labels.events.registrationModal.confirmEdit})).not.toBeInTheDocument();
            expect(screen.queryByText(labels.events.registrationModal.noRegistrationAffordance)).not.toBeInTheDocument();
        };

        it.each([
            ['PLACE', 'má místo'],
            ['SUBSTITUTE', 'náhradník'],
            ['NONE', 'již není kapacita pro ubytování'],
        ])('shows bed status %s next to the accommodation choice', async (accommodationStatus, text) => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(readOnlyData({accommodationChoice: 'WANTS_ACCOMMODATION', accommodationStatus}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByTestId('accommodation-status')).toHaveTextContent(text);
        });

        it('shows no bed status when the registration has none', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(readOnlyData({accommodationChoice: 'WANTS_ACCOMMODATION'}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await screen.findByTestId('event-registration-detail');
            expect(screen.queryByTestId('accommodation-status')).not.toBeInTheDocument();
        });

        it('shows the registration without inputs for an event coordinator (no register / edit template)', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData()) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByText('Jana Nováková')).toBeInTheDocument();
        });

        it.each([
            ['PLACE', 'má místo'],
            ['SUBSTITUTE', 'náhradník'],
            ['NONE', 'již není kapacita pro dopravu'],
        ])('shows seat status %s next to the transport choice', async (status, label) => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData({transportStatus: status})) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByTestId('transport-seat-status')).toHaveTextContent(label);
        });

        it('shows no seat status when the registration carries none', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData()) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.queryByTestId('transport-seat-status')).not.toBeInTheDocument();
        });

        it('shows the "V ORISu nenalezena" mark in the read-only detail', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData({missingInOris: true})) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByText(labels.events.missingInOris)).toBeInTheDocument();
        });

        it('shows the excused flag with the reason in the read-only detail', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData({excused: true, excuseReason: 'Nemoc'})) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByText(labels.events.excused)).toBeInTheDocument();
            expect(screen.getByText('Nemoc')).toBeInTheDocument();
        });

        it('shows the excused flag without a reason when the reason is hidden', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData({excused: true})) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByText(labels.events.excused)).toBeInTheDocument();
            expect(screen.queryByText(labels.events.excuseReason)).not.toBeInTheDocument();
        });

        it('shows no excused flag for a registration that is not excused', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData({excused: false})) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.queryByText(labels.events.excused)).not.toBeInTheDocument();
        });

        it('shows no ORIS mark when missingInOris is absent', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData()) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.queryByText(labels.events.missingInOris)).not.toBeInTheDocument();
        });

        it('shows the mark also above the edit form', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(editInitialData({missingInOris: true})) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByTestId('event-registration-form')).toBeInTheDocument();
            expect(screen.getByText(labels.events.missingInOris)).toBeInTheDocument();
        });

        it('shows the sync state indicator in the read-only detail when the sync link is present', async () => {
            const syncHref = '/api/EVENT_REGISTRATIONS/evt-1%3Amember-1/sync';
            mockRoutes((url) => {
                if (url === EDIT_URL) return jsonOk(readOnlyData({_links: {self: {href: EDIT_URL}, event: {href: EVENT_URL}, sync: {href: syncHref}}}));
                if (String(url).includes('/sync')) return jsonOk({status: 'IN_SYNC', _links: {self: {href: syncHref}}});
                return jsonOk(eventData());
            });
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(await screen.findByTestId('sync-status-IN_SYNC')).toBeInTheDocument();
        });

        it('shows no sync indicator when the sync link is absent', async () => {
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData()) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.queryByTestId('sync-error')).not.toBeInTheDocument();
            expect(screen.queryByTestId(/^sync-status-/)).not.toBeInTheDocument();
        });

        it('shows notes read-only only when present', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(readOnlyData({internalNote: 'tajná', orisNote: ''}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByText(labels.fields.internalNote)).toBeInTheDocument();
            expect(screen.getByText('tajná')).toBeInTheDocument();
            expect(screen.queryByText(labels.fields.orisNote)).not.toBeInTheDocument();
        });

        it('shows the registration read-only for a member after the edit window has closed', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(readOnlyData({_templates: {unregisterFromEvent: {method: 'DELETE', target: EDIT_URL, properties: []}}}))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
        });

        it('shows the notes read-only for a member after the edit window has closed', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(readOnlyData({
                    internalNote: 'moje interní',
                    orisNote: 'moje oris',
                    _templates: {unregisterFromEvent: {method: 'DELETE', target: EDIT_URL, properties: []}},
                }))
                : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            await expectReadOnlyDetail();
            expect(screen.getByText('moje interní')).toBeInTheDocument();
            expect(screen.getByText('moje oris')).toBeInTheDocument();
        });

        it.each([undefined, null])('shows the no-affordance error, not an empty detail, when registeredAt is %s', async (registeredAt) => {
            const data = editInitialData({registeredAt, _templates: undefined});
            mockRoutes((url) => url === EDIT_URL ? jsonOk(data) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByText(labels.events.registrationModal.noRegistrationAffordance)).toBeInTheDocument();
            expect(screen.queryByTestId('event-registration-detail')).not.toBeInTheDocument();
        });

        it('closes via the close button', async () => {
            const user = userEvent.setup();
            const onClose = vi.fn();
            mockRoutes((url) => url === EDIT_URL ? jsonOk(readOnlyData()) : jsonOk(eventData()));
            renderDialog({registration: {href: EDIT_URL}, onClose});

            await screen.findByTestId('event-registration-detail');
            await user.click(screen.getAllByRole('button', {name: labels.buttons.close})[0]);

            expect(onClose).toHaveBeenCalled();
        });
    });

    it('cancel button invokes onClose', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
        renderDialog({onClose});

        await screen.findByLabelText(/SI čip/);
        await user.click(screen.getByRole('button', {name: labels.buttons.cancel}));

        expect(onClose).toHaveBeenCalled();
    });

    describe('transport choice in modes with cars', () => {
        const carTemplate = (options: string[], method: 'POST' | 'PUT' = 'POST') => mockHalFormsTemplate({
            method,
            target: method === 'POST' ? '/api/events/evt-1/registrations/M001' : EDIT_URL,
            title: 'Přihlásit se',
            properties: [
                {name: 'transportChoice', prompt: 'Doprava', type: 'TransportChoice', options: {inline: options}},
                {name: 'offeredCarSeats', prompt: 'Počet míst', type: 'number', min: 1},
            ],
        });
        const ALL = ['NONE', 'WANTS_TRANSPORT', 'OFFERS_CAR'];
        const carEvent = (overrides: Record<string, unknown> = {}) => eventData({
            transportMode: 'CARPOOL', siUsage: 'NOT_USED', sharedAccommodationEnabled: false, ...overrides,
        });
        const newData = (options: string[] = ALL, overrides: Record<string, unknown> = {}) => prefillData({
            _templates: {registerForEvent: carTemplate(options)}, ...overrides,
        });
        const editData = (options: string[] = ALL, overrides: Record<string, unknown> = {}) => editInitialData({
            transportChoice: 'NONE',
            _templates: {editRegistration: carTemplate(options, 'PUT')}, ...overrides,
        });
        const choice = (name: string) => screen.getByRole('radio', {name});
        const choiceLabels = labels.enums.transportChoice;

        it.each(['CARPOOL', 'COMBINED'])('offers the three choices with "Nechci využít" selected in mode %s', async (transportMode) => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(newData()) : jsonOk(carEvent({transportMode})));
            renderDialog();

            await screen.findByRole('radio', {name: choiceLabels.NONE});
            expect(choice(choiceLabels.NONE)).toBeChecked();
            expect(choice(choiceLabels.WANTS_TRANSPORT)).not.toBeChecked();
            expect(choice(choiceLabels.OFFERS_CAR)).not.toBeChecked();
            expect(screen.queryByRole('checkbox', {name: labels.fields.transportChoice})).not.toBeInTheDocument();
        });

        it('offers only the choices of the template when the caller may not offer a car', async () => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(newData(['NONE', 'WANTS_TRANSPORT'])) : jsonOk(carEvent()));
            renderDialog();

            await screen.findByRole('radio', {name: choiceLabels.NONE});
            expect(screen.getAllByRole('radio')).toHaveLength(2);
            expect(screen.queryByRole('radio', {name: choiceLabels.OFFERS_CAR})).not.toBeInTheDocument();
        });

        it('shows the seats field only for the car offer', async () => {
            const user = userEvent.setup();
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(newData()) : jsonOk(carEvent()));
            renderDialog();

            await screen.findByRole('radio', {name: choiceLabels.NONE});
            expect(screen.queryByLabelText(labels.fields.offeredCarSeats)).not.toBeInTheDocument();
            await user.click(choice(choiceLabels.WANTS_TRANSPORT));
            expect(screen.queryByLabelText(labels.fields.offeredCarSeats)).not.toBeInTheDocument();
            await user.click(choice(choiceLabels.OFFERS_CAR));
            expect(screen.getByLabelText(labels.fields.offeredCarSeats)).toBeInTheDocument();
        });

        it('registers with a car offer and the seats', async () => {
            const user = userEvent.setup();
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                return url === PREFILL_URL ? jsonOk(newData()) : jsonOk(carEvent());
            });
            renderDialog();

            await user.click(await screen.findByRole('radio', {name: choiceLabels.OFFERS_CAR}));
            await user.type(screen.getByLabelText(labels.fields.offeredCarSeats), '3');
            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

            await waitFor(() => {
                const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                    (options as RequestInit | undefined)?.method === 'POST');
                expect(JSON.parse((postCall?.[1] as RequestInit).body as string))
                    .toMatchObject({transportChoice: 'OFFERS_CAR', offeredCarSeats: 3});
            });
        });

        it('does not send the seats when the car offer is switched away', async () => {
            const user = userEvent.setup();
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                return url === PREFILL_URL ? jsonOk(newData()) : jsonOk(carEvent());
            });
            renderDialog();

            await user.click(await screen.findByRole('radio', {name: choiceLabels.OFFERS_CAR}));
            await user.type(screen.getByLabelText(labels.fields.offeredCarSeats), '3');
            await user.click(choice(choiceLabels.WANTS_TRANSPORT));
            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

            await waitFor(() => {
                const postCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                    (options as RequestInit | undefined)?.method === 'POST');
                const body = JSON.parse((postCall?.[1] as RequestInit).body as string);
                expect(body.transportChoice).toBe('WANTS_TRANSPORT');
                expect(body).not.toHaveProperty('offeredCarSeats');
            });
        });

        it('refuses a car offer without a seat', async () => {
            const user = userEvent.setup();
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                return url === PREFILL_URL ? jsonOk(newData()) : jsonOk(carEvent());
            });
            renderDialog();

            await user.click(await screen.findByRole('radio', {name: choiceLabels.OFFERS_CAR}));
            await user.type(screen.getByLabelText(labels.fields.offeredCarSeats), '0');
            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmNew}));

            expect(await screen.findByText(labels.events.registrationModal.offeredCarSeatsRequired)).toBeInTheDocument();
            expect(vi.mocked(authorizedFetch).mock.calls.some(([, options]) =>
                (options as RequestInit | undefined)?.method === 'POST')).toBe(false);
        });

        it('shows the free car seats and where to choose a car', async () => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(newData(ALL, {transportHint: {carFreeSeats: 3}})) : jsonOk(carEvent()));
            renderDialog();

            await screen.findByRole('radio', {name: choiceLabels.NONE});
            expect(screen.getByTestId('transport-hint')).toHaveTextContent('V autech jsou volná 3 místa');
            expect(screen.getByTestId('transport-hint')).toHaveTextContent('Doprava');
        });

        it('tells that a full bus makes the member a bus substitute in the combined mode', async () => {
            mockRoutes((url) => url === PREFILL_URL
                ? jsonOk(newData(ALL, {transportHint: {freePlaces: 0, status: 'SUBSTITUTE'}}))
                : jsonOk(carEvent({transportMode: 'COMBINED'})));
            renderDialog();

            await screen.findByRole('radio', {name: choiceLabels.NONE});
            expect(screen.getByTestId('transport-hint')).toHaveTextContent('náhradník do autobusu');
        });

        it('keeps the tick box in the club bus mode', async () => {
            mockRoutes((url) => url === PREFILL_URL ? jsonOk(prefillData()) : jsonOk(eventData()));
            renderDialog();

            await screen.findByLabelText(/SI čip/);
            expect(screen.getByRole('checkbox', {name: labels.fields.transportChoice})).toBeInTheDocument();
            expect(screen.queryByRole('radio')).not.toBeInTheDocument();
        });

        it('prefills the car offer and seats when editing', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(editData(ALL, {transportChoice: 'OFFERS_CAR', offeredCarSeats: 3}))
                : jsonOk(carEvent()));
            renderDialog({registration: {href: EDIT_URL}});

            await screen.findByRole('radio', {name: choiceLabels.OFFERS_CAR});
            expect(choice(choiceLabels.OFFERS_CAR)).toBeChecked();
            expect(screen.getByLabelText(labels.fields.offeredCarSeats)).toHaveValue(3);
        });

        it("shows a driver's car offer read-only when editing someone else's registration", async () => {
            const user = userEvent.setup();
            mockRoutes((url, options) => {
                if (options?.method) return writeOk();
                return url === EDIT_URL
                    ? jsonOk(editData(['NONE', 'WANTS_TRANSPORT'], {transportChoice: 'OFFERS_CAR', offeredCarSeats: 3}))
                    : jsonOk(carEvent());
            });
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByText(labels.events.registrationModal.offeredCarReadOnly)).toBeInTheDocument();
            expect(screen.queryByRole('radio')).not.toBeInTheDocument();
            expect(screen.queryByLabelText(labels.fields.offeredCarSeats)).not.toBeInTheDocument();

            await user.click(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit}));
            await waitFor(() => {
                const putCall = vi.mocked(authorizedFetch).mock.calls.find(([, options]) =>
                    (options as RequestInit | undefined)?.method === 'PUT');
                const body = JSON.parse((putCall?.[1] as RequestInit).body as string);
                expect(body).not.toHaveProperty('transportChoice');
                expect(body).not.toHaveProperty('offeredCarSeats');
            });
        });

        it('shows "Ano" with the driver of the car on the registration detail', async () => {
            mockRoutes((url) => {
                if (url === EDIT_URL) {
                    return jsonOk(editInitialData({
                        transportChoice: 'WANTS_TRANSPORT', transportStatus: 'NONE', registeredAt: '2026-03-10T10:00:00',
                        _templates: undefined,
                        _links: {self: {href: EDIT_URL}, event: {href: EVENT_URL}, transportDriver: {href: '/api/users/driver'}},
                    }));
                }
                if (url === '/api/users/driver') return jsonOk({firstName: 'Petr', lastName: 'Novák'});
                return jsonOk(carEvent());
            });
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByTestId('event-registration-detail')).toBeInTheDocument();
            await waitFor(() => expect(screen.getByTestId('transport-seat-status')).toHaveTextContent('auto: Petr Novák'));
        });

        it('shows "nabízí auto" on the registration detail of a driver', async () => {
            mockRoutes((url) => url === EDIT_URL
                ? jsonOk(editInitialData({
                    transportChoice: 'OFFERS_CAR', offeredCarSeats: 3, registeredAt: '2026-03-10T10:00:00', _templates: undefined,
                }))
                : jsonOk(carEvent()));
            renderDialog({registration: {href: EDIT_URL}});

            expect(await screen.findByTestId('event-registration-detail')).toBeInTheDocument();
            expect(screen.getByText(labels.events.offersCar)).toBeInTheDocument();
        });
    });
});
