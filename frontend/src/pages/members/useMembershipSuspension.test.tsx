import '@testing-library/jest-dom';
import React from 'react';
import {fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {useMembershipSuspension} from './useMembershipSuspension';
import {useAuthorizedMutation, useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {ApiError} from '../../api/authorizedFetch';
import {halResource} from '../../api/halResource';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {labels} from '../../localization';

vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn(),
    useAuthorizedMutation: vi.fn(),
}));

vi.mock('../../hooks/useHalFormData', () => ({
    useHalFormData: (_t: unknown, resourceData: Record<string, unknown>) => ({
        formData: resourceData ?? {},
        isLoadingTargetData: false,
        targetFetchError: null,
        refetchTargetData: vi.fn(),
    }),
}));

vi.mock('../../contexts/toastContext', () => ({
    useToast: () => ({addToast: vi.fn()}),
}));

vi.mock('../../components/UI/Modal.tsx', () => ({
    Modal: ({isOpen, children, title, context}: {isOpen: boolean; children: React.ReactNode; title?: string; context?: React.ReactNode}) =>
        isOpen ? <div role="dialog" aria-label={title}>{context}{children}</div> : null,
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

const submitResult = (outcome: 'success' | 'conflict') => {
    vi.mocked(useAuthorizedMutation).mockReturnValue({
        mutate: (_request: unknown, options?: {onSuccess?: (r: unknown) => void; onError?: (e: unknown) => void}) => {
            if (outcome === 'success') options?.onSuccess?.({data: undefined, location: null});
            else options?.onError?.(new ApiError(409, {params: {groups: {affectedGroups: [legalGroup]}, debt: null}}));
        },
        isPending: false,
        error: null,
    } as unknown as ReturnType<typeof useAuthorizedMutation>);
};

const renderHarness = () => {
    render(
        <QueryClientProvider client={new QueryClient()}>
            <MemoryRouter>
                <Harness/>
            </MemoryRouter>
        </QueryClientProvider>
    );
    fireEvent.click(screen.getByRole('button', {name: 'open'}));
};

describe('useMembershipSuspension', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuthorizedQuery).mockImplementation((() =>
            ({data: {_links: {self: {href: legalGroup.groupLink}}, minors: []}, error: null, isLoading: false})) as unknown as typeof useAuthorizedQuery);
    });

    it('shows nothing until opened', () => {
        submitResult('success');
        render(<QueryClientProvider client={new QueryClient()}><MemoryRouter><Harness/></MemoryRouter></QueryClientProvider>);
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it('opens the suspension form telling that a guardian with another guardian is removed from the guardians', () => {
        submitResult('success');
        renderHarness();

        const form = screen.getByRole('dialog', {name: suspendAction.dialogTitle});
        expect(within(form).getByText(labels.suspensionWarning.suspendFormGuardianNote)).toBeInTheDocument();
    });

    it('shows the warning after a 409 and names the member passed to open in the whole-group confirmation', async () => {
        submitResult('conflict');
        renderHarness();

        fireEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(screen.getByText(legalGroup.groupName)).toBeInTheDocument());
        fireEvent.click(screen.getByRole('button', {name: labels.suspensionWarning.suspendWholeGroup}));
        const confirmation = screen.getByRole('dialog', {name: labels.suspensionWarning.suspendWholeGroupConfirmTitle});
        expect(within(confirmation).getByText('Jan Novák')).toBeInTheDocument();
    });

    it('shows no warning after a successful submit', async () => {
        submitResult('success');
        renderHarness();

        fireEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
        expect(screen.queryByText(legalGroup.groupName)).not.toBeInTheDocument();
    });
});
