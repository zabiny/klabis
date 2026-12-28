import '@testing-library/jest-dom';
import {screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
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

const renderPage = (resourceData: HalResponse) =>
    renderDetailPage(<GroupDetailPage/>, resourceData, {pathname: '/groups/group-1'});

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
    _links: {member: {href: '/api/members/owner-1'}},
    ...overrides,
});

describe('GroupDetailPage — owner management (task 6.3)', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch(memberOptionsResponse));
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('shows "Přidat správce" button when addOwner template exists on resource', () => {
        const resourceData = buildGroupDetail({
            owners: [buildOwner()],
            _templates: {addGroupOwner: memberPickerTemplate({title: 'Přidat správce'})},
        });
        renderPage(resourceData);
        expect(screen.getByRole('button', {name: /přidat správce/i})).toBeInTheDocument();
    });

    it('does NOT show "Přidat správce" button when addOwner template is absent', () => {
        renderPage(buildGroupDetail({owners: [buildOwner()]}));
        expect(screen.queryByRole('button', {name: /přidat správce/i})).not.toBeInTheDocument();
    });

    it('"Přidat správce" dialog lists exactly the options returned for the template link, without client-side filtering', async () => {
        const user = userEvent.setup();
        const {fetchSpy, writeCalls: ownerWriteCalls} = stubFetch((url) => url.includes('/api/groups/group-1/member-options')
            ? [{value: 'member-1', prompt: 'Petr Svoboda'}, {value: 'guardian-1', prompt: 'Alena Rodičová'}]
            : memberOptionsResponse(url));
        const memberOptionsHref = '/api/groups/group-1/member-options?role=MEMBER';
        const addOwnerTemplate = memberPickerTemplate({title: 'Přidat správce', target: '/api/groups/group-1/owners'});
        addOwnerTemplate.properties = [{
            ...addOwnerTemplate.properties[0],
            options: {link: {href: memberOptionsHref}},
        }];
        const resourceData = buildGroupDetail({
            owners: [buildOwner()],
            members: [],
            _templates: {addGroupOwner: addOwnerTemplate},
        });
        renderPage(resourceData);
        await user.click(screen.getByRole('button', {name: /přidat správce/i}));

        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Přidat správce');
        expect(await screen.findByRole('option', {name: 'Petr Svoboda'})).toBeInTheDocument();
        expect(screen.getByRole('option', {name: 'Alena Rodičová'})).toBeInTheDocument();
        expect(screen.queryByRole('option', {name: 'Jana Nováková'})).not.toBeInTheDocument();
        expect(fetchSpy.mock.calls.some(([url]) => String(url).includes(memberOptionsHref))).toBe(true);

        await user.selectOptions(screen.getByRole('combobox', {name: /člen/i}), 'guardian-1');
        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(ownerWriteCalls()).toHaveLength(1));
        expect(ownerWriteCalls()[0][0]).toBe('/api/groups/group-1/owners');
    });

    it('shows "Vrátit mezi členy" button per owner when removeGroupOwner template exists on owner', () => {
        const ownerWithTemplate = {
            ...buildOwner(),
            _templates: {removeGroupOwner: confirmTemplate({title: 'Vrátit mezi členy', target: '/api/groups/group-1/owners/owner-1'})},
        };
        renderPage(buildGroupDetail({owners: [ownerWithTemplate]}));
        expect(screen.getByRole('button', {name: /vrátit mezi členy/i})).toBeInTheDocument();
    });

    it('does NOT show "Vrátit mezi členy" button when removeGroupOwner template is absent on owner', () => {
        renderPage(buildGroupDetail({owners: [buildOwner()]}));
        expect(screen.queryByRole('button', {name: /vrátit mezi členy/i})).not.toBeInTheDocument();
    });

    it('clicking "Vrátit mezi členy" opens a confirmation dialog that submits to the owner self link', async () => {
        const user = userEvent.setup();
        const ownerWithTemplate = {
            ...buildOwner(),
            _links: {
                member: {href: '/api/members/owner-1'},
                self: {href: '/api/groups/group-1/owners/owner-1'},
            },
            _templates: {removeGroupOwner: confirmTemplate({title: 'Vrátit mezi členy'})},
        };
        renderPage(buildGroupDetail({owners: [ownerWithTemplate]}));
        await user.click(screen.getByRole('button', {name: /vrátit mezi členy/i}));

        expect(await screen.findByTestId('modal-title')).toHaveTextContent('Vrátit mezi členy');
        expect(screen.getByTestId('modal-context')).toHaveTextContent('Správce zůstane ve skupině jako člen.');
        await user.click(within(screen.getByRole('dialog')).getByRole('button', {name: 'Vrátit mezi členy'}));

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe('/api/groups/group-1/owners/owner-1');
        expect((writeCalls()[0][1] as RequestInit).method).toBe('DELETE');
    });
});
