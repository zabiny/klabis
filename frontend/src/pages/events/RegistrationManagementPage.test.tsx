import '@testing-library/jest-dom';
import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {RegistrationManagementPage} from './RegistrationManagementPage';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import {authorizedFetch} from '../../api/authorizedFetch';
import {ApiError} from '../../api/apiError';
import {ToastProvider} from '../../contexts/ToastContext';
import type {HalResponse} from '../../api';

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useIsAuthReady', () => ({useIsAuthReady: () => true}));

vi.mock('../../api/authorizedFetch', () => ({
    authorizedFetch: vi.fn(),
}));

const CATEGORY_OPTIONS = {inline: [{value: 'cat-h12', prompt: 'H12'}, {value: 'cat-h14', prompt: 'H14'}]};

const TRANSPORT_CHECKBOX = 'Chci využít společnou dopravu';

const rowUrl = (memberId: string) => `/api/events/1/registrations/${memberId}`;

const writeProperties = (extra: Array<Record<string, unknown>> = []) => [
    {name: 'siCardNumber', type: 'text'},
    {name: 'categoryId', type: 'text', options: CATEGORY_OPTIONS},
    {name: 'internalNote', type: 'text'},
    {name: 'orisNote', type: 'text'},
    ...extra,
];

const registerTemplate = (memberId: string, extra: Array<Record<string, unknown>> = []) => ({
    method: 'POST',
    target: rowUrl(memberId),
    properties: writeProperties(extra),
});

const editTemplate = (memberId: string, extra: Array<Record<string, unknown>> = []) => ({
    method: 'PUT',
    target: rowUrl(memberId),
    properties: writeProperties(extra),
});

const unregisterTemplate = (memberId: string) => ({
    method: 'DELETE',
    target: rowUrl(memberId),
    properties: [{name: 'reason', type: 'text', required: true}],
});

const unregisteredRow = (memberId: string, lastName: string, overrides: Record<string, unknown> = {}, extra: Array<Record<string, unknown>> = []) => ({
    memberId,
    firstName: 'Jan',
    lastName,
    profileSiCardNumber: '123456',
    groupFilterIds: [],
    _links: {self: {href: rowUrl(memberId)}},
    _templates: {registerForEvent: registerTemplate(memberId, extra)},
    ...overrides,
});

const registeredRow = (memberId: string, lastName: string, overrides: Record<string, unknown> = {}, extra: Array<Record<string, unknown>> = []) => ({
    memberId,
    firstName: 'Petr',
    lastName,
    groupFilterIds: [],
    registration: {
        siCardNumber: '999888',
        categoryId: 'cat-h12',
        wantsToRentSi: false,
        internalNote: 'stará poznámka',
        registeredAt: '2026-01-01T10:00:00Z',
    },
    _links: {self: {href: rowUrl(memberId)}, registration: {href: rowUrl(memberId)}},
    _templates: {
        editRegistration: editTemplate(memberId, extra),
        unregisterFromEvent: unregisterTemplate(memberId),
    },
    ...overrides,
});

const buildPage = (rows: unknown[], overrides: Record<string, unknown> = {}): HalResponse => ({
    allowedRegistrationWindow: 'REGULAR',
    deadlinePassed: false,
    transportMode: 'CLUB_BUS',
    sharedAccommodationEnabled: true,
    siRentalAllowed: true,
    groupFilters: [],
    rows,
    _links: {self: {href: '/api/events/1/registration-management'}, event: {href: '/api/events/1'}},
    ...overrides,
}) as unknown as HalResponse;

/** Where a loaded resource carries its ETag, see `api/etag.ts`. */
const taggedFrom = (path: string) => ({_etag: {value: '"v1"', path}});

const refetch = vi.fn();

const renderPage = (resource: HalResponse) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: resource, refetch}));
    const queryClient = new QueryClient({defaultOptions: {queries: {retry: false}}});
    const page = () => (
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={['/events/1/registration-management']}>
                <ToastProvider>
                    <RegistrationManagementPage/>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
    const view = render(page());
    const reload = (next: HalResponse) => {
        vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: next, refetch}));
        view.rerender(page());
    };
    return {...view, reload};
};

const okResponse = (body: unknown = {}) => ({ok: true, status: 200, headers: new Headers(), json: async () => body}) as unknown as Response;

const requestsOf = () => vi.mocked(authorizedFetch).mock.calls.map(([url, options]) => ({
    url: String(url),
    method: (options as RequestInit).method,
    body: (options as RequestInit).body ? JSON.parse((options as RequestInit).body as string) : undefined,
}));

const rowOf = (name: string) => screen.getByText(name).closest('tr') as HTMLElement;

describe('RegistrationManagementPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(authorizedFetch).mockResolvedValue(okResponse());
    });

    it('keeps the server order of rows', () => {
        renderPage(buildPage([
            unregisteredRow('m-1', 'Adámek'),
            unregisteredRow('m-2', 'Novák'),
            unregisteredRow('m-3', 'Zelený'),
        ]));

        const names = screen.getAllByTestId('registration-management-last-name').map(cell => cell.textContent);
        expect(names).toEqual(['Adámek', 'Novák', 'Zelený']);
    });

    describe('changes made meanwhile', () => {
        it('saves several changed rows, none of them compared by If-Match', async () => {
            renderPage(buildPage([
                registeredRow('m-1', 'Dvořák', taggedFrom(rowUrl('m-1'))),
                registeredRow('m-2', 'Novák', taggedFrom(rowUrl('m-2'))),
            ], taggedFrom('/api/events/1/registration-management')));
            fireEvent.change(within(rowOf('Dvořák')).getByLabelText('Kategorie'), {target: {value: 'cat-h14'}});
            fireEvent.change(within(rowOf('Novák')).getByLabelText('Kategorie'), {target: {value: 'cat-h14'}});

            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(2));
            expect(requestsOf().map(request => request.url)).toEqual([rowUrl('m-1'), rowUrl('m-2')]);
            for (const [, options] of vi.mocked(authorizedFetch).mock.calls) {
                expect((options as RequestInit).headers).not.toHaveProperty('If-Match');
            }
        });

        it.each([
            ['reloads the data after a concurrent update', '/errors/concurrent-update', 1],
            ['does not reload the data after another conflict', '/errors/conflict', 0],
        ])('%s and keeps the draft', async (_title, type, reloads) => {
            vi.mocked(authorizedFetch).mockRejectedValue(new ApiError(409, {type}));
            renderPage(buildPage([registeredRow('m-1', 'Dvořák')]));
            fireEvent.change(within(rowOf('Dvořák')).getByLabelText('Kategorie'), {target: {value: 'cat-h14'}});

            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(screen.getByRole('button', {name: 'Uložit'})).toBeEnabled());
            expect(refetch).toHaveBeenCalledTimes(reloads);
            expect(within(rowOf('Dvořák')).getByLabelText('Kategorie')).toHaveValue('cat-h14');
        });
    });

    describe('registering', () => {
        it('prefills SI card from profile, leaves category empty and registers selected member', async () => {
            renderPage(buildPage([unregisteredRow('m-1', 'Novák')]));
            const row = rowOf('Novák');

            expect(within(row).getByLabelText('SI čip')).toHaveValue('123456');
            expect(within(row).getByLabelText('Kategorie')).toHaveValue('');

            fireEvent.click(within(row).getByRole('checkbox'));
            fireEvent.change(within(row).getByLabelText('SI čip'), {target: {value: '654321'}});
            fireEvent.change(within(row).getByLabelText('Kategorie'), {target: {value: 'cat-h14'}});
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0]).toEqual({
                url: rowUrl('m-1'),
                method: 'POST',
                body: {siCardNumber: '654321', categoryId: 'cat-h14'},
            });
            await waitFor(() => expect(refetch).toHaveBeenCalled());
        });

        it('sends nothing for rows that are not selected', async () => {
            renderPage(buildPage([unregisteredRow('m-1', 'Novák')]));

            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            expect(authorizedFetch).not.toHaveBeenCalled();
        });
    });

    describe('editing', () => {
        it('shows registration values and sends PUT with changed category', async () => {
            renderPage(buildPage([registeredRow('m-1', 'Dvořák')]));
            const row = rowOf('Dvořák');

            expect(within(row).getByLabelText('SI čip')).toHaveValue('999888');
            expect(within(row).getByLabelText('Kategorie')).toHaveValue('cat-h12');
            expect(within(row).getByLabelText('Interní poznámka')).toHaveValue('stará poznámka');

            fireEvent.change(within(row).getByLabelText('Kategorie'), {target: {value: 'cat-h14'}});
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0]).toEqual({
                url: rowUrl('m-1'),
                method: 'PUT',
                body: {siCardNumber: '999888', categoryId: 'cat-h14', internalNote: 'stará poznámka'},
            });
        });

        it('does not send unchanged registered rows', () => {
            renderPage(buildPage([registeredRow('m-1', 'Dvořák')]));

            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            expect(authorizedFetch).not.toHaveBeenCalled();
        });
    });

    describe('unregistering', () => {
        it('only marks the row and sends DELETE with reason after save', async () => {
            renderPage(buildPage([registeredRow('m-1', 'Dvořák')]));
            const row = rowOf('Dvořák');

            fireEvent.click(within(row).getByRole('button', {name: 'Odhlásit'}));
            expect(authorizedFetch).not.toHaveBeenCalled();
            expect(within(row).getByText('Bude odhlášen(a)')).toBeInTheDocument();

            fireEvent.change(within(row).getByLabelText('Důvod odhlášení'), {target: {value: 'Nemoc'}});
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0]).toEqual({url: rowUrl('m-1'), method: 'DELETE', body: {reason: 'Nemoc'}});
        });

        it('does not send a row with missing required reason and shows an error on it', async () => {
            renderPage(buildPage([registeredRow('m-1', 'Dvořák')]));
            const row = rowOf('Dvořák');

            fireEvent.click(within(row).getByRole('button', {name: 'Odhlásit'}));
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            expect(await within(rowOf('Dvořák')).findByText('Zadejte důvod odhlášení')).toBeInTheDocument();
            expect(authorizedFetch).not.toHaveBeenCalled();
        });

        it('shows no reason field and sends DELETE without body when the template has no reason', async () => {
            renderPage(buildPage([registeredRow('m-1', 'Dvořák', {
                _templates: {unregisterFromEvent: {method: 'DELETE', target: rowUrl('m-1'), properties: []}},
            })]));
            const row = rowOf('Dvořák');

            fireEvent.click(within(row).getByRole('button', {name: 'Odhlásit'}));
            expect(within(row).queryByLabelText('Důvod odhlášení')).not.toBeInTheDocument();
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0]).toEqual({url: rowUrl('m-1'), method: 'DELETE', body: undefined});
        });

        it('undo removes the mark', () => {
            renderPage(buildPage([registeredRow('m-1', 'Dvořák')]));
            const row = rowOf('Dvořák');

            fireEvent.click(within(row).getByRole('button', {name: 'Odhlásit'}));
            fireEvent.click(within(row).getByRole('button', {name: 'Zrušit odhlášení'}));
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            expect(authorizedFetch).not.toHaveBeenCalled();
        });
    });

    describe('failing row', () => {
        it('saves other rows and shows the error on the failing row', async () => {
            vi.mocked(authorizedFetch).mockImplementation(async (url) => {
                if (String(url) === rowUrl('m-1')) {
                    throw new ApiError(400, {
                        type: '/errors/validation-failed',
                        fieldErrors: {categoryId: 'Kategorie je povinná'},
                    });
                }
                return okResponse();
            });
            renderPage(buildPage([unregisteredRow('m-1', 'Adámek'), unregisteredRow('m-2', 'Novák')]));

            fireEvent.click(within(rowOf('Adámek')).getByRole('checkbox'));
            fireEvent.click(within(rowOf('Novák')).getByRole('checkbox'));
            fireEvent.change(within(rowOf('Novák')).getByLabelText('Kategorie'), {target: {value: 'cat-h12'}});
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            expect(await within(rowOf('Adámek')).findByText('Kategorie: Kategorie je povinná')).toBeInTheDocument();
            expect(authorizedFetch).toHaveBeenCalledTimes(2);
            expect(within(rowOf('Novák')).queryByText('Kategorie: Kategorie je povinná')).not.toBeInTheDocument();
            expect(within(rowOf('Adámek')).getByRole('checkbox')).toBeChecked();
            await waitFor(() => expect(refetch).toHaveBeenCalled());
        });

        it('keeps the values of the failing row and discards those of the saved row', async () => {
            vi.mocked(authorizedFetch).mockImplementation(async (url) => {
                if (String(url) === rowUrl('m-1')) {
                    throw new ApiError(400, {
                        type: '/errors/validation-failed',
                        fieldErrors: {categoryId: 'Kategorie je povinná'},
                    });
                }
                return okResponse();
            });
            renderPage(buildPage([unregisteredRow('m-1', 'Adámek'), unregisteredRow('m-2', 'Novák')]));

            for (const lastName of ['Adámek', 'Novák']) {
                fireEvent.click(within(rowOf(lastName)).getByRole('checkbox'));
                fireEvent.change(within(rowOf(lastName)).getByLabelText('Kategorie'), {target: {value: 'cat-h12'}});
            }
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));
            await within(rowOf('Adámek')).findByText('Kategorie: Kategorie je povinná');

            expect(within(rowOf('Adámek')).getByLabelText('Kategorie')).toHaveValue('cat-h12');
            expect(within(rowOf('Novák')).getByRole('checkbox')).not.toBeChecked();
            expect(within(rowOf('Novák')).getByLabelText('Kategorie')).toHaveValue('');
        });

        it('keeps the failing row visible whatever the search and filters say', async () => {
            vi.mocked(authorizedFetch).mockRejectedValue(new ApiError(400, {
                type: '/errors/validation-failed',
                fieldErrors: {categoryId: 'Kategorie je povinná'},
            }));
            renderPage(buildPage(
                [unregisteredRow('m-1', 'Adámek'), unregisteredRow('m-2', 'Novák', {groupFilterIds: ['g-1']})],
                {groupFilters: [{id: 'g-1', name: 'Dorost'}]},
            ));
            fireEvent.click(within(rowOf('Adámek')).getByRole('checkbox'));
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));
            await screen.findByText('Kategorie: Kategorie je povinná');

            fireEvent.change(screen.getByLabelText('Hledat člena'), {target: {value: 'Novák'}});
            fireEvent.change(screen.getByLabelText('Skupiny'), {target: {value: 'g-1'}});
            fireEvent.click(screen.getByRole('checkbox', {name: 'Pouze přihlášení'}));

            expect(screen.getAllByTestId('registration-management-last-name').map(cell => cell.textContent))
                .toEqual(['Adámek']);
            expect(screen.getByText('Kategorie: Kategorie je povinná')).toBeInTheDocument();
        });
    });

    describe('columns', () => {
        const OPTIONAL_COLUMNS = ['SI čip', 'Půjčit čip', 'Kategorie', 'Doprava', 'Ubytování', 'Interní poznámka'];
        const only = (...names: string[]) => ({
            _templates: {registerForEvent: {method: 'POST', target: rowUrl('m-1'), properties: names.map(name => ({name, type: 'text'}))}},
        });

        it.each([
            ['SI čip', 'siCardNumber'],
            ['Půjčit čip', 'wantsToRentSi'],
            ['Kategorie', 'categoryId'],
            ['Doprava', 'transportChoice'],
            ['Ubytování', 'accommodationChoice'],
            ['Interní poznámka', 'internalNote'],
        ])('shows the %s column only when a row template has %s', (column, property) => {
            renderPage(buildPage([unregisteredRow('m-1', 'Novák', only(property))]));

            expect(screen.getByRole('columnheader', {name: column})).toBeInTheDocument();
            OPTIONAL_COLUMNS.filter(name => name !== column)
                .forEach(name => expect(screen.queryByRole('columnheader', {name})).not.toBeInTheDocument());
        });

        it('registers a member on an event without categories and SI cards, sending neither', async () => {
            renderPage(buildPage([unregisteredRow('m-1', 'Novák', only('internalNote'))]));

            fireEvent.click(within(rowOf('Novák')).getByRole('checkbox'));
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0].body).toEqual({});
        });

        it('disables the cells of a row whose template lacks the property', () => {
            renderPage(buildPage([
                unregisteredRow('m-1', 'Novák'),
                registeredRow('m-2', 'Dvořák', {_templates: {}}),
            ]));

            expect(within(rowOf('Dvořák')).getByLabelText('SI čip')).toBeDisabled();
            expect(within(rowOf('Dvořák')).getByLabelText('Kategorie')).toBeDisabled();
        });

        it('sends the transport choice made by the tick box', async () => {
            renderPage(buildPage([unregisteredRow('m-1', 'Novák', {}, [{name: 'transportChoice', type: 'checkbox'}])]));
            const row = rowOf('Novák');

            fireEvent.click(within(row).getByRole('checkbox', {name: /Vybrat/}));
            fireEvent.click(within(row).getByRole('checkbox', {name: TRANSPORT_CHECKBOX}));
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0].body).toMatchObject({transportChoice: 'WANTS_TRANSPORT'});
            expect(within(row).getByRole('checkbox', {name: TRANSPORT_CHECKBOX})).toHaveAttribute('title', TRANSPORT_CHECKBOX);
        });
    });

    describe('transport seat status', () => {
        const transport = [{name: 'transportChoice', type: 'checkbox'}];

        it.each([
            ['PLACE', 'má místo'],
            ['SUBSTITUTE', 'náhradník'],
            ['NONE', 'již není kapacita pro dopravu'],
        ])('shows %s next to the transport checkbox', (status, label) => {
            renderPage(buildPage([registeredRow('m-1', 'Novák', {
                registration: {siCardNumber: '1', transportChoice: 'WANTS_TRANSPORT', transportStatus: status},
            }, transport)]));

            expect(within(rowOf('Novák')).getByTestId('transport-seat-status')).toHaveTextContent(label);
        });

        it('shows no status when the registration has none', () => {
            renderPage(buildPage([registeredRow('m-1', 'Novák', {
                registration: {siCardNumber: '1', transportChoice: 'WANTS_TRANSPORT'},
            }, transport)]));

            expect(within(rowOf('Novák')).queryByTestId('transport-seat-status')).not.toBeInTheDocument();
        });
    });

    describe('accommodation bed status', () => {
        const accommodation = [{name: 'accommodationChoice', type: 'checkbox'}];

        it.each([
            ['PLACE', 'má místo'],
            ['SUBSTITUTE', 'náhradník'],
            ['NONE', 'již není kapacita pro ubytování'],
        ])('shows %s next to the accommodation checkbox', (status, label) => {
            renderPage(buildPage([registeredRow('m-1', 'Novák', {
                registration: {siCardNumber: '1', accommodationChoice: 'WANTS_ACCOMMODATION', accommodationStatus: status},
            }, accommodation)]));

            expect(within(rowOf('Novák')).getByTestId('accommodation-status')).toHaveTextContent(label);
        });

        it('shows no status when the registration has none', () => {
            renderPage(buildPage([registeredRow('m-1', 'Novák', {
                registration: {siCardNumber: '1', accommodationChoice: 'WANTS_ACCOMMODATION'},
            }, accommodation)]));

            expect(within(rowOf('Novák')).queryByTestId('accommodation-status')).not.toBeInTheDocument();
        });
    });

    describe('transport in a mode with cars', () => {
        const transport = [{name: 'transportChoice', type: 'checkbox'}];

        const driverProperties = [
            {name: 'transportChoice', type: 'TransportChoice', readOnly: true},
            {name: 'offeredCarSeats', type: 'number', readOnly: true},
        ];

        it('shows a driver as "nabízí auto" that cannot be changed and sends the choice and seats back', async () => {
            renderPage(buildPage([registeredRow('m-1', 'Novák', {
                registration: {siCardNumber: '1', transportChoice: 'OFFERS_CAR', offeredCarSeats: 3},
            }, driverProperties)]));

            const row = rowOf('Novák');
            expect(within(row).getByText('nabízí auto')).toBeInTheDocument();
            expect(within(row).queryByRole('checkbox', {name: TRANSPORT_CHECKBOX})).not.toBeInTheDocument();

            fireEvent.change(within(row).getByLabelText('Interní poznámka'), {target: {value: 'změna'}});
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0].body).toMatchObject({transportChoice: 'OFFERS_CAR', offeredCarSeats: 3});
        });

        it('offers no tick box for a read-only choice without a value and offers no car for it', async () => {
            renderPage(buildPage([unregisteredRow('m-1', 'Novák', {}, driverProperties)]));
            const row = rowOf('Novák');

            expect(within(row).queryByRole('checkbox', {name: TRANSPORT_CHECKBOX})).not.toBeInTheDocument();
            expect(within(row).queryByText('nabízí auto')).not.toBeInTheDocument();

            fireEvent.click(within(row).getByRole('checkbox', {name: /Vybrat/}));
            fireEvent.click(screen.getByRole('button', {name: 'Uložit'}));

            await waitFor(() => expect(authorizedFetch).toHaveBeenCalledTimes(1));
            expect(requestsOf()[0].body.transportChoice).toBe('NONE');
            expect(requestsOf()[0].body).not.toHaveProperty('offeredCarSeats');
        });

        it.each([
            ['CARPOOL', 'zatím neusazen'],
            ['COMBINED', 'zatím neusazen'],
            ['CLUB_BUS', 'již není kapacita pro dopravu'],
        ])('words the unseated passenger in mode %s', (transportMode, label) => {
            renderPage(buildPage([registeredRow('m-1', 'Novák', {
                registration: {siCardNumber: '1', transportChoice: 'WANTS_TRANSPORT', transportStatus: 'NONE'},
            }, transport)], {transportMode}));

            expect(within(rowOf('Novák')).getByTestId('transport-seat-status')).toHaveTextContent(label);
        });

        it('shows the driver of the car a passenger sits in', async () => {
            vi.mocked(authorizedFetch).mockImplementation(async (url) =>
                String(url).includes('/api/users/driver')
                    ? okResponse({firstName: 'Petr', lastName: 'Novák'})
                    : okResponse());
            renderPage(buildPage([registeredRow('m-1', 'Dvořák', {
                registration: {siCardNumber: '1', transportChoice: 'WANTS_TRANSPORT', transportStatus: 'PLACE'},
                _links: {
                    self: {href: rowUrl('m-1')}, registration: {href: rowUrl('m-1')},
                    transportDriver: {href: '/api/users/driver'},
                },
            }, transport)]));

            await waitFor(() => expect(within(rowOf('Dvořák')).getByTestId('transport-seat-status')).toHaveTextContent('auto: Petr Novák'));
        });
    });

    describe('blocked rows', () => {
        it('greys out the row, shows the reason and cannot be selected', () => {
            renderPage(buildPage([
                unregisteredRow('m-1', 'Novák', {blockedReason: 'MEMBERSHIP_FEE_SELECTION_MISSED', _templates: {}}),
            ]));
            const row = rowOf('Novák');

            expect(within(row).getByText('Člen nemá vybraný členský příspěvek')).toBeInTheDocument();
            expect(within(row).getByRole('checkbox')).toBeDisabled();
            expect(row).toHaveClass('opacity-50');
        });
    });

    describe('search and filter', () => {
        const rows = () => [
            unregisteredRow('m-1', 'Novák', {groupFilterIds: ['g-1']}),
            unregisteredRow('m-2', 'Svoboda', {firstName: 'Eva', groupFilterIds: ['g-2', 'children']}),
            unregisteredRow('m-3', 'Zelený'),
        ];
        const groupFilters = [
            {id: 'g-2', name: 'Žáci'},
            {id: 'children', name: 'Děti'},
            {id: 'g-1', name: 'Dorost'},
        ];
        const lastNames = () => screen.queryAllByTestId('registration-management-last-name').map(cell => cell.textContent);

        it('filters by name', () => {
            renderPage(buildPage(rows()));

            fireEvent.change(screen.getByLabelText('Hledat člena'), {target: {value: 'nov'}});

            expect(lastNames()).toEqual(['Novák']);
        });

        it('offers the groups of the resource in the server order', () => {
            renderPage(buildPage(rows(), {groupFilters}));

            const options = within(screen.getByLabelText('Skupiny')).getAllByRole('option');

            expect(options.map(option => option.textContent)).toEqual(['Všechny skupiny', 'Žáci', 'Děti', 'Dorost']);
        });

        it('lists only the members of the chosen group', () => {
            renderPage(buildPage(rows(), {groupFilters}));

            fireEvent.change(screen.getByLabelText('Skupiny'), {target: {value: 'children'}});
            expect(lastNames()).toEqual(['Svoboda']);

            fireEvent.change(screen.getByLabelText('Skupiny'), {target: {value: ''}});
            expect(lastNames()).toEqual(['Novák', 'Svoboda', 'Zelený']);
        });

        it('combines the group filter with the search', () => {
            renderPage(buildPage(rows(), {groupFilters}));

            fireEvent.change(screen.getByLabelText('Skupiny'), {target: {value: 'g-1'}});
            fireEvent.change(screen.getByLabelText('Hledat člena'), {target: {value: 'svo'}});

            expect(lastNames()).toEqual([]);
        });

        it('drops a chosen group that the reloaded resource no longer offers', () => {
            const {reload} = renderPage(buildPage(rows(), {groupFilters}));
            fireEvent.change(screen.getByLabelText('Skupiny'), {target: {value: 'children'}});

            reload(buildPage(rows(), {groupFilters: groupFilters.filter(group => group.id !== 'children')}));

            expect(screen.getByLabelText('Skupiny')).toHaveValue('');
            expect(lastNames()).toEqual(['Novák', 'Svoboda', 'Zelený']);
        });

        it('shows no group filter when the user has no group', () => {
            renderPage(buildPage(rows()));

            expect(screen.queryByLabelText('Skupiny')).not.toBeInTheDocument();
        });
    });

    describe('registered-only filter', () => {
        const rows = () => [
            unregisteredRow('m-1', 'Adámek', {groupFilterIds: ['g-1']}),
            registeredRow('m-2', 'Novák', {groupFilterIds: ['g-1']}),
            registeredRow('m-3', 'Zelený', {groupFilterIds: ['g-2']}),
            // an excused registration comes without the write templates
            registeredRow('m-4', 'Žák', {_templates: {}}),
        ];
        const groupFilters = [{id: 'g-1', name: 'Dorost'}, {id: 'g-2', name: 'Žáci'}];
        const lastNames = () => screen.queryAllByTestId('registration-management-last-name').map(cell => cell.textContent);
        const registeredOnly = () => screen.getByRole('checkbox', {name: 'Pouze přihlášení'});

        it('is unticked by default and lists registered and unregistered members', () => {
            renderPage(buildPage(rows()));

            expect(registeredOnly()).not.toBeChecked();
            expect(lastNames()).toEqual(['Adámek', 'Novák', 'Zelený', 'Žák']);
        });

        it('lists only registered members, excused included, when ticked', () => {
            renderPage(buildPage(rows()));

            fireEvent.click(registeredOnly());

            expect(lastNames()).toEqual(['Novák', 'Zelený', 'Žák']);
        });

        it('combines with the search and the group filter', () => {
            renderPage(buildPage(rows(), {groupFilters}));

            fireEvent.click(registeredOnly());
            fireEvent.change(screen.getByLabelText('Skupiny'), {target: {value: 'g-1'}});
            expect(lastNames()).toEqual(['Novák']);

            fireEvent.change(screen.getByLabelText('Hledat člena'), {target: {value: 'zel'}});
            expect(lastNames()).toEqual([]);
        });

        it('keeps a row marked for unregistering listed until saved', () => {
            renderPage(buildPage(rows()));

            fireEvent.click(registeredOnly());
            fireEvent.click(within(rowOf('Novák')).getByRole('button', {name: 'Odhlásit'}));

            expect(within(rowOf('Novák')).getByText('Bude odhlášen(a)')).toBeInTheDocument();
            expect(authorizedFetch).not.toHaveBeenCalled();
        });
    });

    describe('deadline warning', () => {
        it('is shown when the deadline has passed', () => {
            renderPage(buildPage([], {deadlinePassed: true}));

            expect(screen.getByText('Uzávěrka přihlášek už uplynula')).toBeInTheDocument();
        });

        it('is not shown otherwise', () => {
            renderPage(buildPage([]));

            expect(screen.queryByText('Uzávěrka přihlášek už uplynula')).not.toBeInTheDocument();
        });
    });

    it('renders rows without templates read-only', () => {
        renderPage(buildPage([registeredRow('m-1', 'Dvořák', {_templates: {}})]));
        const row = rowOf('Dvořák');

        expect(within(row).queryByRole('textbox')).not.toBeInTheDocument();
        expect(within(row).queryByRole('button', {name: 'Odhlásit'})).not.toBeInTheDocument();
    });
});
