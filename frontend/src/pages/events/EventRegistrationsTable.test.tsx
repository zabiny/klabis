import '@testing-library/jest-dom';
import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {HalRouteContext} from '../../contexts/halRouteContext.ts';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {useAuthorizedMutation, useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {createTestQueryClient, halRouteValue} from '../../__mocks__/halDialogTest.tsx';
import {createMockResponse} from '../../__mocks__/mockFetch.ts';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {labels} from '../../localization';
import type {GetEventResource} from '../../api';
import {EventRegistrationsTable} from './EventRegistrationsTable';

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn(),
    useAuthorizedMutation: vi.fn(),
}));
vi.mock('../../api/authorizedFetch', () => ({
    authorizedFetch: vi.fn(async () => createMockResponse({})),
}));
vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'})},
}));

const EVENT_HREF = 'http://localhost:8443/api/events/1';
const REGISTRATIONS_HREF = `${EVENT_HREF}/registrations`;
const memberHref = (memberId: string) => `${REGISTRATIONS_HREF}/${memberId}`;
const accountHref = 'http://localhost:8443/api/members/member-1/account';

const mutate = vi.fn();

const buildRow = (memberId = 'member-1', overrides?: Record<string, unknown>) => ({
    firstName: 'Jana',
    lastName: 'Nováková',
    registrationTime: '2025-03-10T10:00:00',
    _links: {self: {href: memberHref(memberId)}},
    ...overrides,
});

const buildRowWithoutTimestamp = (memberId = 'member-1') => ({
    firstName: 'Jana',
    lastName: 'Nováková',
    _links: {self: {href: memberHref(memberId)}},
});

const rowWithTransaction = () => buildRow('member-1', {
    _links: {self: {href: memberHref('member-1')}, recordTransaction: {href: accountHref}},
});

const editTemplate = () => mockHalFormsTemplate({method: 'PUT', title: 'Upravit přihlášku'});

const renderTable = (rows: unknown[], eventOverrides: Record<string, unknown> = {}) => {
    const listData = {
        _links: {self: {href: REGISTRATIONS_HREF}},
        _embedded: {registrationDtoList: rows},
        page: {totalElements: rows.length, totalPages: 1, size: 10, number: 0},
    };
    vi.mocked(useAuthorizedQuery).mockReturnValue(
        {data: listData, isLoading: false, error: null} as unknown as ReturnType<typeof useAuthorizedQuery>);
    const onOpenRegistrationDialog = vi.fn();
    const onOpenTransactionDialog = vi.fn();
    render(
        <QueryClientProvider client={createTestQueryClient()}>
            <ToastProvider>
                <MemoryRouter>
                    <HalRouteContext.Provider value={{
                        ...halRouteValue(listData, '/events/1'),
                        getResourceLink: () => ({href: REGISTRATIONS_HREF}),
                    }}>
                        <EventRegistrationsTable
                            event={{name: 'Jarní závod 2025', ...eventOverrides} as GetEventResource}
                            onOpenRegistrationDialog={onOpenRegistrationDialog}
                            onOpenTransactionDialog={onOpenTransactionDialog}
                        />
                    </HalRouteContext.Provider>
                </MemoryRouter>
            </ToastProvider>
        </QueryClientProvider>,
    );
    return {onOpenRegistrationDialog, onOpenTransactionDialog};
};

describe('EventRegistrationsTable', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuthorizedMutation).mockReturnValue(
            {mutate, isPending: false, error: null} as unknown as ReturnType<typeof useAuthorizedMutation>);
    });

    describe('columns', () => {
        it('shows the firstName, lastName and Akce column headers', () => {
            renderTable([buildRow()]);

            expect(screen.getByRole('table')).toBeInTheDocument();
            expect(screen.getByRole('columnheader', {name: 'Jméno'})).toBeInTheDocument();
            expect(screen.getByRole('columnheader', {name: 'Příjmení'})).toBeInTheDocument();
            expect(screen.getByRole('columnheader', {name: /akce/i})).toBeInTheDocument();
        });

        it.each([
            ['empty', []],
            ['absent', undefined],
        ])('does not show the category column when event categories are %s', (_case, categories) => {
            // no rows: hideEmptyColumns would otherwise hide the column whatever the event says
            renderTable([], {categories});

            expect(screen.queryByRole('columnheader', {name: /kategorie/i})).not.toBeInTheDocument();
        });

        it('shows the category column when event has categories', () => {
            renderTable([], {
                categories: [{id: 'cat-1', name: 'H21'}, {id: 'cat-2', name: 'D21'}, {id: 'cat-3', name: 'H35'}],
            });

            expect(screen.getByRole('columnheader', {name: /kategorie/i})).toBeInTheDocument();
        });

        it.each([
            ['no row has', [buildRowWithoutTimestamp('member-1'), buildRowWithoutTimestamp('member-2')], false],
            ['all rows have', [buildRow('member-1'), buildRow('member-2')], true],
            ['at least one row has', [buildRowWithoutTimestamp('member-1'), buildRow('member-2')], true],
        ])('decides the registration time column when %s registrationTime', (_case, rows, visible) => {
            renderTable(rows);

            expect(screen.queryByRole('columnheader', {name: /datum přihlášení/i}) !== null).toBe(visible);
        });
    });

    describe('sorting', () => {
        it('offers sorting by last name', () => {
            renderTable([buildRow()]);

            expect(screen.getByRole('button', {name: 'Příjmení'})).toBeInTheDocument();
        });

        it('offers sorting by category when event has categories', () => {
            renderTable([buildRow('member-1', {category: {id: 'cat-1', name: 'H21'}})], {
                categories: [{id: 'cat-1', name: 'H21'}, {id: 'cat-2', name: 'D21'}],
            });

            expect(screen.getByRole('button', {name: 'Kategorie'})).toBeInTheDocument();
        });

        it('offers sorting by registration time when the column is visible', () => {
            renderTable([buildRow('member-1'), buildRow('member-2')]);

            expect(screen.getByRole('button', {name: 'Datum přihlášení'})).toBeInTheDocument();
        });

        it('offers no sorting by registration time when the column is hidden', () => {
            renderTable([buildRowWithoutTimestamp()]);

            expect(screen.queryByRole('button', {name: 'Datum přihlášení'})).not.toBeInTheDocument();
        });

        it('requests sort=firstName,asc after clicking the first name header', () => {
            renderTable([buildRow()]);

            fireEvent.click(screen.getByRole('button', {name: 'Jméno'}));

            expect(vi.mocked(useAuthorizedQuery).mock.calls.at(-1)?.[0]).toContain('sort=firstName%2Casc');
        });
    });

    describe('cells', () => {
        it('shows the category name in the category cell', () => {
            renderTable([buildRow('member-1', {category: {id: 'cat-1', name: 'H21'}})], {
                categories: [{id: 'cat-1', name: 'H21'}],
            });

            expect(screen.getByRole('cell', {name: 'H21'})).toBeInTheDocument();
        });

        it('shows a neutral placeholder for an orphaned registration (category is null)', () => {
            renderTable([
                buildRow('member-1', {category: null}),
                buildRow('member-2', {category: {id: 'cat-1', name: 'H21'}}),
            ], {categories: [{id: 'cat-1', name: 'H21'}]});

            expect(screen.getByRole('cell', {name: 'neuvedeno'})).toBeInTheDocument();
        });

        it('does not crash when the category field is absent from the row', () => {
            renderTable([buildRow()], {categories: [{id: 'cat-1', name: 'H21'}]});

            expect(screen.getByRole('table')).toBeInTheDocument();
        });

        it('marks a registration missing in ORIS only when the flag is true', () => {
            renderTable([
                buildRow('member-1', {missingInOris: true}),
                buildRow('member-2', {lastName: 'Jiná'}),
            ]);

            expect(screen.getAllByText('V ORISu nenalezena')).toHaveLength(1);
        });

        it('flags only excused registrations in the list, with the reason when present', () => {
            renderTable([
                buildRow('member-1', {excused: true, excuseReason: 'Nemoc'}),
                buildRow('member-2', {lastName: 'Jiná', excused: true}),
                buildRow('member-3', {lastName: 'Třetí', excused: false}),
                buildRow('member-4', {lastName: 'Čtvrtá'}),
            ]);

            expect(screen.getAllByText(labels.events.excused)).toHaveLength(2);
            expect(screen.getByText('Nemoc')).toBeInTheDocument();
        });

        it('renders the sync indicator only on rows with _links.sync', () => {
            renderTable([
                buildRow('member-1', {
                    _links: {self: {href: memberHref('member-1')}, sync: {href: `${memberHref('member-1')}/sync`}},
                }),
                buildRow('member-2'),
            ]);

            expect(screen.getAllByTestId('sync-error')).toHaveLength(1);
        });

        it('renders no sync indicator when no row has _links.sync', () => {
            renderTable([buildRow()]);

            expect(screen.queryByTestId('sync-error')).not.toBeInTheDocument();
            expect(screen.queryByTestId('sync-loading')).not.toBeInTheDocument();
        });
    });

    describe('row actions', () => {
        it('keeps the row actions in the list items on a small screen', () => {
            const matchMedia = vi.spyOn(window, 'matchMedia').mockReturnValue(
                {matches: true, addEventListener: vi.fn(), removeEventListener: vi.fn()} as unknown as MediaQueryList);

            renderTable([buildRow()]);

            expect(screen.queryByRole('table')).not.toBeInTheDocument();
            expect(screen.getByRole('button', {name: labels.templates.showRegistrationDetail})).toBeInTheDocument();
            matchMedia.mockRestore();
        });

        it('shows Detail instead of edit on a row with a registration link and no edit template', () => {
            renderTable([buildRow()]);

            expect(screen.getByRole('button', {name: labels.templates.showRegistrationDetail})).toBeInTheDocument();
            expect(screen.queryByRole('button', {name: /upravit přihlášku/i})).not.toBeInTheDocument();
        });

        it('does not show the Detail action on a row with an edit template', () => {
            renderTable([buildRow('member-1', {_templates: {editRegistration: editTemplate()}})]);

            expect(screen.queryByRole('button', {name: labels.templates.showRegistrationDetail})).not.toBeInTheDocument();
        });

        it('shows the edit button on every row that offers editRegistration', () => {
            renderTable(['member-1', 'member-2', 'member-3'].map(
                (memberId) => buildRow(memberId, {_templates: {editRegistration: editTemplate()}})));

            expect(screen.getAllByRole('button', {name: /upravit přihlášku/i})).toHaveLength(3);
        });

        it('shows the transaction button only on rows with _links.recordTransaction', () => {
            renderTable([rowWithTransaction(), buildRow('member-2')]);

            expect(screen.getAllByRole('button', {name: /provést finanční transakci/i})).toHaveLength(1);
        });

        it('hands the account link to the page when the transaction button is clicked', () => {
            const {onOpenTransactionDialog} = renderTable([rowWithTransaction()]);

            fireEvent.click(screen.getByRole('button', {name: /provést finanční transakci/i}));

            expect(onOpenTransactionDialog).toHaveBeenCalledWith({href: accountHref});
        });
    });

    describe('excuse actions', () => {
        const excuseTemplate = () => mockHalFormsTemplate({
            method: 'PUT',
            title: 'Omluvit',
            target: `${memberHref('member-1')}/excuse`,
            properties: [{name: 'reason', type: 'textarea', required: true}],
        });
        const withdrawTemplate = () => mockHalFormsTemplate({
            method: 'DELETE',
            title: 'Zrušit omluvenku',
            target: `${memberHref('member-1')}/excuse`,
            properties: [],
        });

        it('shows "Omluvit" on a row offering excuseRegistration only', () => {
            renderTable([
                buildRow('member-1', {_templates: {excuseRegistration: excuseTemplate()}}),
                buildRow('member-2', {lastName: 'Jiná'}),
            ]);

            expect(screen.getAllByRole('button', {name: labels.templates.excuseRegistration})).toHaveLength(1);
            expect(screen.queryByRole('button', {name: labels.templates.withdrawExcuse})).not.toBeInTheDocument();
        });

        it('shows "Zrušit omluvenku" on a row offering withdrawExcuse', () => {
            renderTable([buildRow('member-1', {_templates: {withdrawExcuse: withdrawTemplate()}})]);

            expect(screen.getByRole('button', {name: labels.templates.withdrawExcuse})).toBeInTheDocument();
            expect(screen.queryByRole('button', {name: labels.templates.excuseRegistration})).not.toBeInTheDocument();
        });

        it('opens a dialog with a required reason field and does not submit it empty', async () => {
            renderTable([buildRow('member-1', {_templates: {excuseRegistration: excuseTemplate()}})]);

            fireEvent.click(screen.getByRole('button', {name: labels.templates.excuseRegistration}));

            const reason = await screen.findByLabelText(/Důvod omluvy/);
            expect(reason).toBeRequired();
            const submit = within(screen.getByRole('dialog')).getByRole('button', {name: 'Omluvit'});
            fireEvent.click(submit);

            await waitFor(() => expect(screen.getByText(labels.validation.requiredField)).toBeInTheDocument());
            expect(mutate).not.toHaveBeenCalled();

            fireEvent.change(reason, {target: {value: 'Nemoc'}});
            fireEvent.click(submit);

            await waitFor(() => expect(mutate).toHaveBeenCalled());
        });
    });
});
