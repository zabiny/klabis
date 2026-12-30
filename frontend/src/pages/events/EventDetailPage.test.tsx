import '@testing-library/jest-dom';
import {ApiError} from '../../api/apiError';
import {fireEvent, render, screen, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import type {UseHalPageDataReturn} from '../../hooks/useHalPageData';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';
import {EventDetailPage} from './EventDetailPage';
import {labels} from '../../localization';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';


const mockNavigate = vi.fn();
vi.mock('react-router-dom', async () => {
    const actual = await vi.importActual('react-router-dom');
    return {
        ...actual,
        useNavigate: () => mockNavigate,
    };
});

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const {dialogFixtures, resolveDialogQueryData} = vi.hoisted(() => {
    const dialogCategoryOptions = {inline: [{value: 'cat-2', prompt: 'D21'}]};
    const registrationWriteTemplate = (target: string) => ({
        method: 'PUT',
        target,
        title: 'Upravit přihlášku',
        properties: [
            {name: 'siCardNumber', prompt: 'SI čip', type: 'text', required: true, regex: '\\d{4,8}'},
            {name: 'categoryId', prompt: 'Kategorie', type: 'text', options: dialogCategoryOptions},
        ],
    });
    const dialogFixtures = {
        dialogEventData: {
            name: 'Jarní závod 2025',
            eventDate: '2025-04-15',
            location: 'Brno - Bystrc',
            deadlines: ['2025-01-15'],
            transportMode: 'CLUB_BUS',
            sharedAccommodationEnabled: true,
            _links: {self: {href: 'http://localhost:8443/api/events/1'}},
        },
        dialogEditRegistrationData: {
            siCardNumber: '7654321',
            firstName: 'Jana',
            lastName: 'Nováková',
            category: {id: 'cat-2', name: 'D21'},
            transportChoice: 'WANTS_TRANSPORT',
            accommodationChoice: 'NONE',
            _links: {
                self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                event: {href: 'http://localhost:8443/api/events/1'},
            },
            _templates: {
                editRegistration: registrationWriteTemplate('http://localhost:8443/api/events/1/registrations/member-1'),
            },
        },
        dialogPrefillRegistrationData: {
            siCardNumber: '1234567',
            firstName: 'Jana',
            lastName: 'Nováková',
            transportChoice: 'NONE',
            accommodationChoice: 'NONE',
            _links: {
                self: {href: 'http://localhost:8443/api/events/1/registrations/M001?newRegistration=true'},
                event: {href: 'http://localhost:8443/api/events/1'},
            },
            _templates: {
                registerForEvent: {
                    method: 'POST',
                    target: 'http://localhost:8443/api/events/1/registrations/M001',
                    title: 'Přihlásit se',
                    properties: [
                        {name: 'siCardNumber', prompt: 'SI čip', type: 'text', required: true, regex: '\\d{4,8}'},
                        {name: 'categoryId', prompt: 'Kategorie', type: 'text', required: true, options: dialogCategoryOptions},
                    ],
                },
            },
        },
    };
    const resolveDialogQueryData = (url: string | undefined): unknown => {
        if (url?.includes('newRegistration=true')) return dialogFixtures.dialogPrefillRegistrationData;
        if (url?.includes('/registrations/member-1')) return dialogFixtures.dialogEditRegistrationData;
        if (url === 'http://localhost:8443/api/events/1') return dialogFixtures.dialogEventData;
        return {
            _embedded: {registrationDtoList: []},
            page: {totalElements: 0, totalPages: 0, size: 10, number: 0},
            _links: {self: {href: url}},
        };
    };
    return {dialogFixtures, resolveDialogQueryData};
});

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedMutation: vi.fn(() => ({
        mutate: vi.fn(),
        mutateAsync: vi.fn().mockResolvedValue(undefined),
        isPending: false,
        error: null,
    })),
    useAuthorizedQuery: vi.fn((url: string) => ({
        data: resolveDialogQueryData(url),
        isLoading: false,
        error: null,
    })),
}));

vi.mock('../../api/authorizedFetch', () => {
    const okJson = (data: unknown) => Promise.resolve({
        ok: true,
        status: 200,
        statusText: 'OK',
        headers: new Headers(),
        json: async () => data,
        clone() { return this; },
    } as unknown as Response);

    return {
        authorizedFetch: vi.fn((url: string, options?: RequestInit) => {
            if (options?.method) return okJson({});
            if (url.includes('newRegistration=true')) return okJson(dialogFixtures.dialogPrefillRegistrationData);
            if (url.includes('/registrations/member-1')) return okJson(dialogFixtures.dialogEditRegistrationData);
            if (url.includes('/api/events/1')) return okJson(dialogFixtures.dialogEventData);
            return okJson({});
        }),
    };
});

// HalFormDisplay pulls prefill data via useHalFormData (OPTIONS probe + a query
// keyed on the template target). The blanket useAuthorizedQuery mock would answer
// that query with an empty registrations list, so pin useHalFormData to the
// resource data the dialog already handed it.
vi.mock('../../hooks/useHalFormData', () => ({
    useHalFormData: (_template: unknown, resourceData: Record<string, unknown>) => ({
        formData: resourceData ?? {},
        isLoadingTargetData: false,
        targetFetchError: null,
        refetchTargetData: vi.fn(),
    }),
}));

vi.mock('../../contexts/ToastContext', () => ({
    ToastProvider: ({children}: {children: React.ReactNode}) => <>{children}</>,
}));

vi.mock('../../contexts/toastContext', () => ({
    useToast: vi.fn(() => ({
        addToast: vi.fn(),
    })),
}));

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
    toHref: vi.fn((source: unknown) => {
        if (Array.isArray(source)) return (source[0] as {href?: string})?.href ?? '';
        return (source as {href?: string})?.href ?? '';
    }),
    asLinkArray: vi.fn((links: unknown) => {
        if (!links) return [];
        return Array.isArray(links) ? links : [links];
    }),
    parseHalHref: (href: string) => new URL(href, window.location.origin),
    serializeHalHref: (url: URL) => `${url.pathname}${url.search}${url.hash}`,
}));

vi.mock('../../components/UI/Modal.tsx', () => ({
    Modal: ({isOpen, children, onClose, title, footer, footerNote}: {
        isOpen: boolean;
        children: React.ReactNode;
        onClose: () => void;
        title?: string;
        footer?: React.ReactNode;
        footerNote?: React.ReactNode;
    }) => (
        isOpen ? (
            <div data-testid="modal-overlay" role="dialog">
                {title && <h4>{title}</h4>}
                {children}
                {footerNote}
                {footer}
                <button onClick={onClose}>Close</button>
            </div>
        ) : null
    ),
}));

vi.mock('../../contexts/HalRouteContext.tsx', () => ({
    HalSubresourceProvider: ({subresourceLinkName, children}: {subresourceLinkName: string; children: React.ReactNode}) => (
        <div data-testid={`subresource-${subresourceLinkName}`}>{children}</div>
    ),
    HalRouteProvider: ({children}: {children: React.ReactNode}) => (
        <div data-testid="hal-route-provider">{children}</div>
    ),
}));

vi.mock('../../contexts/halRouteContext.ts', async (importOriginal) => ({
    ...(await importOriginal<object>()),
    useHalRoute: vi.fn(() => ({
        resourceData: {firstName: 'Jan', lastName: 'Novák', totals: {count: 0}, members: [], _links: {self: {href: '/api/members/42'}}},
        navigateToResource: vi.fn(),
        isLoading: false,
        error: null,
    })),
}));

vi.mock('../../components/finance/FinanceTransactionDialog', () => ({
    FinanceTransactionDialog: ({accountLink, onClose, defaultNote}: {accountLink: {href: string}; onClose: () => void; defaultNote?: string}) => (
        <div data-testid="finance-transaction-dialog" data-account-href={accountLink.href} data-default-note={defaultNote ?? ''}>
            <button onClick={onClose}>close-dialog</button>
        </div>
    ),
}));


const mockEventDetailData = (overrides?: Partial<HalResponse>): HalResponse => ({
    name: 'Jarní závod 2025',
    eventDate: '2025-04-15',
    location: 'Brno - Bystrc',
    organizer: 'OB Brno',
    websiteUrl: 'https://obbrno.cz/zavody/jaro2025',
    coordinators: [{value: '42'}],
    status: 'ACTIVE',
    _links: {
        self: {href: 'http://localhost:8443/api/events/1'},
    },
    ...overrides,
});

const createMockPageData = (resourceData: HalResponse | null, overrides: Partial<UseHalPageDataReturn> = {}) =>
    makePageData({
        resourceData,
        getResourceLink: vi.fn().mockReturnValue({href: 'http://localhost:8443/api/events/1'}),
        ...overrides,
    });

vi.mock('../../components/events/EventTransportTab', () => ({
    EventTransportTab: ({transportLink}: {transportLink: {href: string}}) => (
        <div data-testid="transport-tab-content" data-href={transportLink.href}/>
    ),
}));

const renderPage = (pageData: UseHalPageDataReturn, initialEntry = '/events/1') => {
    vi.mocked(useHalPageData).mockReturnValue(pageData);
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0, staleTime: Infinity}}});
    (globalThis as typeof globalThis & {fetch: typeof fetch}).fetch = vi.fn().mockResolvedValue({
        ok: true,
        json: async () => ({_embedded: {registrationDtoList: []}, page: {totalElements: 0, totalPages: 0, size: 10, number: 0}}),
    });
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={[initialEntry]}>
                <EventDetailPage/>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

describe('EventDetailPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        mockNavigate.mockReset();
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined) => {
            const data = resolveDialogQueryData(url);
            return {
                data,
                isLoading: false,
                error: null,
            };
        }) as unknown as typeof useAuthorizedQuery);
    });

    describe('own registration column (review-dp01 4.4)', () => {
        const ownUrl = 'http://localhost:8443/api/events/1/registrations/member-1';
        const tpl = (title: string, method: 'PUT' | 'DELETE' = 'PUT', properties: unknown[] = []) =>
            mockHalFormsTemplate({method, title, target: ownUrl, properties: properties as never});
        const ownData = (overrides: Record<string, unknown> = {}, templates: Record<string, unknown> = {}) => ({
            ...dialogFixtures.dialogEditRegistrationData,
            registeredAt: '2025-01-02T10:00:00Z',
            category: {id: 'cat-2', name: 'M21'},
            siCardNumber: '123456',
            _templates: templates,
            ...overrides,
        });
        const withOwn = (data: Record<string, unknown>, extra: Partial<HalResponse> = {}) => {
            vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined) => ({
                data: url === ownUrl ? data : resolveDialogQueryData(url),
                isLoading: false,
                error: null,
            })) as unknown as typeof useAuthorizedQuery);
            return createMockPageData(mockEventDetailData({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1'},
                    ownRegistration: {href: ownUrl},
                },
                ...extra,
            }));
        };
        const column = () => screen.getByTestId('own-registration');

        it('shows one column when the member has no registration', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByTestId('own-registration')).not.toBeInTheDocument();
        });

        it('is hidden during inline editing', () => {
            const page = withOwn(ownData(), {_templates: {updateEvent: mockHalFormsTemplate({method: 'PUT', title: 'Upravit', properties: []})}});
            renderPage(page);
            fireEvent.click(screen.getByRole('button', {name: labels.templates.updateEvent}));
            expect(screen.queryByTestId('own-registration')).not.toBeInTheDocument();
        });

        it('opens the edit dialog from the column', async () => {
            renderPage(withOwn(ownData({}, {editRegistration: dialogFixtures.dialogEditRegistrationData._templates.editRegistration})));
            fireEvent.click(within(column()).getByRole('button', {name: labels.templates.editRegistration}));
            expect(await screen.findByLabelText(/SI čip/)).toBeInTheDocument();
        });

        it('opens the unregister confirmation from the column', async () => {
            renderPage(withOwn(ownData({}, {
                editRegistration: dialogFixtures.dialogEditRegistrationData._templates.editRegistration,
                unregisterFromEvent: tpl('Odhlásit se z akce', 'DELETE', [{name: 'reason', type: 'textarea', required: false}]),
            })));
            fireEvent.click(within(column()).getByRole('button', {name: labels.buttons.unregister}));
            expect(await screen.findByRole('dialog')).toBeInTheDocument();
            expect(screen.queryByLabelText(/SI čip/)).not.toBeInTheDocument();
        });

        it('shows "Přihlásit se" in the header and no column without a registration', () => {
            renderPage(createMockPageData(mockEventDetailData({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1'},
                    newRegistration: {href: 'http://localhost:8443/api/events/1/registrations/M001?newRegistration=true'},
                },
            })));
            expect(screen.getByRole('button', {name: labels.templates.registerForEvent})).toBeInTheDocument();
            expect(screen.queryByTestId('own-registration')).not.toBeInTheDocument();
        });
    });

    describe('tabs', () => {
        const base = 'http://localhost:8443/api/events/1';
        const registrationsLink = {href: `${base}/registrations`};
        const transportLink = {href: `${base}/transport`};
        const accommodationLink = {href: `${base}/accommodation`};
        const withLinks = (links: Record<string, unknown>, extra?: Partial<HalResponse>) => createMockPageData(mockEventDetailData({
            _links: {self: {href: base}, ...links},
            ...extra,
        }));

        it('shows no tab bar with the registrations link only', () => {
            renderPage(withLinks({registrations: registrationsLink}));
            expect(screen.queryByRole('tablist')).not.toBeInTheDocument();
            expect(screen.getByRole('table')).toBeInTheDocument();
        });

        it('shows the three tabs with "Přihlášky" selected by default', () => {
            renderPage(withLinks({registrations: registrationsLink, transport: transportLink, accommodation: accommodationLink}));
            expect(screen.getByRole('tab', {name: 'Přihlášky', selected: true})).toBeInTheDocument();
            expect(screen.getByRole('tab', {name: 'Doprava', selected: false})).toBeInTheDocument();
            expect(screen.getByRole('tab', {name: 'Ubytování', selected: false})).toBeInTheDocument();
            expect(screen.getByRole('table')).toBeInTheDocument();
            expect(screen.queryByTestId('transport-tab-content')).not.toBeInTheDocument();
        });

        it('shows no "Doprava" tab without the transport link', () => {
            renderPage(withLinks({registrations: registrationsLink, accommodation: accommodationLink}));
            expect(screen.getByRole('tab', {name: 'Přihlášky'})).toBeInTheDocument();
            expect(screen.getByRole('tab', {name: 'Ubytování'})).toBeInTheDocument();
            expect(screen.queryByRole('tab', {name: 'Doprava'})).not.toBeInTheDocument();
        });

        it('keeps the overview visible when another tab is selected', () => {
            renderPage(withLinks({registrations: registrationsLink, transport: transportLink}));
            fireEvent.click(screen.getByRole('tab', {name: 'Doprava'}));
            expect(screen.getByRole('tab', {name: 'Doprava', selected: true})).toBeInTheDocument();
            expect(screen.getByTestId('transport-tab-content')).toHaveAttribute('data-href', transportLink.href);
            expect(screen.getByText('Brno - Bystrc')).toBeInTheDocument();
            expect(screen.queryByRole('table')).not.toBeInTheDocument();
        });

        it('opens the transport tab from the address', () => {
            renderPage(withLinks({registrations: registrationsLink, transport: transportLink}), '/events/1?tab=transport');
            expect(screen.getByRole('tab', {name: 'Doprava', selected: true})).toBeInTheDocument();
            expect(screen.getByTestId('transport-tab-content')).toBeInTheDocument();
        });

        it('opens the accommodation tab from the address', () => {
            renderPage(withLinks({registrations: registrationsLink, accommodation: accommodationLink}), '/events/1?tab=accommodation');
            expect(screen.getByRole('tab', {name: 'Ubytování', selected: true})).toBeInTheDocument();
            expect(screen.queryByRole('table')).not.toBeInTheDocument();
            expect(screen.getByText(labels.events.accommodationTab.noMembers)).toBeInTheDocument();
        });

        it('falls back to "Přihlášky" when the tab in the address has no link', () => {
            renderPage(withLinks({registrations: registrationsLink, accommodation: accommodationLink}), '/events/1?tab=transport');
            expect(screen.getByRole('tab', {name: 'Přihlášky', selected: true})).toBeInTheDocument();
            expect(screen.queryByTestId('transport-tab-content')).not.toBeInTheDocument();
        });

        it('hides the tab bar during inline editing', () => {
            const updateEvent = mockHalFormsTemplate({
                method: 'PUT', target: '/api/events/1', title: 'Upravit závod',
                properties: [{name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'}],
            });
            renderPage(withLinks({registrations: registrationsLink, transport: transportLink}, {_templates: {updateEvent}}));
            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));
            expect(screen.queryByRole('tablist')).not.toBeInTheDocument();
        });

        describe('action placement', () => {
            const allLinks = {
                registrations: registrationsLink,
                transport: transportLink,
                accommodation: accommodationLink,
                registrationManagement: {href: `${base}/registration-management`},
                registeredList: {href: `${base}/registered-list`},
                transportList: {href: `${base}/transport-list`},
                'accommodation-list': {href: `${base}/accommodation-list`},
                rollCall: {href: `${base}/roll-call`},
            };
            const orisTemplates = {
                discoverOrisRegistrations: mockHalFormsTemplate({method: 'POST', title: 'Načíst přihlášky z ORIS'}),
            };
            const renderAll = (url = '/events/1') => renderPage(withLinks(allLinks, {_templates: orisTemplates}), url);

            it('offers the registration actions on the "Přihlášky" tab only', () => {
                renderAll();
                expect(screen.getByRole('link', {name: 'Správa přihlášek'})).toHaveAttribute('href', '/events/1/registration-management');
                expect(screen.getByRole('link', {name: 'Správa přihlášek'})).toHaveClass('hover:bg-surface-hover');
                expect(screen.getByRole('link', {name: 'Seznam přihlášených'})).toHaveAttribute('href', '/events/1/registered-list');
                expect(screen.getByRole('button', {name: /Načíst přihlášky z ORIS/})).toBeInTheDocument();
                expect(screen.queryByRole('link', {name: 'Seznam na dopravu'})).not.toBeInTheDocument();
                expect(screen.queryByRole('link', {name: 'Seznam pro ubytování'})).not.toBeInTheDocument();
            });

            it('offers "Seznam na dopravu" on the "Doprava" tab only', () => {
                renderAll('/events/1?tab=transport');
                expect(screen.getByRole('link', {name: 'Seznam na dopravu'})).toHaveAttribute('href', '/events/1/transport-list');
                expect(screen.queryByRole('link', {name: 'Správa přihlášek'})).not.toBeInTheDocument();
                expect(screen.queryByRole('link', {name: 'Seznam pro ubytování'})).not.toBeInTheDocument();
            });

            it('offers "Seznam pro ubytování" on the "Ubytování" tab only', () => {
                renderAll('/events/1?tab=accommodation');
                expect(screen.getByRole('link', {name: 'Seznam pro ubytování'})).toHaveAttribute('href', '/events/1/accommodation-list');
                expect(screen.queryByRole('link', {name: 'Správa přihlášek'})).not.toBeInTheDocument();
                expect(screen.queryByRole('link', {name: 'Seznam na dopravu'})).not.toBeInTheDocument();
            });

            it('keeps "Prezenčka" in the header on every tab', () => {
                renderAll('/events/1?tab=transport');
                expect(screen.getByRole('link', {name: 'Prezenčka'})).toHaveAttribute('href', '/events/1/roll-call');
            });

            it('shows the registration actions above the table when there is no tab bar', () => {
                renderPage(withLinks({
                    registrations: registrationsLink,
                    registrationManagement: allLinks.registrationManagement,
                    registeredList: allLinks.registeredList,
                }, {_templates: orisTemplates}));
                expect(screen.queryByRole('tablist')).not.toBeInTheDocument();
                expect(screen.getByRole('link', {name: 'Správa přihlášek'})).toBeInTheDocument();
                expect(screen.getByRole('link', {name: 'Seznam přihlášených'})).toBeInTheDocument();
                expect(screen.getByRole('button', {name: /Načíst přihlášky z ORIS/})).toBeInTheDocument();
            });

            it('offers none of the moved actions without their links', () => {
                renderPage(withLinks({registrations: registrationsLink}));
                expect(screen.queryByRole('link', {name: 'Správa přihlášek'})).not.toBeInTheDocument();
                expect(screen.queryByRole('link', {name: 'Seznam přihlášených'})).not.toBeInTheDocument();
                expect(screen.queryByRole('button', {name: /Načíst přihlášky z ORIS/})).not.toBeInTheDocument();
            });
        });
    });

    it('renders back link to events list', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByRole('link', {name: '← Akce'})).toHaveAttribute('href', '/events');
    });

    it('renders event name as page heading', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).toBeInTheDocument();
    });

    it('wires the event into the header and the cards', () => {
        vi.mocked(useAuthorizedQuery).mockImplementation(((url: string | undefined) => ({
            data: url === '/api/event-types'
                ? {_embedded: {eventTypeDtoList: [{id: 'type-abc', name: 'Pohárový závod', sortOrder: 1}]}}
                : resolveDialogQueryData(url),
            isLoading: false,
            error: null,
        })) as unknown as typeof useAuthorizedQuery);

        renderPage(createMockPageData(mockEventDetailData({
            eventTypeId: 'type-abc',
            memberInfo: 'Sraz v 8:00',
            sharedServicesSummary: {sharedAccommodation: {count: 5, interested: 5, missing: 0, substitutesWaiting: 0}},
        })));

        expect(screen.getByText('Pohárový závod')).toBeInTheDocument();
        expect(screen.getByText('15. 4. 2025')).toBeInTheDocument();
        expect(screen.getByText('Sraz v 8:00')).toBeInTheDocument();
        expect(screen.getByText('✔ Ubytování: zajištěno všech 5 zájemců (bez omezení)')).toBeInTheDocument();
    });

    it('shows Czech text of the error when fetch fails', () => {
        renderPage(createMockPageData(null, {error: new ApiError(500, {detail: 'Internal failure'})}));
        expect(screen.getByText('Došlo k neočekávané chybě. Zkuste to prosím znovu.')).toBeInTheDocument();
        expect(screen.queryByText(/Internal failure/)).not.toBeInTheDocument();
    });

    describe('action buttons via HAL affordances', () => {
        it.each([
            ['updateEvent', 'Upravit závod', /upravit/i],
            ['publishEvent', 'Publikovat', /publikovat/i],
            ['cancelEvent', 'Zrušit akci', /zrušit akci/i],
        ])('shows the %s button iff its template exists', (templateName, title, name) => {
            const {unmount} = renderPage(createMockPageData(mockEventDetailData({
                _templates: {[templateName]: mockHalFormsTemplate({title})},
            })));
            expect(screen.getByRole('button', {name})).toBeInTheDocument();
            unmount();

            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByRole('button', {name})).not.toBeInTheDocument();
        });

        it('shows publish and cancel buttons for a coordinator without manager-only affordances', () => {
            const data = mockEventDetailData({
                status: 'DRAFT',
                _templates: {
                    updateEvent: mockHalFormsTemplate({title: 'Upravit závod'}),
                    publishEvent: mockHalFormsTemplate({title: 'Publikovat'}),
                    cancelEvent: mockHalFormsTemplate({title: 'Zrušit akci'}),
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.getByRole('button', {name: /publikovat/i})).toBeInTheDocument();
            expect(screen.getByRole('button', {name: /zrušit akci/i})).toBeInTheDocument();
        });

        it('does not show finishEvent button even when template is present (endpoint removed)', () => {
            const data = mockEventDetailData({
                _templates: {
                    finishEvent: mockHalFormsTemplate({title: 'Dokončit'}),
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.queryByRole('button', {name: /dokončit/i})).not.toBeInTheDocument();
        });

        it('shows registerForEvent button when newRegistration link exists', () => {
            const data = mockEventDetailData({
                _templates: {
                    registerForEvent: mockHalFormsTemplate({title: 'Přihlásit se'}),
                },
                _links: {
                    ...mockEventDetailData()._links,
                    newRegistration: {href: '/api/events/evt-1/registrations/member-1?newRegistration=true'},
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.getByRole('button', {name: /přihlásit se/i})).toBeInTheDocument();
        });

    });

    describe('inline editing', () => {
        const updateEventTemplate = mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                {name: 'location', prompt: 'Místo', type: 'text', value: 'Brno - Bystrc'},
                {name: 'organizer', prompt: 'Pořadatel', type: 'text', required: true, value: 'OB Brno'},
                {name: 'websiteUrl', prompt: 'Webová stránka', type: 'url', value: 'https://obbrno.cz/zavody/jaro2025'},
                {name: 'coordinators', prompt: 'Vedoucí', type: 'UUID', multiple: true, options: {inline: []}},
            ],
        });

        it('in edit mode location and date fields are inputs with the form labels', () => {
            renderPage(createMockPageData(mockEventDetailData({_templates: {updateEvent: updateEventTemplate}})));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            const location = screen.getByLabelText(labels.eventForm.fields.location);
            const eventDate = screen.getByLabelText(new RegExp(`^${labels.eventForm.fields.eventDate}`));
            expect(location.tagName).toBe('INPUT');
            expect(location).toHaveValue('Brno - Bystrc');
            expect(eventDate.tagName).toBe('INPUT');
            expect(eventDate).toHaveValue('2025-04-15');
        });

        it('in edit mode the action buttons are hidden', () => {
            const data = mockEventDetailData({
                _templates: {
                    updateEvent: updateEventTemplate,
                    publishEvent: mockHalFormsTemplate({title: 'Publikovat'}),
                },
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByRole('button', {name: /publikovat/i})).not.toBeInTheDocument();
        });

        it('in edit mode Upravit button itself is hidden', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplate},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByRole('button', {name: /^upravit$/i})).not.toBeInTheDocument();
        });

        it('clicking Zrušit button exits edit mode and shows action buttons again', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplate},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));
            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();

            fireEvent.click(screen.getByRole('button', {name: /zrušit/i}));

            expect(screen.queryByTestId('hal-forms-display')).not.toBeInTheDocument();
            expect(screen.getByRole('button', {name: /upravit/i})).toBeInTheDocument();
        });
    });

    describe('registrations section', () => {
        const mockEventWithRegistrationsLink = (overrides?: Partial<HalResponse>) => mockEventDetailData({
            _links: {
                self: {href: 'http://localhost:8443/api/events/1'},
                registrations: {href: 'http://localhost:8443/api/events/1/registrations'},
            },
            ...overrides,
        });

        it('shows registrations section heading when registrations link is present', () => {
            renderPage(createMockPageData(mockEventWithRegistrationsLink()));
            expect(screen.getByRole('heading', {name: /přihlášky/i})).toBeInTheDocument();
        });

        it('hides registrations section when registrations link is absent (DRAFT event)', () => {
            renderPage(createMockPageData(mockEventDetailData({status: 'DRAFT'})));
            expect(screen.queryByRole('heading', {name: /přihlášky/i})).not.toBeInTheDocument();
        });

        const buildRegistrationRow = (overrides?: Record<string, unknown>) => ({
            firstName: 'Jana',
            lastName: 'Nováková',
            registrationTime: '2025-03-10T10:00:00',
            _links: {self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'}},
            ...overrides,
        });

        const renderPageWithRegistrationRows = (rows: unknown[]) => {
            const registrationsListData = {
                _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                _embedded: {registrationDtoList: rows},
                page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
            };
            vi.mocked(useAuthorizedQuery).mockImplementation((url: string | undefined) => {
                const data = url?.includes('newRegistration=true') || url?.includes('/registrations/member-1')
                    ? resolveDialogQueryData(url)
                    : registrationsListData;
                return {
                    data,
                    isLoading: false,
                    error: null,
                } as unknown as ReturnType<typeof useAuthorizedQuery>;
            });
            return renderPage(createMockPageData(mockEventWithRegistrationsLink()));
        };

        it('opens EventRegistrationDialog with prefilled values when row edit button is clicked', async () => {
            const row = buildRegistrationRow({
                _templates: {editRegistration: mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku'})},
            });
            renderPageWithRegistrationRows([row]);

            fireEvent.click(screen.getByRole('button', {name: /upravit přihlášku/i}));

            expect(screen.getByRole('dialog')).toBeInTheDocument();
            expect(await screen.findByLabelText(/SI čip/)).toBeInTheDocument();
            expect(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit})).toBeInTheDocument();
        });

        it('2.4 after successful submit dialog closes and user remains on registrations list (no navigation)', () => {
            const row = buildRegistrationRow({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                    recordTransaction: {href: 'http://localhost:8443/api/members/member-1/account'},
                },
            });
            renderPageWithRegistrationRows([row]);

            fireEvent.click(screen.getByRole('button', {name: /provést finanční transakci/i}));
            expect(screen.getByTestId('finance-transaction-dialog')).toBeInTheDocument();

            fireEvent.click(screen.getByRole('button', {name: 'close-dialog'}));

            expect(screen.queryByTestId('finance-transaction-dialog')).not.toBeInTheDocument();
            expect(mockNavigate).not.toHaveBeenCalled();
            expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).toBeInTheDocument();
        });

        it('opens FinanceTransactionDialog with the row accountLink and the event name as defaultNote', () => {
            const accountHref = 'http://localhost:8443/api/members/member-1/account';
            renderPageWithRegistrationRows([buildRegistrationRow({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                    recordTransaction: {href: accountHref},
                },
            })]);

            fireEvent.click(screen.getByRole('button', {name: /provést finanční transakci/i}));

            const dialog = screen.getByTestId('finance-transaction-dialog');
            expect(dialog).toHaveAttribute('data-account-href', accountHref);
            expect(dialog).toHaveAttribute('data-default-note', 'Jarní závod 2025');
        });
    });

    describe('shared services — inline edit checkboxes (6.1)', () => {
        const updateEventTemplateWithSharedFlags = mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                {name: 'transportMode', type: 'TransportMode', options: {inline: ['NONE', 'CLUB_BUS']}},
                {name: 'sharedAccommodationEnabled', type: 'Boolean'},
            ],
        });

        it('renders both shared-service checkboxes in edit mode when the template has the properties', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplateWithSharedFlags},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Doprava')).toBeInTheDocument();
            expect(screen.getByText('Nabídnout společné ubytování')).toBeInTheDocument();
            expect(screen.getAllByRole('checkbox')).toHaveLength(1);
        });

        it('does not render the shared-service checkboxes when the template omits the properties', () => {
            const templateWithoutSharedFlags = mockHalFormsTemplate({
                method: 'PUT',
                target: '/api/events/1',
                title: 'Upravit závod',
                properties: [
                    {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                    {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                ],
            });
            const data = mockEventDetailData({
                _templates: {updateEvent: templateWithoutSharedFlags},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('Doprava')).not.toBeInTheDocument();
            expect(screen.queryByText('Nabídnout společné ubytování')).not.toBeInTheDocument();
        });
    });

    describe('accommodation capacity', () => {
        const editTemplate = mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'sharedAccommodationEnabled', type: 'Boolean', value: 'true'},
                {name: 'accommodationCapacity', type: 'number'},
                {name: 'accommodationSubstitutes', type: 'number'},
            ],
        });

        it('offers capacity inputs in edit mode when accommodation is offered', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedAccommodationEnabled: true, _templates: {updateEvent: editTemplate},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Kapacita ubytování')).toBeInTheDocument();
            expect(screen.getByText('Počet náhradníků na ubytování')).toBeInTheDocument();
        });
    });

    describe('SI policy', () => {
        it('offers SI usage select and rental tick box in edit mode reflecting current values', () => {
            const template = mockHalFormsTemplate({
                method: 'PUT',
                target: '/api/events/1',
                title: 'Upravit závod',
                properties: [
                    {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                    {name: 'siUsage', type: 'SiUsage', required: true, options: {inline: ['NOT_USED', 'OPTIONAL', 'REQUIRED']}, value: 'REQUIRED'},
                    {name: 'siRentalAllowed', type: 'Boolean', value: 'true'},
                ],
            });
            renderPage(createMockPageData(mockEventDetailData({
                siUsage: 'REQUIRED', siRentalAllowed: true, _templates: {updateEvent: template},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Použití SI čipu')).toBeInTheDocument();
            expect(screen.getByText('Půjčení čipu povoleno')).toBeInTheDocument();
            expect(screen.getByRole('checkbox')).toBeChecked();
        });
    });

    describe('shared services — status sentences', () => {
        it('renders no summary section when sharedServicesSummary is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByText(/Doprava:/)).not.toBeInTheDocument();
            expect(screen.queryByText(/Ubytování:/)).not.toBeInTheDocument();
        });
    });

    describe('deadlines section (6.3)', () => {
        beforeEach(() => {
            vi.useFakeTimers();
            vi.setSystemTime(new Date('2025-05-09'));
        });

        afterEach(() => {
            vi.useRealTimers();
        });

        it('shows deadlines section heading when deadlines are present', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2025-03-01', '2025-04-01']})));
            expect(screen.getByText('UZÁVĚRKY PŘIHLÁŠEK')).toBeInTheDocument();
        });

        it('does not show deadlines section when deadlines is empty array', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: []})));
            expect(screen.queryByText('UZÁVĚRKY PŘIHLÁŠEK')).not.toBeInTheDocument();
        });

        it('does not show deadlines section when deadlines is absent', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: undefined})));
            expect(screen.queryByText('UZÁVĚRKY PŘIHLÁŠEK')).not.toBeInTheDocument();
        });
    });

    describe('cancelled event marking in the header (D6)', () => {
        it('drops the bottom cancellation banner and shows the reason exactly once', () => {
            const {container} = renderPage(createMockPageData(mockEventDetailData({
                status: 'CANCELLED',
                cancellationReason: 'Zrušeno kvůli počasí',
            })));

            expect(screen.getAllByText('Zrušeno kvůli počasí')).toHaveLength(1);
            // The banner was the only error-bordered Card on the page; asserting the class
            // is gone holds even though the label it carried was deleted with it.
            expect(container.querySelector('.border-danger')).not.toBeInTheDocument();
        });
    });

    describe('registerForEvent — stay on page after registration (Group 8)', () => {
        it('clicking registerForEvent opens modal but does NOT navigate away', async () => {
            const data = mockEventDetailData({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1'},
                    registrations: {href: 'http://localhost:8443/api/events/1/registrations'},
                    newRegistration: {href: 'http://localhost:8443/api/events/1/registrations/M001?newRegistration=true'},
                },
                _templates: {
                    registerForEvent: mockHalFormsTemplate({method: 'POST', title: 'Přihlásit se'}),
                },
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /přihlásit se/i}));

            expect(screen.getByRole('dialog')).toBeInTheDocument();
            expect(mockNavigate).not.toHaveBeenCalled();
            expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).toBeInTheDocument();
            expect(screen.getByRole('heading', {name: /přihlášky/i})).toBeInTheDocument();
            expect(await screen.findByLabelText(/SI čip/)).toHaveValue('1234567');
        });
    });

    describe('member info', () => {
        const memberInfoTemplate = mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                {name: 'memberInfo', prompt: 'Informace pro členy', type: 'textarea', value: 'Sraz v 8:00'},
            ],
        });

        it('hides the section when member info is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByText(labels.sections.memberInfo)).not.toBeInTheDocument();
        });

        it('hides the section when member info is empty', () => {
            renderPage(createMockPageData(mockEventDetailData({memberInfo: ''})));
            expect(screen.queryByText(labels.sections.memberInfo)).not.toBeInTheDocument();
        });

        it('offers a textarea for member info in inline edit when the template carries it', () => {
            renderPage(createMockPageData(mockEventDetailData({
                memberInfo: 'Sraz v 8:00',
                _templates: {updateEvent: memberInfoTemplate},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            const field = screen.getByRole('textbox', {name: labels.fields.memberInfo});
            expect(field).toHaveValue('Sraz v 8:00');
        });

        it('offers member info in inline edit even when the event has none yet', () => {
            renderPage(createMockPageData(mockEventDetailData({_templates: {updateEvent: memberInfoTemplate}})));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByRole('textbox', {name: labels.fields.memberInfo})).toBeInTheDocument();
        });
    });

    describe('sync status indicator (I2 task 2.2)', () => {
        it('renders SyncStatusIndicator when event._links.sync is present', () => {
            const data = mockEventDetailData({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1'},
                    sync: {href: 'http://localhost:8443/api/events/1/sync'},
                },
            });
            renderPage(createMockPageData(data));

            // Behavioural coverage of SyncStatusIndicator lives in SyncStatusIndicator.test.tsx;
            // here we only assert the indicator is mounted when the sync link is present.
            expect(screen.getByTestId('sync-error')).toBeInTheDocument();
        });

        it('does not render SyncStatusIndicator when event._links.sync is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));

            expect(screen.queryByTestId('sync-error')).not.toBeInTheDocument();
            expect(screen.queryByTestId('sync-loading')).not.toBeInTheDocument();
            expect(screen.queryByTestId(/^sync-status-/)).not.toBeInTheDocument();
        });
    });
    describe('roll-call link', () => {
        it('offers Prezenčka when event._links.rollCall is present', () => {
            const data = mockEventDetailData({
                _links: {
                    self: {href: 'http://localhost:8443/api/events/1'},
                    rollCall: {href: 'http://localhost:8443/api/events/1/roll-call'},
                },
            });
            renderPage(createMockPageData(data));

            expect(screen.getByRole('link', {name: labels.buttons.rollCall}))
                .toHaveAttribute('href', '/events/1/roll-call');
        });

        it('does not offer Prezenčka without the rollCall link', () => {
            renderPage(createMockPageData(mockEventDetailData()));

            expect(screen.queryByRole('link', {name: labels.buttons.rollCall})).not.toBeInTheDocument();
        });
    });
});
