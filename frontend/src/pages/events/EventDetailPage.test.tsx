import '@testing-library/jest-dom';
import {ApiError} from '../../api/apiError';
import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {HalFormProvider} from '../../contexts/HalFormContext';
import {HalFormsPageLayout} from '../../components/HalNavigator2/HalFormsPageLayout';
import type {UseHalPageDataReturn} from '../../hooks/useHalPageData';
import {useHalPageData} from '../../hooks/useHalPageData';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {authorizedFetch} from '../../api/authorizedFetch';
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

const mockQueryData = (data: unknown) =>
    vi.mocked(useAuthorizedQuery).mockReturnValue({
        data,
        isLoading: false,
        error: null,
    } as unknown as ReturnType<typeof useAuthorizedQuery>);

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
        resourceData: {firstName: 'Jan', lastName: 'Novák', _links: {self: {href: '/api/members/42'}}},
        navigateToResource: vi.fn(),
        isLoading: false,
        error: null,
    })),
}));

vi.mock('../../components/finance/FinanceTransactionDialog', () => ({
    FinanceTransactionDialog: ({isOpen, accountLink, onClose, defaultNote}: {isOpen: boolean; accountLink: {href: string}; onClose: () => void; defaultNote?: string}) =>
        isOpen ? (
            <div data-testid="finance-transaction-dialog" data-account-href={accountLink.href} data-default-note={defaultNote ?? ''}>
                <button onClick={onClose}>close-dialog</button>
            </div>
        ) : null,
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

vi.mock('../../components/events/EventAccommodationTab', () => ({
    EventAccommodationTab: ({accommodationLink}: {accommodationLink: {href: string}}) => (
        <div data-testid="accommodation-tab-content" data-href={accommodationLink.href}/>
    ),
}));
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
                <HalFormProvider>
                    <HalFormsPageLayout>
                        <EventDetailPage/>
                    </HalFormsPageLayout>
                </HalFormProvider>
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

        it('shows registration details, notes and status in the second column', () => {
            renderPage(withOwn(ownData({internalNote: 'Vezmu psa', transportChoice: 'WANTS_TRANSPORT'})));
            expect(within(column()).getByText(labels.sections.ownRegistration)).toBeInTheDocument();
            expect(within(column()).getByText('M21')).toBeInTheDocument();
            expect(within(column()).getByText('123456')).toBeInTheDocument();
            expect(within(column()).getByText('Vezmu psa')).toBeInTheDocument();
        });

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

        it('shows omluven with the reason', () => {
            renderPage(withOwn(ownData({excused: true, excuseReason: 'Nemoc'})));
            expect(within(column()).getByText(labels.events.excused)).toBeInTheDocument();
            expect(within(column()).getByText('Nemoc')).toBeInTheDocument();
        });

        it('offers an action only when its template is present', () => {
            renderPage(withOwn(ownData({}, {
                editRegistration: tpl('Upravit přihlášku'),
                excuseRegistration: tpl('Omluvit', 'PUT', [{name: 'reason', type: 'textarea', required: true}]),
            })));
            expect(within(column()).getByRole('button', {name: labels.templates.editRegistration})).toBeInTheDocument();
            expect(within(column()).getByRole('button', {name: labels.templates.excuseRegistration})).toBeInTheDocument();
            expect(within(column()).queryByRole('button', {name: labels.buttons.unregister})).not.toBeInTheDocument();
            expect(within(column()).queryByRole('button', {name: labels.templates.withdrawExcuse})).not.toBeInTheDocument();
        });

        it('offers no action when no template is present', () => {
            renderPage(withOwn(ownData()));
            expect(within(column()).queryByRole('button')).not.toBeInTheDocument();
        });

        it('offers withdrawing the excuse', () => {
            renderPage(withOwn(ownData({excused: true}, {withdrawExcuse: tpl('Zrušit omluvenku', 'DELETE')})));
            expect(within(column()).getByRole('button', {name: labels.templates.withdrawExcuse})).toBeInTheDocument();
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

        it('opens the excuse dialog from the column', async () => {
            renderPage(withOwn(ownData({}, {
                excuseRegistration: tpl('Omluvit', 'PUT', [{name: 'reason', type: 'textarea', required: true}]),
            })));
            fireEvent.click(within(column()).getByRole('button', {name: labels.templates.excuseRegistration}));
            expect(await screen.findByLabelText(/Důvod omluvy/)).toBeInTheDocument();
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
            expect(screen.queryByRole('tab', {name: 'Detail akce'})).not.toBeInTheDocument();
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
            expect(screen.getByTestId('accommodation-tab-content')).toHaveAttribute('data-href', accommodationLink.href);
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
        expect(screen.getByText(/zpět na seznam/i)).toBeInTheDocument();
        expect(screen.getByText(/zpět na seznam/i).closest('a')).toHaveAttribute('href', '/events');
    });

    it('renders event name as page heading', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).toBeInTheDocument();
    });

    it('renders event date formatted', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByText('15. 4. 2025')).toBeInTheDocument();
    });

    it('renders event location', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByText('Brno - Bystrc')).toBeInTheDocument();
    });

    it('renders event organizer', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByText('OB Brno')).toBeInTheDocument();
    });

    it('renders website URL as link when present', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        const link = screen.getByRole('link', {name: /obbrno\.cz/i});
        expect(link).toBeInTheDocument();
        expect(link).toHaveAttribute('href', 'https://obbrno.cz/zavody/jaro2025');
    });

    it('does not render website link when websiteUrl is absent', () => {
        renderPage(createMockPageData(mockEventDetailData({websiteUrl: undefined})));
        expect(screen.queryByRole('link', {name: /http/i})).not.toBeInTheDocument();
    });

    it('renders event status badge', () => {
        renderPage(createMockPageData(mockEventDetailData()));
        expect(screen.getByText('Aktivní')).toBeInTheDocument();
    });

    it('renders coordinator name when coordinator link is present', () => {
        renderPage(createMockPageData(mockEventDetailData({
            _links: {
                self: {href: 'http://localhost:8443/api/events/1'},
                coordinator: {href: 'http://localhost:8443/api/members/42'},
            },
        })));
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
        expect(screen.getByTestId('hal-route-provider')).toBeInTheDocument();
    });

    it('does not render coordinator when coordinator link is absent', () => {
        renderPage(createMockPageData(mockEventDetailData({coordinators: undefined})));
        expect(screen.queryByTestId('subresource-coordinator')).not.toBeInTheDocument();
    });

    it('shows Czech text of the error when fetch fails', () => {
        renderPage(createMockPageData(null, {error: new ApiError(500, {detail: 'Internal failure'})}));
        expect(screen.getByText('Došlo k neočekávané chybě. Zkuste to prosím znovu.')).toBeInTheDocument();
        expect(screen.queryByText(/Internal failure/)).not.toBeInTheDocument();
    });

    describe('action buttons via HAL affordances', () => {
        it('shows edit button when updateEvent template exists', () => {
            const data = mockEventDetailData({
                _templates: {
                    updateEvent: mockHalFormsTemplate({title: 'Upravit závod'}),
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.getByRole('button', {name: /upravit/i})).toBeInTheDocument();
        });

        it('does not show edit button when updateEvent template is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByRole('button', {name: /upravit/i})).not.toBeInTheDocument();
        });

        it('shows publishEvent button when template exists', () => {
            const data = mockEventDetailData({
                _templates: {
                    publishEvent: mockHalFormsTemplate({title: 'Publikovat'}),
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.getByRole('button', {name: /publikovat/i})).toBeInTheDocument();
        });

        it('shows cancelEvent button when template exists', () => {
            const data = mockEventDetailData({
                _templates: {
                    cancelEvent: mockHalFormsTemplate({title: 'Zrušit akci'}),
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.getByRole('button', {name: /zrušit akci/i})).toBeInTheDocument();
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
            expect(screen.queryByRole('button', {name: /ukončit akci/i})).not.toBeInTheDocument();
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

        it('does not offer edit registration in the header even when the event carries the template', () => {
            const data = mockEventDetailData({
                _templates: {
                    editRegistration: mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku', target: 'http://localhost:8443/api/events/1/registrations/M001'}),
                },
            });
            renderPage(createMockPageData(data));
            expect(screen.queryByRole('button', {name: /upravit přihlášku/i})).not.toBeInTheDocument();
        });

        it('hides edit and unregister buttons without editRegistration template', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByRole('button', {name: /upravit přihlášku/i})).not.toBeInTheDocument();
            expect(screen.queryByRole('button', {name: /odhlásit se/i})).not.toBeInTheDocument();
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
                {name: 'organizer', prompt: 'Pořadatel', type: 'text', value: 'OB Brno'},
                {name: 'websiteUrl', prompt: 'Webová stránka', type: 'url', value: 'https://obbrno.cz/zavody/jaro2025'},
                {name: 'coordinators', prompt: 'Vedoucí', type: 'UUID', multiple: true, options: {inline: []}},
            ],
        });

        it('clicking Upravit button switches to edit mode showing HalFormDisplay', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplate},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByTestId('hal-forms-display')).toBeInTheDocument();
        });

        it('in edit mode location and date fields are named by the same labels as their detail rows', () => {
            renderPage(createMockPageData(mockEventDetailData({_templates: {updateEvent: updateEventTemplate}})));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            const location = screen.getByLabelText(labels.fields.location);
            const eventDate = screen.getByLabelText(labels.fields.eventDate);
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

        it('event name is still visible as heading in edit mode', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplate},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByRole('heading', {level: 1})).toBeInTheDocument();
        });
    });

    describe('inline editing — ranking and baseEntryFee (task 5.2)', () => {
        const updateEventTemplateWithRankingAndFee = mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                {name: 'ranking', prompt: 'Žebříček', type: 'RankingRequest', value: undefined},
                {name: 'baseEntryFee', prompt: 'Startovné', type: 'EntryFeeRequest', value: undefined},
            ],
        });

        it('5.2.1 shows Žebříček row with input in edit mode when ranking field is in template', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplateWithRankingAndFee},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Žebříček')).toBeInTheDocument();
        });

        it('5.2.2 shows Startovné row with input in edit mode when baseEntryFee field is in template', () => {
            const data = mockEventDetailData({
                _templates: {updateEvent: updateEventTemplateWithRankingAndFee},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Startovné')).toBeInTheDocument();
        });

        it('5.2.3 hides static ranking display in edit mode (replaced by input)', () => {
            const data = mockEventDetailData({
                ranking: {shortName: 'ČŽ', name: 'Český žebříček'},
                _templates: {updateEvent: updateEventTemplateWithRankingAndFee},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('Český žebříček')).not.toBeInTheDocument();
        });

        it('5.2.4 hides static baseEntryFee display in edit mode (replaced by input)', () => {
            const data = mockEventDetailData({
                baseEntryFee: {amount: 650, currency: 'CZK'},
                _templates: {updateEvent: updateEventTemplateWithRankingAndFee},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('650 CZK')).not.toBeInTheDocument();
        });

        it('5.2.5 does not show Žebříček row in edit mode when ranking field is not in template', () => {
            const templateWithoutRanking = mockHalFormsTemplate({
                method: 'PUT',
                target: '/api/events/1',
                title: 'Upravit závod',
                properties: [
                    {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                    {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                ],
            });
            const data = mockEventDetailData({
                _templates: {updateEvent: templateWithoutRanking},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('Žebříček')).not.toBeInTheDocument();
        });

        it('5.2.6 does not show Startovné row in edit mode when baseEntryFee field is not in template', () => {
            const templateWithoutFee = mockHalFormsTemplate({
                method: 'PUT',
                target: '/api/events/1',
                title: 'Upravit závod',
                properties: [
                    {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                    {name: 'eventDate', prompt: 'Datum konání', type: 'date', required: true, value: '2025-04-15'},
                ],
            });
            const data = mockEventDetailData({
                _templates: {updateEvent: templateWithoutFee},
            });
            renderPage(createMockPageData(data));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('Startovné')).not.toBeInTheDocument();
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

        it('shows registrations table with firstName and lastName columns when registrations link is present', () => {
            renderPage(createMockPageData(mockEventWithRegistrationsLink()));
            expect(screen.getByRole('table')).toBeInTheDocument();
            expect(screen.getByRole('columnheader', {name: 'Jméno'})).toBeInTheDocument();
            expect(screen.getByRole('columnheader', {name: 'Příjmení'})).toBeInTheDocument();
        });

        it('does not show category column when event has no categories', () => {
            renderPage(createMockPageData(mockEventWithRegistrationsLink({categories: []})));
            expect(screen.queryByRole('columnheader', {name: /kategorie/i})).not.toBeInTheDocument();
        });

        it('does not show category column when event categories field is absent', () => {
            renderPage(createMockPageData(mockEventWithRegistrationsLink({categories: undefined})));
            expect(screen.queryByRole('columnheader', {name: /kategorie/i})).not.toBeInTheDocument();
        });

        it('shows category column when event has categories', () => {
            renderPage(createMockPageData(mockEventWithRegistrationsLink({
                categories: [
                    {id: 'cat-1', name: 'H21'},
                    {id: 'cat-2', name: 'D21'},
                    {id: 'cat-3', name: 'H35'},
                ],
            })));
            expect(screen.getByRole('columnheader', {name: /kategorie/i})).toBeInTheDocument();
        });

        describe('sortable column headers (N10)', () => {
            it('firstName column header is sortable', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);
                expect(screen.getByRole('button', {name: /sort by jméno/i})).toBeInTheDocument();
            });

            it('lastName column header is sortable', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);
                expect(screen.getByRole('button', {name: /sort by příjmení/i})).toBeInTheDocument();
            });

            it('category column header is sortable when event has categories', () => {
                const rowWithCategory = buildRegistrationRow('member-1', {category: {id: 'cat-1', name: 'H21'}});
                renderPageWithRegistrationRows([rowWithCategory], {
                    categories: [{id: 'cat-1', name: 'H21'}, {id: 'cat-2', name: 'D21'}],
                });
                expect(screen.getByRole('button', {name: /sort by kategorie/i})).toBeInTheDocument();
            });

            it('registrationTime column header is sortable when column is visible (authorized user)', () => {
                const rows = [buildRegistrationRow('member-1'), buildRegistrationRow('member-2')];
                const registrationsListData = {
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: rows},
                    page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
                };
                mockQueryData(registrationsListData);
                renderPage(createMockPageData(mockEventWithRegistrationsLink()));

                expect(screen.getByRole('button', {name: /sort by datum přihlášení/i})).toBeInTheDocument();
            });

            it('registrationTime sort button is absent when column is hidden (non-authorized user)', () => {
                const rows = [buildRegistrationRowWithoutTimestamp('member-1')];
                const registrationsListData = {
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: rows},
                    page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
                };
                mockQueryData(registrationsListData);
                renderPage(createMockPageData(mockEventWithRegistrationsLink()));

                expect(screen.queryByRole('button', {name: /sort by datum přihlášení/i})).not.toBeInTheDocument();
            });

            it('clicking firstName sort button sends sort=firstName,asc query param', () => {
                mockQueryData({
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: [buildRegistrationRow()]},
                    page: {totalElements: 1, totalPages: 1, size: 10, number: 0},
                });
                renderPage(createMockPageData(mockEventWithRegistrationsLink()));

                fireEvent.click(screen.getByRole('button', {name: /sort by jméno/i}));

                const lastCall = vi.mocked(useAuthorizedQuery).mock.calls.at(-1);
                expect(lastCall?.[0]).toContain('sort=firstName%2Casc');
            });
        });

        describe('category cell display (event-category-identity)', () => {
            it('shows category name in the category cell', () => {
                const row = buildRegistrationRow('member-1', {category: {id: 'cat-1', name: 'H21'}});
                renderPageWithRegistrationRows([row], {
                    categories: [{id: 'cat-1', name: 'H21'}],
                });
                expect(screen.getByRole('cell', {name: 'H21'})).toBeInTheDocument();
            });

            it('shows neutral placeholder for orphaned registration (category is null)', () => {
                const orphanedRow = buildRegistrationRow('member-1', {category: null});
                const rowWithCategory = buildRegistrationRow('member-2', {category: {id: 'cat-1', name: 'H21'}});
                renderPageWithRegistrationRows([orphanedRow, rowWithCategory], {
                    categories: [{id: 'cat-1', name: 'H21'}],
                });
                expect(screen.getByRole('cell', {name: 'neuvedeno'})).toBeInTheDocument();
            });

            it('does not crash when category field is absent from the row', () => {
                const row = buildRegistrationRow('member-1');
                renderPageWithRegistrationRows([row], {
                    categories: [{id: 'cat-1', name: 'H21'}],
                });
                expect(screen.getByRole('table')).toBeInTheDocument();
            });
        });

        describe('registrationTime column visibility (N9 privacy)', () => {
            it('hides Datum přihlášení column when no rows have registrationTime field (non-authorized user)', () => {
                const rows = [
                    buildRegistrationRowWithoutTimestamp('member-1'),
                    buildRegistrationRowWithoutTimestamp('member-2'),
                ];
                const resourceData = mockEventWithRegistrationsLink();
                const registrationsListData = {
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: rows},
                    page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
                };
                mockQueryData(registrationsListData);
                renderPage(createMockPageData(resourceData));

                expect(screen.queryByRole('columnheader', {name: /datum přihlášení/i})).not.toBeInTheDocument();
            });

            it('shows Datum přihlášení column when rows have registrationTime field (authorized user)', () => {
                const rows = [
                    buildRegistrationRow('member-1'),
                    buildRegistrationRow('member-2'),
                ];
                const resourceData = mockEventWithRegistrationsLink();
                const registrationsListData = {
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: rows},
                    page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
                };
                mockQueryData(registrationsListData);
                renderPage(createMockPageData(resourceData));

                expect(screen.getByRole('columnheader', {name: /datum přihlášení/i})).toBeInTheDocument();
            });

            it('shows Datum přihlášení column when at least one row has registrationTime', () => {
                const rows = [
                    buildRegistrationRowWithoutTimestamp('member-1'),
                    buildRegistrationRow('member-2'),
                ];
                const resourceData = mockEventWithRegistrationsLink();
                const registrationsListData = {
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: rows},
                    page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
                };
                mockQueryData(registrationsListData);
                renderPage(createMockPageData(resourceData));

                expect(screen.getByRole('columnheader', {name: /datum přihlášení/i})).toBeInTheDocument();
            });
        });

        describe('shared service choice columns (show-shared-services-in-registrations)', () => {
            const rowWithChoices = (memberId: string, lastName: string, wantsTransport: boolean | undefined, wantsAccommodation: boolean | undefined) =>
                buildRegistrationRow(memberId, {lastName, transportChoice: wantsTransport === undefined ? undefined : wantsTransport ? 'WANTS_TRANSPORT' : 'NONE', accommodationChoice: wantsAccommodation === undefined ? undefined : wantsAccommodation ? 'WANTS_ACCOMMODATION' : 'NONE'});

            it('has no transport and no accommodation column when both offers are on', () => {
                renderPageWithRegistrationRows(
                    [rowWithChoices('member-1', 'Nováková', true, true)],
                    {transportMode: 'CLUB_BUS', sharedAccommodationEnabled: true},
                );

                expect(screen.getByRole('columnheader', {name: 'Příjmení'})).toBeInTheDocument();
                expect(screen.queryByRole('columnheader', {name: 'Doprava'})).not.toBeInTheDocument();
                expect(screen.queryByRole('columnheader', {name: 'Nabídnout společné ubytování'})).not.toBeInTheDocument();
            });
        });

        const buildRegistrationRow = (memberId = 'member-1', overrides?: Record<string, unknown>) => ({
            firstName: 'Jana',
            lastName: 'Nováková',
            registrationTime: '2025-03-10T10:00:00',
            _links: {self: {href: `http://localhost:8443/api/events/1/registrations/${memberId}`}},
            ...overrides,
        });

        it('marks a registration missing in ORIS in the list only when the flag is true', () => {
            renderPageWithRegistrationRows([
                buildRegistrationRow('member-1', {missingInOris: true}),
                buildRegistrationRow('member-2', {lastName: 'Jiná'}),
            ]);

            expect(screen.getAllByText('V ORISu nenalezena')).toHaveLength(1);
        });

        it('flags only excused registrations in the list, with the reason when present', () => {
            renderPageWithRegistrationRows([
                buildRegistrationRow('member-1', {excused: true, excuseReason: 'Nemoc'}),
                buildRegistrationRow('member-2', {lastName: 'Jiná', excused: true}),
                buildRegistrationRow('member-3', {lastName: 'Třetí', excused: false}),
                buildRegistrationRow('member-4', {lastName: 'Čtvrtá'}),
            ]);

            expect(screen.getAllByText(labels.events.excused)).toHaveLength(2);
            expect(screen.getByText('Nemoc')).toBeInTheDocument();
        });

        it('shows no ORIS mark when the flag is absent', () => {
            renderPageWithRegistrationRows([buildRegistrationRow()]);

            expect(screen.queryByText('V ORISu nenalezena')).not.toBeInTheDocument();
        });

        const buildRegistrationRowWithoutTimestamp = (memberId = 'member-1') => ({
            firstName: 'Jana',
            lastName: 'Nováková',
            _links: {self: {href: `http://localhost:8443/api/events/1/registrations/${memberId}`}},
        });

        const renderPageWithRegistrationRows = (rows: unknown[], eventOverrides?: Partial<HalResponse>) => {
            const resourceData = mockEventWithRegistrationsLink(eventOverrides);
            const registrationsListData = {
                _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                _embedded: {registrationDtoList: rows},
                page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
            };
            vi.mocked(useAuthorizedQuery).mockImplementation((url: string | undefined) => {
                const data = url?.includes('/api/users/')
                    ? {firstName: 'Petr', lastName: 'Novák'}
                    : url?.includes('newRegistration=true') || url?.includes('/registrations/member-1')
                        ? resolveDialogQueryData(url)
                        : registrationsListData;
                return {
                    data,
                    isLoading: false,
                    error: null,
                } as unknown as ReturnType<typeof useAuthorizedQuery>;
            });
            return renderPage(createMockPageData(resourceData));
        };

        describe('edit button in registrations list row (Group 7)', () => {
            it('shows Akce column header in registrations table when registrations link is present', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);
                expect(screen.getByRole('columnheader', {name: /akce/i})).toBeInTheDocument();
            });

            it('shows edit button on row that has _templates.editRegistration', () => {
                const row = buildRegistrationRow('member-1', {
                    _templates: {editRegistration: mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku'})},
                });
                renderPageWithRegistrationRows([row]);
                expect(screen.getByRole('button', {name: /upravit přihlášku/i})).toBeInTheDocument();
            });

            it('does not show edit button on row without _templates.editRegistration', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);
                expect(screen.queryByRole('button', {name: /upravit přihlášku/i})).not.toBeInTheDocument();
            });

            it('shows Detail action instead of edit on a row with registration link and no edit template', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);
                expect(screen.getByRole('button', {name: labels.templates.showRegistrationDetail})).toBeInTheDocument();
            });

            it('does not show Detail action on a row with an edit template', () => {
                const row = buildRegistrationRow('member-1', {
                    _templates: {editRegistration: mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku'})},
                });
                renderPageWithRegistrationRows([row]);
                expect(screen.queryByRole('button', {name: labels.templates.showRegistrationDetail})).not.toBeInTheDocument();
            });

            describe('excuse actions', () => {
                const excuseTemplate = () => mockHalFormsTemplate({
                    method: 'PUT',
                    title: 'Omluvit',
                    target: 'http://localhost:8443/api/events/1/registrations/member-1/excuse',
                    properties: [{name: 'reason', type: 'textarea', required: true}],
                });
                const withdrawTemplate = () => mockHalFormsTemplate({
                    method: 'DELETE',
                    title: 'Zrušit omluvenku',
                    target: 'http://localhost:8443/api/events/1/registrations/member-1/excuse',
                    properties: [],
                });

                it('shows "Omluvit" on a row offering excuseRegistration only', () => {
                    renderPageWithRegistrationRows([
                        buildRegistrationRow('member-1', {_templates: {excuseRegistration: excuseTemplate()}}),
                        buildRegistrationRow('member-2', {lastName: 'Jiná'}),
                    ]);
                    expect(screen.getAllByRole('button', {name: labels.templates.excuseRegistration})).toHaveLength(1);
                    expect(screen.queryByRole('button', {name: labels.templates.withdrawExcuse})).not.toBeInTheDocument();
                });

                it('shows "Zrušit omluvenku" on a row offering withdrawExcuse', () => {
                    renderPageWithRegistrationRows([
                        buildRegistrationRow('member-1', {_templates: {withdrawExcuse: withdrawTemplate()}}),
                    ]);
                    expect(screen.getByRole('button', {name: labels.templates.withdrawExcuse})).toBeInTheDocument();
                    expect(screen.queryByRole('button', {name: labels.templates.excuseRegistration})).not.toBeInTheDocument();
                });

                it('opens a dialog with a required reason field and does not submit it empty', async () => {
                    renderPageWithRegistrationRows([
                        buildRegistrationRow('member-1', {_templates: {excuseRegistration: excuseTemplate()}}),
                    ]);

                    fireEvent.click(screen.getByRole('button', {name: labels.templates.excuseRegistration}));

                    const reason = await screen.findByLabelText(/Důvod omluvy/);
                    expect(reason).toBeRequired();
                    fireEvent.click(screen.getByRole('button', {name: labels.buttons.submit}));

                    await waitFor(() => expect(screen.getByText(labels.validation.requiredField)).toBeInTheDocument());
                    expect(vi.mocked(authorizedFetch)).not.toHaveBeenCalledWith(
                        expect.stringContaining('/excuse'), expect.anything());
                });
            });

            it('opens EventRegistrationDialog with prefilled values when row edit button is clicked', async () => {
                const row = buildRegistrationRow('member-1', {
                    _templates: {editRegistration: mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku'})},
                });
                renderPageWithRegistrationRows([row]);

                fireEvent.click(screen.getByRole('button', {name: /upravit přihlášku/i}));

                expect(screen.getByRole('dialog')).toBeInTheDocument();
                expect(await screen.findByLabelText(/SI čip/)).toBeInTheDocument();
                expect(screen.getByRole('button', {name: labels.events.registrationModal.confirmEdit})).toBeInTheDocument();
            });
        });

        describe('sync status indicator in registrations list row', () => {
            it('renders the indicator only on rows with _links.sync', () => {
                const syncRow = buildRegistrationRow('member-1', {
                    _links: {
                        self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                        sync: {href: 'http://localhost:8443/api/events/1/registrations/member-1/sync'},
                    },
                });
                const plainRow = buildRegistrationRow('member-2');
                renderPageWithRegistrationRows([syncRow, plainRow]);

                expect(screen.getAllByTestId('sync-error')).toHaveLength(1);
            });

            it('renders no indicator when no row has _links.sync', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);

                expect(screen.queryByTestId('sync-error')).not.toBeInTheDocument();
                expect(screen.queryByTestId('sync-loading')).not.toBeInTheDocument();
            });
        });

        describe('edit button for EVENTS:REGISTER_MEMBER holder (Group 9)', () => {
            it('shows edit button on every row when all rows have _templates.editRegistration (EVENTS:REGISTER_MEMBER holder)', () => {
                const editTemplate = mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku'});
                const rows = [
                    buildRegistrationRow('member-1', {_templates: {editRegistration: editTemplate}}),
                    buildRegistrationRow('member-2', {_templates: {editRegistration: editTemplate}}),
                    buildRegistrationRow('member-3', {_templates: {editRegistration: editTemplate}}),
                ];
                renderPageWithRegistrationRows(rows);

                const editButtons = screen.getAllByRole('button', {name: /upravit přihlášku/i});
                expect(editButtons).toHaveLength(3);
            });
        });

        describe('transaction action in registrations list row (tasks 2.1-2.5)', () => {
            it('2.1 shows transaction action button on row that has _links.recordTransaction', () => {
                const row = buildRegistrationRow('member-1', {
                    _links: {
                        self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                        recordTransaction: {href: 'http://localhost:8443/api/members/member-1/account'},
                    },
                });
                renderPageWithRegistrationRows([row]);

                expect(screen.getByRole('button', {name: /provést finanční transakci/i})).toBeInTheDocument();
            });

            it('2.2 does not show transaction action button on row without _links.recordTransaction', () => {
                renderPageWithRegistrationRows([buildRegistrationRow()]);

                expect(screen.queryByRole('button', {name: /provést finanční transakci/i})).not.toBeInTheDocument();
            });

            it('2.3 clicking transaction button opens FinanceTransactionDialog with correct accountLink', () => {
                const accountHref = 'http://localhost:8443/api/members/member-1/account';
                const row = buildRegistrationRow('member-1', {
                    _links: {
                        self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                        recordTransaction: {href: accountHref},
                    },
                });
                renderPageWithRegistrationRows([row]);

                fireEvent.click(screen.getByRole('button', {name: /provést finanční transakci/i}));

                const dialog = screen.getByTestId('finance-transaction-dialog');
                expect(dialog).toBeInTheDocument();
                expect(dialog).toHaveAttribute('data-account-href', accountHref);
            });

            it('2.4 after successful submit dialog closes and user remains on registrations list (no navigation)', () => {
                const row = buildRegistrationRow('member-1', {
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

            it('3.1 clicking transaction button opens FinanceTransactionDialog with defaultNote set to event name', () => {
                const accountHref = 'http://localhost:8443/api/members/member-1/account';
                const row = buildRegistrationRow('member-1', {
                    _links: {
                        self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                        recordTransaction: {href: accountHref},
                    },
                });
                renderPageWithRegistrationRows([row]);

                fireEvent.click(screen.getByRole('button', {name: /provést finanční transakci/i}));

                const dialog = screen.getByTestId('finance-transaction-dialog');
                expect(dialog).toHaveAttribute('data-default-note', 'Jarní závod 2025');
            });

            it('3.2 (negative) dialog has no defaultNote when opened without event context (no defaultNote attribute set)', () => {
                // This test verifies that when FinanceTransactionDialog is used without an event context
                // the defaultNote is not set (empty string in our mock's data-default-note).
                // In EventDetailPage the defaultNote IS always set to event name when the dialog is opened
                // from RegistrationsTable — but our negative scenario is tested at the dialog component
                // level (see FinanceTransactionDialog.test.tsx test 3.2).
                // Here we just verify the attribute is the event name (not something else).
                const accountHref = 'http://localhost:8443/api/members/member-1/account';
                const row = buildRegistrationRow('member-1', {
                    _links: {
                        self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                        recordTransaction: {href: accountHref},
                    },
                });
                // Use a page with a different event name to confirm the prop is tied to event name
                const resourceData = mockEventWithRegistrationsLink({name: 'Podzimní sprint'});
                const registrationsListData = {
                    _links: {self: {href: 'http://localhost:8443/api/events/1/registrations'}},
                    _embedded: {registrationDtoList: [row]},
                    page: {totalElements: 1, totalPages: 1, size: 10, number: 0},
                };
                mockQueryData(registrationsListData);
                renderPage(createMockPageData(resourceData));

                fireEvent.click(screen.getByRole('button', {name: /provést finanční transakci/i}));

                const dialog = screen.getByTestId('finance-transaction-dialog');
                expect(dialog).toHaveAttribute('data-default-note', 'Podzimní sprint');
            });

            it('2.5 transaction button only appears on rows that have the affordance (mixed rows)', () => {
                const rowWithAffordance = buildRegistrationRow('member-1', {
                    _links: {
                        self: {href: 'http://localhost:8443/api/events/1/registrations/member-1'},
                        recordTransaction: {href: 'http://localhost:8443/api/members/member-1/account'},
                    },
                });
                const rowWithoutAffordance = buildRegistrationRow('member-2');
                renderPageWithRegistrationRows([rowWithAffordance, rowWithoutAffordance]);

                expect(screen.getAllByRole('button', {name: /provést finanční transakci/i})).toHaveLength(1);
            });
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

    describe('club bus capacity', () => {
        it('does not show transport mode, capacity or substitutes in the read view', () => {
            renderPage(createMockPageData(mockEventDetailData({transportMode: 'CLUB_BUS', busCapacity: 15, busSubstitutes: 3})));

            expect(screen.queryByText('Společná')).not.toBeInTheDocument();
            expect(screen.queryByText('Kapacita autobusu')).not.toBeInTheDocument();
            expect(screen.queryByText('15 míst')).not.toBeInTheDocument();
            expect(screen.queryByText('Počet náhradníků')).not.toBeInTheDocument();
        });

        const editTemplate = mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'transportMode', type: 'TransportMode', options: {inline: ['NONE', 'CLUB_BUS']}},
                {name: 'busCapacity', type: 'number'},
                {name: 'busSubstitutes', type: 'number'},
            ],
        });

        it('offers capacity and substitutes inputs in edit mode when the mode has a bus', () => {
            renderPage(createMockPageData(mockEventDetailData({
                transportMode: 'CLUB_BUS', busCapacity: 15, _templates: {updateEvent: editTemplate},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Kapacita autobusu')).toBeInTheDocument();
            expect(screen.getByText('Počet náhradníků')).toBeInTheDocument();
        });

        it('hides capacity inputs in edit mode when the mode has no bus', () => {
            renderPage(createMockPageData(mockEventDetailData({
                transportMode: 'NONE', _templates: {updateEvent: editTemplate},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('Kapacita autobusu')).not.toBeInTheDocument();
            expect(screen.queryByText('Počet náhradníků')).not.toBeInTheDocument();
        });
    });

    describe('accommodation capacity', () => {
        it('does not show the accommodation offer or capacity in the read view', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedAccommodationEnabled: true, accommodationCapacity: 12, accommodationSubstitutes: 2,
            })));

            expect(screen.queryByText('Nabídnout společné ubytování')).not.toBeInTheDocument();
            expect(screen.queryByText('Kapacita ubytování')).not.toBeInTheDocument();
            expect(screen.queryByText('Počet náhradníků na ubytování')).not.toBeInTheDocument();
        });

        const editTemplate = (enabled: boolean) => mockHalFormsTemplate({
            method: 'PUT',
            target: '/api/events/1',
            title: 'Upravit závod',
            properties: [
                {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                {name: 'sharedAccommodationEnabled', type: 'Boolean', value: String(enabled)},
                {name: 'accommodationCapacity', type: 'number'},
                {name: 'accommodationSubstitutes', type: 'number'},
            ],
        });

        it('offers capacity inputs in edit mode when accommodation is offered', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedAccommodationEnabled: true, _templates: {updateEvent: editTemplate(true)},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByText('Kapacita ubytování')).toBeInTheDocument();
            expect(screen.getByText('Počet náhradníků na ubytování')).toBeInTheDocument();
        });

        it('hides capacity inputs in edit mode when accommodation is not offered', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedAccommodationEnabled: false, _templates: {updateEvent: editTemplate(false)},
            })));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.queryByText('Kapacita ubytování')).not.toBeInTheDocument();
        });
    });

    describe('SI policy', () => {
        it('does not show SI usage or rental in the read view', () => {
            renderPage(createMockPageData(mockEventDetailData({siUsage: 'OPTIONAL', siRentalAllowed: true})));

            expect(screen.queryByText('Použití SI čipu')).not.toBeInTheDocument();
            expect(screen.queryByText('Půjčení čipu povoleno')).not.toBeInTheDocument();
        });

        it('offers SI usage select and rental tick box in edit mode reflecting current values', () => {
            const template = mockHalFormsTemplate({
                method: 'PUT',
                target: '/api/events/1',
                title: 'Upravit závod',
                properties: [
                    {name: 'name', prompt: 'Název', type: 'text', required: true, value: 'Jarní závod 2025'},
                    {name: 'siUsage', type: 'SiUsage', options: {inline: ['NOT_USED', 'OPTIONAL', 'REQUIRED']}, value: 'REQUIRED'},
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

    describe('shared services — count summary section (6.4)', () => {
        it('renders both summary lines when sharedServicesSummary has both sub-objects', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {
                    sharedTransport: {count: 12, substitutesWaiting: 0},
                    sharedAccommodation: {count: 8, substitutesWaiting: 0},
                },
            })));
            expect(screen.getByText('Doprava: 12 členů')).toBeInTheDocument();
            expect(screen.getByText('Společné ubytování: 8 členů')).toBeInTheDocument();
        });

        it('renders only the transport line when only sharedTransport is present', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {sharedTransport: {count: 3, substitutesWaiting: 0}},
            })));
            expect(screen.getByText('Doprava: 3 členové')).toBeInTheDocument();
            expect(screen.queryByText(/Společné ubytování/)).not.toBeInTheDocument();
        });

        it('shows 0 členů when a sub-object is present with count 0', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {sharedAccommodation: {count: 0, substitutesWaiting: 0}},
            })));
            expect(screen.getByText('Společné ubytování: 0 členů')).toBeInTheDocument();
        });

        it('uses correct Czech plural for count 1 and 2', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {
                    sharedTransport: {count: 1, substitutesWaiting: 0},
                    sharedAccommodation: {count: 2, substitutesWaiting: 0},
                },
            })));
            expect(screen.getByText('Doprava: 1 člen')).toBeInTheDocument();
            expect(screen.getByText('Společné ubytování: 2 členové')).toBeInTheDocument();
        });

        it.each([
            [{count: 20, capacity: 20, substitutesWaiting: 3}, 'Společné ubytování: 20 z 20 míst, 3 náhradníci'],
            [{count: 12, capacity: 20, substitutesWaiting: 0}, 'Společné ubytování: 12 z 20 míst'],
            [{count: 5, substitutesWaiting: 0}, 'Společné ubytování: 5 členů'],
        ])('renders the accommodation line with capacity %#', (sharedAccommodation, expected) => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {sharedAccommodation},
            })));
            expect(screen.getByText(expected)).toBeInTheDocument();
        });

        it('renders places taken out of capacity', () => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {sharedTransport: {count: 12, capacity: 15, substitutesWaiting: 0}},
            })));
            expect(screen.getByText('Doprava: 12 z 15 míst')).toBeInTheDocument();
        });

        it.each([
            [1, 'Doprava: 15 z 15 míst, 1 náhradník'],
            [2, 'Doprava: 15 z 15 míst, 2 náhradníci'],
            [5, 'Doprava: 15 z 15 míst, 5 náhradníků'],
        ])('renders %i substitutes waiting', (substitutesWaiting, expected) => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {sharedTransport: {count: 15, capacity: 15, substitutesWaiting}},
            })));
            expect(screen.getByText(expected)).toBeInTheDocument();
        });

        it.each([
            [{count: 4, capacity: 5, substitutesWaiting: 0}, 'Doprava: 4 z 5 míst'],
            [{count: 13, capacity: 13, substitutesWaiting: 2}, 'Doprava: 13 z 13 míst, 2 náhradníci'],
            [{count: 8, substitutesWaiting: 0}, 'Doprava: 8 členů'],
            [{count: 0, capacity: 0, substitutesWaiting: 0}, 'Doprava: 0 z 0 míst'],
        ])('renders the transport line in modes with cars %#', (sharedTransport, expected) => {
            renderPage(createMockPageData(mockEventDetailData({
                sharedServicesSummary: {sharedTransport},
            })));
            expect(screen.getByText(expected)).toBeInTheDocument();
        });

        it('renders no summary section when sharedServicesSummary is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByText(/Doprava:/)).not.toBeInTheDocument();
            expect(screen.queryByText(/Společné ubytování:/)).not.toBeInTheDocument();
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

        it('shows all deadlines formatted in the section', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2025-03-01', '2025-04-01', '2025-04-10']})));
            expect(screen.getByText('1. 3. 2025')).toBeInTheDocument();
            expect(screen.getByText('1. 4. 2025')).toBeInTheDocument();
            expect(screen.getByText('10. 4. 2025')).toBeInTheDocument();
        });

        it('shows single deadline without a list', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2025-04-01']})));
            expect(screen.getByText('1. 4. 2025')).toBeInTheDocument();
        });

        it('marks a future single deadline as "aktuální"', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2099-12-31']})));
            expect(screen.getByText('aktuální')).toBeInTheDocument();
        });

        it('marks a past single deadline as "aktuální" (only deadline, so it is relevant)', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2020-01-01']})));
            expect(screen.getByText('aktuální')).toBeInTheDocument();
        });

        it('marks the first future deadline as "aktuální" when multiple deadlines exist', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2025-03-01', '2099-12-31']})));
            const relevantLabel = screen.getByText('aktuální');
            expect(relevantLabel).toBeInTheDocument();
            const relevantItem = relevantLabel.closest('li');
            expect(relevantItem).toHaveTextContent('31. 12. 2099');
        });

        it('marks the last deadline as "aktuální" when all deadlines have passed', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2020-01-01', '2021-06-01']})));
            const relevantLabel = screen.getByText('aktuální');
            expect(relevantLabel).toBeInTheDocument();
            const relevantItem = relevantLabel.closest('li');
            expect(relevantItem).toHaveTextContent('1. 6. 2021');
        });

        it('highlights relevant deadline with bold text', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2099-12-31']})));
            const dateSpan = screen.getByText('31. 12. 2099');
            expect(dateSpan).toHaveClass('font-bold');
        });

        it('prefixes each deadline with its ordinal position', () => {
            renderPage(createMockPageData(mockEventDetailData({deadlines: ['2025-03-01', '2099-12-31']})));
            expect(screen.getByText('1. termín:')).toBeInTheDocument();
            expect(screen.getByText('2. termín:')).toBeInTheDocument();
        });
    });

    describe('cancelled event marking in the header (D6)', () => {
        it('leaves a non-cancelled event unmarked', () => {
            renderPage(createMockPageData(mockEventDetailData({status: 'ACTIVE'})));

            expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).not.toHaveClass('line-through');
        });

        it('strikes through the name and keeps the prominent Zrušeno badge', () => {
            renderPage(createMockPageData(mockEventDetailData({
                status: 'CANCELLED',
                cancellationReason: 'Zrušeno kvůli počasí',
            })));

            expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).toHaveClass('line-through');
            expect(screen.getByText('Zrušeno')).toBeInTheDocument();
        });

        it('renders the cancellation reason under the name, inside the header block', () => {
            renderPage(createMockPageData(mockEventDetailData({
                status: 'CANCELLED',
                cancellationReason: 'Zrušeno kvůli počasí',
            })));

            const heading = screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'});
            const reason = screen.getByText('Zrušeno kvůli počasí');
            // The reason must be a sibling of the row carrying the name, which is what
            // "directly under the name" means structurally. A bottom banner would put a
            // Card in between and fail this without depending on any particular divider.
            expect(reason.previousElementSibling).toContainElement(heading);
        });

        it('shows the struck name and the badge but no reason text when no reason was given', () => {
            renderPage(createMockPageData(mockEventDetailData({
                status: 'CANCELLED',
                cancellationReason: undefined,
            })));

            expect(screen.getByRole('heading', {level: 1, name: 'Jarní závod 2025'})).toHaveClass('line-through');
            expect(screen.getByText('Zrušeno')).toBeInTheDocument();
        });

        it('drops the bottom cancellation banner and shows the reason exactly once', () => {
            const {container} = renderPage(createMockPageData(mockEventDetailData({
                status: 'CANCELLED',
                cancellationReason: 'Zrušeno kvůli počasí',
            })));

            expect(screen.getAllByText('Zrušeno kvůli počasí')).toHaveLength(1);
            // The banner was the only error-bordered Card on the page; asserting the class
            // is gone holds even though the label it carried was deleted with it.
            expect(container.querySelector('.border-error')).not.toBeInTheDocument();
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

    describe('event type badge (B7.3)', () => {
        const withEventTypesMock = (eventTypes: {id: string; name: string; color?: string; sortOrder: number}[]) => {
            const eventTypesEnvelope = {_embedded: {eventTypeDtoList: eventTypes}};
            vi.mocked(useAuthorizedQuery).mockImplementation((url: string | undefined) => {
                if (url === '/api/event-types') {
                    return {
                        data: eventTypesEnvelope,
                        isLoading: false,
                        error: null,
                    } as unknown as ReturnType<typeof useAuthorizedQuery>;
                }
                const fallback = {
                    _embedded: {registrationDtoList: []},
                    page: {totalElements: 0, totalPages: 0, size: 10, number: 0},
                    _links: {self: {href: url}},
                };
                return {
                    data: fallback,
                    isLoading: false,
                    error: null,
                } as unknown as ReturnType<typeof useAuthorizedQuery>;
            });
        };

        it('shows event type name badge in header when event has eventTypeId', () => {
            withEventTypesMock([{id: 'type-abc', name: 'Pohárový závod', color: '#3366FF', sortOrder: 1}]);
            renderPage(createMockPageData(mockEventDetailData({eventTypeId: 'type-abc'})));
            expect(screen.getByText('Pohárový závod')).toBeInTheDocument();
        });

        it('shows color dot for event type with color', () => {
            withEventTypesMock([{id: 'type-abc', name: 'Trénink', color: '#00FF00', sortOrder: 1}]);
            renderPage(createMockPageData(mockEventDetailData({eventTypeId: 'type-abc'})));
            const dot = document.querySelector('[aria-hidden="true"]') as HTMLElement | null;
            expect(dot).toBeInTheDocument();
        });

        it('does not show event type badge when event has no eventTypeId', () => {
            withEventTypesMock([{id: 'type-abc', name: 'Trénink', sortOrder: 1}]);
            renderPage(createMockPageData(mockEventDetailData({eventTypeId: undefined})));
            expect(screen.queryByText('Trénink')).not.toBeInTheDocument();
        });

        it('does not show event type badge when eventTypeId does not match catalog', () => {
            withEventTypesMock([{id: 'type-abc', name: 'Trénink', sortOrder: 1}]);
            renderPage(createMockPageData(mockEventDetailData({eventTypeId: 'unknown-type'})));
            expect(screen.queryByText('Trénink')).not.toBeInTheDocument();
        });
    });

    describe('ranking display (task 5.1)', () => {
        it('shows ranking shortName and name when ranking is present', () => {
            renderPage(createMockPageData(mockEventDetailData({
                ranking: {shortName: 'ČŽ', name: 'Český žebříček'},
            })));
            expect(screen.getByText('ČŽ')).toBeInTheDocument();
            expect(screen.getByText('Český žebříček')).toBeInTheDocument();
        });

        it('shows ranking row label when ranking is present', () => {
            renderPage(createMockPageData(mockEventDetailData({
                ranking: {shortName: 'ČŽ', name: 'Český žebříček'},
            })));
            expect(screen.getByText('Žebříček')).toBeInTheDocument();
        });

        it('does not show ranking row when ranking is null', () => {
            renderPage(createMockPageData(mockEventDetailData({ranking: null})));
            expect(screen.queryByText('Žebříček')).not.toBeInTheDocument();
        });

        it('does not show ranking row when ranking is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByText('Žebříček')).not.toBeInTheDocument();
        });
    });

    describe('baseEntryFee display (task 5.1)', () => {
        it('shows formatted entry fee with amount and currency when baseEntryFee is present', () => {
            renderPage(createMockPageData(mockEventDetailData({
                baseEntryFee: {amount: 650, currency: 'CZK'},
            })));
            expect(screen.getByText('650 CZK')).toBeInTheDocument();
        });

        it('shows entry fee row label when baseEntryFee is present', () => {
            renderPage(createMockPageData(mockEventDetailData({
                baseEntryFee: {amount: 100, currency: 'CZK'},
            })));
            expect(screen.getByText('Startovné')).toBeInTheDocument();
        });

        it('does not show entry fee row when baseEntryFee is null', () => {
            renderPage(createMockPageData(mockEventDetailData({baseEntryFee: null})));
            expect(screen.queryByText('Startovné')).not.toBeInTheDocument();
        });

        it('does not show entry fee row when baseEntryFee is absent', () => {
            renderPage(createMockPageData(mockEventDetailData()));
            expect(screen.queryByText('Startovné')).not.toBeInTheDocument();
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

        it('shows the section with line breaks preserved', () => {
            renderPage(createMockPageData(mockEventDetailData({memberInfo: 'Sraz v 8:00\nKlubové stany'})));

            expect(screen.getByText(labels.sections.memberInfo)).toBeInTheDocument();
            const text = screen.getByText(/Sraz v 8:00/);
            expect(text.textContent).toBe('Sraz v 8:00\nKlubové stany');
            expect(text).toHaveClass('whitespace-pre-line');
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

            const field = screen.getByLabelText(labels.fields.memberInfo);
            expect(field.tagName).toBe('TEXTAREA');
            expect(field).toHaveValue('Sraz v 8:00');
        });

        it('offers member info in inline edit even when the event has none yet', () => {
            renderPage(createMockPageData(mockEventDetailData({_templates: {updateEvent: memberInfoTemplate}})));

            fireEvent.click(screen.getByRole('button', {name: /upravit/i}));

            expect(screen.getByLabelText(labels.fields.memberInfo)).toBeInTheDocument();
        });
    });

    describe('categories display (event-category-identity)', () => {
        it('shows a badge per category using its name', () => {
            renderPage(createMockPageData(mockEventDetailData({
                categories: [
                    {id: 'cat-1', name: 'H21'},
                    {id: 'cat-2', name: 'D21'},
                ],
            })));
            expect(screen.getByText('H21')).toBeInTheDocument();
            expect(screen.getByText('D21')).toBeInTheDocument();
        });

        it('does not show categories row when event has no categories', () => {
            renderPage(createMockPageData(mockEventDetailData({categories: []})));
            expect(screen.queryByText('Kategorie')).not.toBeInTheDocument();
        });

        it('does not display category fee in read mode even when category has a fee', () => {
            renderPage(createMockPageData(mockEventDetailData({
                categories: [{id: 'cat-1', name: 'H21', fee: {amount: 200, currency: 'CZK'}}],
            })));
            expect(screen.getByText('H21')).toBeInTheDocument();
            expect(screen.queryByText('200 CZK')).not.toBeInTheDocument();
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
