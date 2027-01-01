import '@testing-library/jest-dom';
import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest';
import {useMembershipSuspension} from './useMembershipSuspension';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {halResource} from '../../api/halResource';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {labels} from '../../localization';
import {stubFetch} from '../../__mocks__/halDialogTest.tsx';
import {blocked409, installSuspendMutation} from '../../__mocks__/suspensionFlowTest';

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn(),
    useAuthorizedMutation: vi.fn(),
}));

vi.mock('../../contexts/toastContext', () => ({
    useToast: () => ({addToast: vi.fn()}),
}));

const legalGroup = {groupId: 'g-2', groupName: 'Rodina Novákových', groupType: 'LEGAL_GUARDIAN', groupLink: 'http://localhost/api/legal-guardian-groups/g-2'};

const member = {firstName: 'Jan', lastName: 'Novák'};

const suspendAction = halResource({
    _links: {self: {href: 'http://localhost/api/members/m1'}},
    _templates: {
        suspendMember: mockHalFormsTemplate({method: 'POST', target: '/api/members/m1/suspend', title: 'Terminate', properties: []}),
    },
}).template('suspendMember')!;

const Harness = () => {
    const {open, dialog} = useMembershipSuspension();
    return (
        <>
            <button onClick={() => open(suspendAction, member)}>open</button>
            {dialog}
        </>
    );
};

const suspendUrl = '/api/members/m1/suspend';

const renderHarness = () => render(
    <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter>
            <Harness/>
        </MemoryRouter>
    </QueryClientProvider>
);

const renderOpened = () => {
    renderHarness();
    fireEvent.click(screen.getByRole('button', {name: 'open'}));
};

describe('useMembershipSuspension', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
    });

    beforeEach(() => {
        vi.clearAllMocks();
        // the OPTIONS probe of a form target goes to fetch; it answers without an Allow header
        stubFetch();
        installSuspendMutation(suspendUrl, []);
        vi.mocked(useAuthorizedQuery).mockImplementation((() =>
            ({data: {_links: {self: {href: legalGroup.groupLink}}, minors: []}, error: null, isLoading: false})) as unknown as typeof useAuthorizedQuery);
    });

    it('shows nothing until opened', () => {
        renderHarness();
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it('opens the suspension form telling that a guardian with another guardian is removed from the guardians', () => {
        renderOpened();

        const form = screen.getByRole('dialog', {name: suspendAction.dialogTitle});
        expect(within(form).getByText(labels.suspensionWarning.suspendFormGuardianNote)).toBeInTheDocument();
    });

    it('shows the warning after a 409 and names the member passed to open in the whole-group confirmation', async () => {
        installSuspendMutation(suspendUrl, [{error: blocked409({affectedGroups: [legalGroup]})}]);
        renderOpened();

        fireEvent.click(await within(screen.getByRole('dialog')).findByRole('button', {name: 'Ukončit členství'}));

        await waitFor(() => expect(screen.getByText(legalGroup.groupName)).toBeInTheDocument());
        fireEvent.click(screen.getByRole('button', {name: labels.suspensionWarning.suspendWholeGroup}));
        const confirmation = screen.getByRole('dialog', {name: labels.suspensionWarning.suspendWholeGroupConfirmTitle});
        expect(within(confirmation).getByText('Jan Novák')).toBeInTheDocument();
    });

    it('shows no warning after a successful submit', async () => {
        renderOpened();

        fireEvent.click(await within(screen.getByRole('dialog')).findByRole('button', {name: 'Ukončit členství'}));

        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        expect(screen.queryByText(legalGroup.groupName)).not.toBeInTheDocument();
    });
});
