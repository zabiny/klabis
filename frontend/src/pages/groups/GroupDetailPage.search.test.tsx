import '@testing-library/jest-dom';
import {screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import {GroupDetailPage} from './GroupDetailPage';
import {renderDetailPage} from '../../__mocks__/halGroupPageTest';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

vi.mock('../../hooks/useHalPageData', () => ({
    useHalPageData: vi.fn(),
}));

const group = {
    id: 'group-1',
    name: 'Testovací skupina',
    owners: [],
    members: [
        {memberId: 'm-1', firstName: 'Jan', lastName: 'Novák', joinedAt: '2026-01-01T00:00:00Z', _links: {member: {href: '/api/members/m-1'}}},
        {memberId: 'm-2', firstName: 'Petr', lastName: 'Svoboda', joinedAt: '2026-01-01T00:00:00Z', _links: {member: {href: '/api/members/m-2'}}},
    ],
    pendingInvitations: [
        {invitationId: 'i-1', memberId: 'm-3', firstName: 'Eva', lastName: 'Černá', _links: {}},
        {invitationId: 'i-2', memberId: 'm-4', firstName: 'Karel', lastName: 'Dvořák', _links: {}},
    ],
    _links: {self: {href: '/api/groups/group-1'}},
};

describe('GroupDetailPage — name search', () => {
    beforeEach(() => {
        vi.stubGlobal('fetch', vi.fn());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('narrows the member list to the query and shows all members again after clearing it', async () => {
        const user = userEvent.setup();
        renderDetailPage(<GroupDetailPage/>, group, {pathname: '/groups/group-1'});
        const input = screen.getByRole('textbox', {name: 'Hledat člena skupiny'});

        await user.type(input, 'novak');
        await waitFor(() => expect(screen.queryByText('Petr Svoboda')).not.toBeInTheDocument());
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();

        await user.clear(input);

        expect(await screen.findByText('Petr Svoboda')).toBeInTheDocument();
        expect(screen.getByText('Jan Novák')).toBeInTheDocument();
    });

    it('narrows the pending invitation list to the query and shows all invitations again after clearing it', async () => {
        const user = userEvent.setup();
        renderDetailPage(<GroupDetailPage/>, group, {pathname: '/groups/group-1'});
        const input = screen.getByRole('textbox', {name: 'Hledat v pozvánkách'});

        await user.type(input, 'cerna');
        await waitFor(() => expect(screen.queryByText('Karel Dvořák')).not.toBeInTheDocument());
        expect(screen.getByText('Eva Černá')).toBeInTheDocument();

        await user.clear(input);

        expect(await screen.findByText('Karel Dvořák')).toBeInTheDocument();
        expect(screen.getByText('Eva Černá')).toBeInTheDocument();
    });
});
