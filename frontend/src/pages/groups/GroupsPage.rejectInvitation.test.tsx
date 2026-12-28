import '@testing-library/jest-dom';
import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {GroupsPage} from './GroupsPage';
import {useHalPageData} from '../../hooks/useHalPageData';
import {HalFormProvider} from '../../contexts/HalFormContext.tsx';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {createTestQueryClient, stubFetch} from '../../__mocks__/halDialogTest';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {makePageData} from '../../__mocks__/pageData';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const rejectTemplate = mockHalFormsTemplate({
    target: '/api/groups/group-1/invitations/inv-1/reject',
    properties: [{name: 'reason', type: 'textarea', required: false}],
});

const invitation = (overrides?: Record<string, unknown>) => ({
    groupId: 'group-1',
    groupName: 'Závoďáci',
    invitationId: 'inv-1',
    invitedBy: 'owner-1',
    invitedByName: 'Petr Svoboda',
    owners: ['Petr Svoboda', 'Jana Nováková'],
    delegatedAuthorities: [],
    _links: {
        accept: {href: '/api/groups/group-1/invitations/inv-1/accept'},
        reject: {href: '/api/groups/group-1/invitations/inv-1/reject'},
    },
    _templates: {rejectInvitation: rejectTemplate},
    ...overrides,
});

const renderPage = (invitations: unknown[]) => {
    const groupsResource = {
        _links: {self: {href: '/api/groups'}},
        _embedded: {groupSummaryResponseList: []},
        page: {size: 10, totalElements: 0, totalPages: 0, number: 0},
    };
    vi.mocked(useHalPageData).mockReturnValue(makePageData({resourceData: groupsResource}));
    const {fetchSpy, writeCalls} = stubFetch((url) => {
        if (url.includes('/api/invitations/pending')) {
            return {
                _links: {self: {href: '/api/invitations/pending'}},
                _embedded: {pendingInvitationResponseList: invitations},
            };
        }
        return groupsResource;
    });
    render(
        <QueryClientProvider client={createTestQueryClient()}>
            <MemoryRouter initialEntries={['/groups']}>
                <ToastProvider><HalFormProvider><GroupsPage/></HalFormProvider></ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
    return {fetchSpy, writeCalls};
};

describe('GroupsPage - pending invitation', () => {
    afterEach(() => vi.unstubAllGlobals());

    it('shows who invited the member and the owners of the group', async () => {
        renderPage([invitation()]);

        expect(await screen.findByText(/Pozval\(a\): Petr Svoboda/)).toBeInTheDocument();
        expect(screen.getByText(/Správci skupiny: Petr Svoboda, Jana Nováková/)).toBeInTheDocument();
    });

    it('hides the reject button when the server does not offer the template', async () => {
        renderPage([invitation({_templates: undefined})]);

        await screen.findByText('Závoďáci');
        expect(screen.queryByRole('button', {name: /odmítnout/i})).not.toBeInTheDocument();
    });

    it('opens the reject dialog with the optional reason field and sends nothing until submitted', async () => {
        const user = userEvent.setup();
        const {writeCalls} = renderPage([invitation()]);

        await user.click(await screen.findByRole('button', {name: /odmítnout/i}));

        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Odmítnout pozvánku');
        expect(screen.getByRole('textbox', {name: 'Důvod odmítnutí (volitelné)'})).toBeInTheDocument();
        expect(writeCalls()).toHaveLength(0);
    });

    it('rejects with the entered reason', async () => {
        const user = userEvent.setup();
        const {writeCalls} = renderPage([invitation()]);

        await user.click(await screen.findByRole('button', {name: /odmítnout/i}));
        await user.type(await screen.findByRole('textbox', {name: /důvod/i}), 'Nemám čas');
        await user.click(within(screen.getByRole('dialog')).getByRole('button', {name: 'Odmítnout pozvánku'}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        const [url, init] = writeCalls()[0] as [string, RequestInit];
        expect(url).toBe('/api/groups/group-1/invitations/inv-1/reject');
        expect(init.method).toBe('POST');
        expect(JSON.parse(init.body as string)).toEqual({reason: 'Nemám čas'});
    });

    it('rejects without a reason', async () => {
        const user = userEvent.setup();
        const {writeCalls} = renderPage([invitation()]);

        await user.click(await screen.findByRole('button', {name: /odmítnout/i}));
        await user.click(await within(await screen.findByRole('dialog')).findByRole('button', {name: 'Odmítnout pozvánku'}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        const [url, init] = writeCalls()[0] as [string, RequestInit];
        expect(url).toBe('/api/groups/group-1/invitations/inv-1/reject');
        expect(init.method).toBe('POST');
        expect(JSON.parse((init.body as string) || '{}').reason ?? '').toBe('');
    });
});
