import '@testing-library/jest-dom';
import {screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {GroupDetailPage} from './GroupDetailPage';
import {vi} from 'vitest';
import type {HalResponse} from '../../api';
import {stubFetch} from '../../__mocks__/halDialogTest';
import {
    confirmTemplate,
    memberOptionsResponse,
    memberPickerTemplate,
    renderDetailPage,
} from '../../__mocks__/halGroupPageTest';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

vi.mock('../../contexts/HalRouteContext.tsx', () => ({
    HalRouteProvider: ({children}: {children: React.ReactNode}) => <>{children}</>,
}));

vi.mock('../../contexts/authContext.ts', () => ({
    useAuth: () => ({getUser: () => ({memberId: null})}),
}));

vi.mock('../../contexts/halRouteContext.ts', async (importOriginal) => ({
    ...(await importOriginal<object>()),
    useHalRoute: vi.fn(() => ({
        resourceData: {firstName: 'Jana', lastName: 'Nováková', registrationNumber: 'ZBM9500', _links: {self: {href: '/api/members/member-1'}}},
        navigateToResource: vi.fn(),
        isLoading: false,
        error: null,
    })),
}));

const renderPage = (resourceData: HalResponse | null, options: {isLoading?: boolean; error?: Error | null} = {}) =>
    renderDetailPage(<GroupDetailPage/>, resourceData, {pathname: '/groups/group-1', ...options});

const buildGroupDetail = (overrides?: Record<string, unknown>): HalResponse => ({
    id: 'group-1',
    name: 'Testovací skupina',
    owners: [],
    members: [],
    pendingInvitations: [],
    _links: {self: {href: '/api/groups/group-1'}},
    ...overrides,
});

const buildOwner = (overrides?: Record<string, unknown>) => ({
    memberId: 'owner-1',
    firstName: 'Olga',
    lastName: 'Ownerová',
    _links: {member: {href: '/api/members/owner-1'}},
    ...overrides,
});

const buildMember = (overrides?: Record<string, unknown>) => ({
    memberId: 'member-1',
    firstName: 'Petr',
    lastName: 'Svoboda',
    joinedAt: '2025-01-15T00:00:00Z',
    _links: {
        self: {href: '/api/groups/group-1/members/member-1'},
        member: {href: '/api/members/member-1'},
    },
    ...overrides,
});

const buildPendingInvitation = (overrides?: Record<string, unknown>) => ({
    groupId: 'group-1',
    groupName: 'Testovací skupina',
    invitationId: 'inv-1',
    invitedBy: 'owner-1',
    firstName: 'Iva',
    lastName: 'Pozvaná',
    _links: {
        self: {href: '/api/groups/group-1/invitations/inv-1'},
        accept: {href: '/api/groups/group-1/invitations/inv-1/accept'},
        reject: {href: '/api/groups/group-1/invitations/inv-1/reject'},
        invitedMember: {href: '/api/members/member-2'},
    },
    ...overrides,
});

const inviteMembersTemplate = () => mockHalFormsTemplate({
    title: 'Pozvat člena',
    method: 'POST',
    target: '/api/groups/group-1/invitations',
    properties: [{
        name: 'memberIds',
        prompt: 'Členové',
        type: 'MemberId',
        multi: true,
        required: true,
        options: {link: {href: '/api/members/options'}},
    }],
});

describe('GroupDetailPage', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch(memberOptionsResponse));
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('renders group name as page heading', () => {
        renderPage(buildGroupDetail({name: 'Závoďáci'}));
        expect(screen.getByRole('heading', {level: 1, name: 'Závoďáci'})).toBeInTheDocument();
    });

    it('renders back link to /groups', () => {
        renderPage(buildGroupDetail());
        const backLink = screen.getByRole('link', {name: /zpět na seznam/i});
        expect(backLink).toHaveAttribute('href', '/groups');
    });

    it('renders "Členové" section heading', () => {
        renderPage(buildGroupDetail());
        expect(screen.getByText('ČLENOVÉ')).toBeInTheDocument();
    });

    it('renders owners section when owners exist', () => {
        const resourceData = buildGroupDetail({
            owners: [buildOwner()],
        });
        renderPage(resourceData);
        expect(screen.getByText('SPRÁVCI')).toBeInTheDocument();
    });

    it('renders owner name from the group detail', () => {
        const resourceData = buildGroupDetail({
            owners: [buildOwner()],
        });
        renderPage(resourceData);
        expect(screen.getByText('Olga Ownerová')).toBeInTheDocument();
    });

    it('falls back to the linked member when an owner has no names', () => {
        const resourceData = buildGroupDetail({
            owners: [buildOwner({firstName: undefined, lastName: undefined})],
        });
        renderPage(resourceData);
        expect(screen.getByText(/Jana Nováková/)).toBeInTheDocument();
    });

    it('does not render owners section when owners list is empty', () => {
        renderPage(buildGroupDetail({owners: []}));
        expect(screen.queryByText('SPRÁVCI')).not.toBeInTheDocument();
    });

    it('shows "edit name" button when updateGroup template exists', () => {
        const resourceData = buildGroupDetail({
            _templates: {updateGroup: mockHalFormsTemplate({title: 'Upravit název', method: 'PATCH'})},
        });
        renderPage(resourceData);
        expect(screen.getByRole('button', {name: /upravit název/i})).toBeInTheDocument();
    });

    it('does not show "edit name" button when updateGroup template is absent', () => {
        renderPage(buildGroupDetail());
        expect(screen.queryByRole('button', {name: /upravit název/i})).not.toBeInTheDocument();
    });

    it('clicking "edit name" button shows inline form', async () => {
        const resourceData = buildGroupDetail({
            _templates: {updateGroup: mockHalFormsTemplate({title: 'Upravit název', method: 'PATCH'})},
        });
        renderPage(resourceData);
        await userEvent.click(screen.getByRole('button', {name: /upravit název/i}));
        expect(await screen.findByRole('button', {name: /uložit změny/i})).toBeInTheDocument();
    });

    describe('delegated permissions', () => {
        it('shows the permissions owners hold over members', () => {
            renderPage(buildGroupDetail({delegatedAuthorities: ['MEMBERS:EDIT_PROFILE']}));
            expect(screen.getByText('Vlastníci skupiny (i budoucí) mohou: Úprava údajů člena')).toBeInTheDocument();
        });

        it('states that owners gain nothing when no permission is delegated', () => {
            renderPage(buildGroupDetail({delegatedAuthorities: []}));
            expect(screen.getByText('Vlastníci skupiny nad členy nezískávají žádná oprávnění.')).toBeInTheDocument();
        });

        it('shows the delegated permissions read-only inside the edit form', async () => {
            const resourceData = buildGroupDetail({
                delegatedAuthorities: ['MEMBERS:EDIT_PROFILE'],
                _templates: {updateGroup: mockHalFormsTemplate({title: 'Upravit název', method: 'PATCH'})},
            });
            renderPage(resourceData);
            expect(screen.queryByTestId('delegated-authorities-readonly')).not.toBeInTheDocument();

            await userEvent.click(screen.getByRole('button', {name: /upravit název/i}));

            const readOnly = screen.getByTestId('delegated-authorities-readonly');
            expect(readOnly).toHaveTextContent('Úprava údajů člena');
            expect(readOnly.querySelector('input')).toBeNull();
        });
    });

    describe('inviting as a delegated permission', () => {
        it('does not render the removed "members may invite" setting', () => {
            renderPage(buildGroupDetail({
                _templates: {updateGroup: mockHalFormsTemplate({title: 'Upravit název', method: 'PATCH'})},
            }));

            expect(screen.queryByTestId('members-may-invite-notice')).not.toBeInTheDocument();
            expect(screen.queryByTestId('members-may-invite-readonly')).not.toBeInTheDocument();
        });

        it('states that members may invite when the group delegates GROUPS:INVITATIONS', () => {
            renderPage(buildGroupDetail({delegatedAuthorities: ['GROUPS:INVITATIONS']}));

            const notice = screen.getByTestId('delegated-authorities-notice');
            expect(notice).toHaveTextContent('Členové skupiny smí zvát další.');
            expect(notice).not.toHaveTextContent('Vlastníci skupiny (i budoucí) mohou: Zvaní do skupiny');
        });

        it('offers "Pozvat člena" to a member when the backend sends the inviteMember template', () => {
            renderPage(buildGroupDetail({
                _templates: {inviteMember: mockHalFormsTemplate({title: 'Pozvat člena', method: 'POST'})},
            }));
            expect(screen.getByRole('button', {name: /pozvat člena/i})).toBeInTheDocument();
        });

        it('lets a member cancel an invitation the backend marks as cancellable', () => {
            renderPage(buildGroupDetail({
                pendingInvitations: [buildPendingInvitation({
                    _templates: {cancelInvitation: mockHalFormsTemplate({title: 'Zrušit pozvánku', method: 'DELETE'})},
                })],
            }));

            expect(screen.getByRole('button', {name: /zrušit pozvánku/i})).toBeInTheDocument();
        });
    });

    it('shows "Přidat člena" button when addGroupMember template exists', () => {
        const resourceData = buildGroupDetail({
            _templates: {addGroupMember: mockHalFormsTemplate({title: 'Přidat člena', method: 'POST'})},
        });
        renderPage(resourceData);
        expect(screen.getByRole('button', {name: /přidat člena/i})).toBeInTheDocument();
    });

    it('does not show "Přidat člena" button when addGroupMember template is absent', () => {
        renderPage(buildGroupDetail());
        expect(screen.queryByRole('button', {name: /přidat člena/i})).not.toBeInTheDocument();
    });

    it('clicking "Přidat člena" opens dialog titled "Přidat člena"', async () => {
        const resourceData = buildGroupDetail({
            _templates: {addGroupMember: memberPickerTemplate({title: 'Přidat člena'})},
        });
        renderPage(resourceData);
        await userEvent.click(screen.getByRole('button', {name: /přidat člena/i}));
        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Přidat člena');
    });

    it('"Přidat člena" picker does not offer current members and submits to the template target', async () => {
        const user = userEvent.setup();
        const resourceData = buildGroupDetail({
            members: [buildMember()],
            _templates: {addGroupMember: memberPickerTemplate({title: 'Přidat člena', target: '/api/groups/group-1/members'})},
        });
        renderPage(resourceData);
        await user.click(screen.getByRole('button', {name: /přidat člena/i}));

        expect(await screen.findByRole('option', {name: 'Jana Nováková'})).toBeInTheDocument();
        expect(screen.getByRole('option', {name: 'Karel Dvořák'})).toBeInTheDocument();
        expect(screen.queryByRole('option', {name: 'Petr Svoboda'})).not.toBeInTheDocument();

        await user.selectOptions(screen.getByRole('combobox', {name: /člen/i}), 'member-2');
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/groups/group-1/members');
        expect((writeCalls()[0][1] as RequestInit).method).toBe('POST');
        await waitFor(() => expect(screen.getByTestId('toast')).toHaveTextContent('Úspěšně uloženo'));
    });

    it('renders member rows with names from the group detail and joined dates', () => {
        const resourceData = buildGroupDetail({
            members: [buildMember()],
        });
        renderPage(resourceData);
        expect(screen.getByText('Petr Svoboda')).toBeInTheDocument();
        expect(screen.getByText('15. 1. 2025')).toBeInTheDocument();
    });

    it('renders "Odebrat" button per member when removeGroupMember template exists on member', () => {
        const member = buildMember({
            _templates: {removeGroupMember: mockHalFormsTemplate({title: 'Odebrat', method: 'DELETE', target: '/api/groups/group-1/members/member-1'})},
        });
        const resourceData = buildGroupDetail({members: [member]});
        renderPage(resourceData);
        expect(screen.getByRole('button', {name: /odebrat/i})).toBeInTheDocument();
    });

    it('does not render "Odebrat" button when removeGroupMember template is absent on member', () => {
        const resourceData = buildGroupDetail({members: [buildMember()]});
        renderPage(resourceData);
        expect(screen.queryByRole('button', {name: /odebrat/i})).not.toBeInTheDocument();
    });

    it('clicking "Odebrat" opens the dialog with the template title and submits to the member self link', async () => {
        const user = userEvent.setup();
        const member = buildMember({
            _templates: {removeGroupMember: confirmTemplate({title: 'Odebrat člena'})},
        });
        renderPage(buildGroupDetail({members: [member]}));
        await user.click(screen.getByRole('button', {name: /odebrat/i}));

        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Odebrat člena');
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/groups/group-1/members/member-1');
        expect((writeCalls()[0][1] as RequestInit).method).toBe('DELETE');
    });

    it('offers an optional removal reason and sends it as the DELETE body', async () => {
        const user = userEvent.setup();
        const member = buildMember({
            _templates: {removeGroupMember: confirmTemplate({title: 'Odebrat člena'})},
        });
        renderPage(buildGroupDetail({members: [member]}));
        await user.click(screen.getByRole('button', {name: /odebrat/i}));
        await user.type(await screen.findByRole('textbox', {name: 'Důvod odebrání (volitelné)'}), 'Neplatí příspěvky');
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(JSON.parse((writeCalls()[0][1] as RequestInit).body as string)).toEqual({reason: 'Neplatí příspěvky'});
    });

    it('removes the member without a reason when the field stays empty', async () => {
        const user = userEvent.setup();
        const member = buildMember({
            _templates: {removeGroupMember: confirmTemplate({title: 'Odebrat člena'})},
        });
        renderPage(buildGroupDetail({members: [member]}));
        await user.click(screen.getByRole('button', {name: /odebrat/i}));
        await screen.findByRole('textbox', {name: 'Důvod odebrání (volitelné)'});
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        const body = (writeCalls()[0][1] as RequestInit).body;
        expect(body ? JSON.parse(body as string).reason : undefined).toBeFalsy();
    });

    it('shows empty state message when no members', () => {
        renderPage(buildGroupDetail({members: []}));
        expect(screen.getByText('Skupina nemá žádné členy.')).toBeInTheDocument();
    });

    describe('pending invitations (owner view)', () => {
        it('shows pending invitations section heading when invitations exist', () => {
            const resourceData = buildGroupDetail({
                pendingInvitations: [buildPendingInvitation()],
            });
            renderPage(resourceData);
            expect(screen.getByText('ČEKAJÍCÍ POZVÁNKY')).toBeInTheDocument();
        });

        it('does not show pending invitations section when list is empty', () => {
            renderPage(buildGroupDetail({pendingInvitations: []}));
            expect(screen.queryByText('ČEKAJÍCÍ POZVÁNKY')).not.toBeInTheDocument();
        });

        it('does not show pending invitations section when field is absent', () => {
            renderPage(buildGroupDetail());
            expect(screen.queryByText('ČEKAJÍCÍ POZVÁNKY')).not.toBeInTheDocument();
        });

        it('renders invited member name from the group detail', () => {
            const resourceData = buildGroupDetail({
                pendingInvitations: [buildPendingInvitation()],
            });
            renderPage(resourceData);
            expect(screen.getByText('Iva Pozvaná')).toBeInTheDocument();
            expect(screen.queryByText('inv-1')).not.toBeInTheDocument();
        });

        it('falls back to invitationId when the name is absent', () => {
            const invitation = buildPendingInvitation({firstName: undefined, lastName: undefined});
            const resourceData = buildGroupDetail({pendingInvitations: [invitation]});
            renderPage(resourceData);
            expect(screen.getByText('inv-1')).toBeInTheDocument();
        });
    });

    describe('invite member (owner)', () => {
        it('shows "Pozvat člena" button when inviteMember template exists', () => {
            const resourceData = buildGroupDetail({
                _templates: {inviteMember: mockHalFormsTemplate({title: 'Pozvat člena', method: 'POST'})},
            });
            renderPage(resourceData);
            expect(screen.getByRole('button', {name: /pozvat člena/i})).toBeInTheDocument();
        });

        it('does not show "Pozvat člena" button when inviteMember template is absent', () => {
            renderPage(buildGroupDetail());
            expect(screen.queryByRole('button', {name: /pozvat člena/i})).not.toBeInTheDocument();
        });

        it('clicking "Pozvat člena" opens the dialog and its picker does not offer current members', async () => {
            const user = userEvent.setup();
            const resourceData = buildGroupDetail({
                members: [buildMember()],
                _templates: {inviteMember: memberPickerTemplate({title: 'Pozvat člena'})},
            });
            renderPage(resourceData);
            await user.click(screen.getByRole('button', {name: /pozvat člena/i}));

            expect(await screen.findByTestId('modal-title')).toHaveTextContent('Pozvat člena');
            expect(await screen.findByRole('option', {name: 'Jana Nováková'})).toBeInTheDocument();
            expect(screen.queryByRole('option', {name: 'Petr Svoboda'})).not.toBeInTheDocument();
        });

        const excludedKinds: [string, Record<string, unknown>, string][] = [
            ['a member', {members: [buildMember({memberId: 'member-1'})]}, 'Petr Svoboda'],
            ['an owner', {owners: [buildOwner({memberId: 'member-1'})]}, 'Petr Svoboda'],
            [
                'a pending invitee',
                {pendingInvitations: [buildPendingInvitation({memberId: 'member-1'})]},
                'Petr Svoboda',
            ],
        ];

        it.each(excludedKinds)('the invite picker does not offer %s', async (_kind, groupOverrides, excludedName) => {
            const user = userEvent.setup();
            renderPage(buildGroupDetail({
                ...groupOverrides,
                _templates: {inviteMember: inviteMembersTemplate()},
            }));
            await user.click(screen.getByRole('button', {name: /pozvat člena/i}));
            await user.click(await screen.findByRole('button', {name: /přidat/i}));

            expect(await screen.findByRole('option', {name: 'Jana Nováková'})).toBeInTheDocument();
            expect(screen.queryByRole('option', {name: excludedName})).not.toBeInTheDocument();
        });

        it('submits every selected member in one request', async () => {
            const user = userEvent.setup();
            renderPage(buildGroupDetail({_templates: {inviteMember: inviteMembersTemplate()}}));
            await user.click(screen.getByRole('button', {name: /pozvat člena/i}));

            const addRow = await screen.findByRole('button', {name: /přidat/i});
            await user.click(addRow);
            await user.click(addRow);
            const selects = await screen.findAllByRole('combobox');
            expect(selects).toHaveLength(2);
            await user.selectOptions(selects[0], 'member-2');
            await user.selectOptions(selects[1], 'member-3');
            await user.click(screen.getByRole('button', {name: /odeslat|potvrdit|uložit/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe('/api/groups/group-1/invitations');
            expect(JSON.parse((writeCalls()[0][1] as RequestInit).body as string)).toEqual({memberIds: ['member-2', 'member-3']});
        });
    });
});
