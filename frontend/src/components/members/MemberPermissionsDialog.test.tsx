import '@testing-library/jest-dom';
import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {useState} from 'react';
import {vi} from 'vitest';
import {MemberPermissionsDialog} from './MemberPermissionsDialog';
import {authorizedFetch} from '../../api/authorizedFetch';
import {ApiError} from '../../api/apiError';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {useToast} from '../../contexts/toastContext';
import {createMockResponse} from '../../__mocks__/mockFetch';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {labels} from '../../localization';

vi.mock('../../api/authorizedFetch', async (importOriginal) => ({
    ...await importOriginal<typeof import('../../api/authorizedFetch')>(),
    authorizedFetch: vi.fn(),
}));

const permissionsUrlOf = (id: string) => `/api/members/${id}/permissions`;

const permissionsOf = (id: string) => ({
    authorities: ['MEMBERS:MANAGE'],
    _links: {self: {href: permissionsUrlOf(id)}},
    _templates: {
        updatePermissions: mockHalFormsTemplate({
            method: 'PUT',
            properties: [{name: 'authorities', type: 'text', options: {inline: ['MEMBERS:MANAGE', 'FINANCE:MANAGE']}}],
        }),
    },
});

const ToastReader = () => <>{useToast().toasts.map(toast => <p key={toast.id}>{toast.message}</p>)}</>;

const Opener = ({ids}: {ids: string[]}) => {
    const [openId, setOpenId] = useState<string | null>(null);
    return (
        <>
            {ids.map(id => <button key={id} onClick={() => setOpenId(id)}>{`open ${id}`}</button>)}
            {openId && (
                <MemberPermissionsDialog
                    key={openId}
                    permissionsUrl={permissionsUrlOf(openId)}
                    memberName="Jan Novák"
                    onClose={() => setOpenId(null)}
                />
            )}
        </>
    );
};

const renderDialogOpeners = (ids: string[]) => {
    render(
        <QueryClientProvider client={new QueryClient({defaultOptions: {queries: {retry: false, gcTime: 0}}})}>
            <ToastProvider>
                <Opener ids={ids}/>
                <ToastReader/>
            </ToastProvider>
        </QueryClientProvider>
    );
    return ids.map(id => screen.getByRole('button', {name: `open ${id}`}));
};

const dialogButton = (name: string) => within(screen.getByRole('dialog')).getByRole('button', {name});
const saveButton = () => dialogButton(labels.buttons.savePermissions);

describe('MemberPermissionsDialog', () => {
    beforeEach(() => {
        vi.mocked(authorizedFetch).mockReset();
    });

    it('reopening the permissions dialog does not show the error of the previous attempt to save', async () => {
        vi.mocked(authorizedFetch).mockImplementation(async (_url, init) => {
            if (init?.method === 'PUT') throw new Error('boom');
            return createMockResponse(permissionsOf('member-1'));
        });
        const [openButton] = renderDialogOpeners(['member-1']);
        fireEvent.click(openButton);
        await screen.findByRole('switch', {name: 'Správa financí'});
        fireEvent.click(saveButton());
        await screen.findByText(labels.errors.savePermissionsFailed);
        fireEvent.click(dialogButton(labels.buttons.cancel));

        fireEvent.click(openButton);

        expect(screen.getByRole('dialog')).toBeInTheDocument();
        await waitFor(() => expect(screen.queryByText(labels.errors.savePermissionsFailed)).not.toBeInTheDocument());
    });

    it('shows why the permissions failed to load and does not let them be saved', async () => {
        vi.mocked(authorizedFetch).mockRejectedValue(new ApiError(500));
        const [openButton] = renderDialogOpeners(['member-1']);

        fireEvent.click(openButton);

        const dialog = within(screen.getByRole('dialog'));
        expect(await dialog.findByText(labels.errorTypes['/errors/unexpected']({}))).toBeInTheDocument();
        expect(saveButton()).toBeDisabled();
        fireEvent.click(saveButton());
        expect(vi.mocked(authorizedFetch).mock.calls.map(([, init]) => init?.method)).not.toContain('PUT');
    });

    it('a save still running for a closed dialog neither blocks nor closes the dialog of another member', async () => {
        let finishSaveOfFirst: () => void = () => undefined;
        vi.mocked(authorizedFetch).mockImplementation((url, init) => init?.method === 'PUT'
            ? new Promise<Response>(resolve => { finishSaveOfFirst = () => resolve(createMockResponse(null, 204)); })
            : Promise.resolve(createMockResponse(permissionsOf(String(url).includes('member-1') ? 'member-1' : 'member-2'))));
        const [openFirst, openSecond] = renderDialogOpeners(['member-1', 'member-2']);
        fireEvent.click(openFirst);
        await screen.findByRole('switch', {name: 'Správa financí'});
        fireEvent.click(saveButton());
        fireEvent.click(dialogButton(labels.buttons.cancel));

        fireEvent.click(openSecond);
        await screen.findByRole('switch', {name: 'Správa financí'});

        expect(saveButton()).toBeEnabled();
        await act(async () => finishSaveOfFirst());
        expect(await screen.findByText(labels.ui.permissionsSaved)).toBeInTheDocument();
        expect(screen.getByRole('dialog')).toBeInTheDocument();
    });
});
