import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useInlineEditing, type InlineEditOptions, type InlineFormLayout} from './useInlineEditing.tsx';
import {ToastProvider} from '../contexts/ToastContext.tsx';
import {createTestQueryClient, LocationProbe, stubFetch, ToastProbe} from '../__mocks__/halDialogTest.tsx';
import {createMockResponse} from '../__mocks__/mockFetch.ts';
import {mockHalFormsTemplate} from '../__mocks__/halData';
import type {HalFormsTemplate, HalResponse} from '../api';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const template = (overrides?: Partial<HalFormsTemplate>): HalFormsTemplate => mockHalFormsTemplate({
    method: 'PATCH',
    target: '/api/items/1/edit',
    properties: [
        {name: 'firstName', prompt: 'Jméno', type: 'text', readOnly: true},
        {name: 'email', prompt: 'E-mail', type: 'text'},
    ],
    ...overrides,
});

const item = (templates?: Record<string, HalFormsTemplate>): HalResponse => ({
    firstName: 'Jan',
    email: 'a@b.cz',
    registrationNumber: 'ZBM9500',
    _links: {self: {href: '/api/items/1'}},
    _templates: templates,
});

interface HostProps {
    resource: HalResponse;
    options?: InlineEditOptions;
    layout?: InlineFormLayout;
}

const Host = ({resource, options, layout}: HostProps) => {
    const edit = useInlineEditing(resource, 'updateItem', options);
    return (
        <div>
            <span data-testid="state">
                {[edit.action ? 'action' : 'none', edit.isEditing ? 'editing' : 'reading',
                    edit.isEditable('email') && 'email-editable', edit.isEditable('firstName') && 'firstName-editable']
                    .filter(Boolean).join(' ')}
            </span>
            <button type="button" onClick={edit.start}>start</button>
            <button type="button" onClick={edit.cancel}>stop</button>
            {edit.form(layout) ?? <p>read view</p>}
        </div>
    );
};

const renderHost = (props: HostProps) => render(
    <QueryClientProvider client={createTestQueryClient()}>
        <MemoryRouter initialEntries={['/items/1']}>
            <ToastProvider>
                <Host {...props}/>
                <ToastProbe/>
                <LocationProbe/>
            </ToastProvider>
        </MemoryRouter>
    </QueryClientProvider>
);

const customLayout: InlineFormLayout = ({renderInput, renderField, hasField}) => (
    <div>
        {renderInput('email')}
        {hasField('registrationNumber') && <span>layout has registrationNumber</span>}
        {renderField('submit')}
    </div>
);

describe('useInlineEditing', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        ({writeCalls} = stubFetch());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    const startEditing = (user: ReturnType<typeof userEvent.setup>) =>
        user.click(screen.getByRole('button', {name: 'start'}));

    const save = async (user: ReturnType<typeof userEvent.setup>) => {
        await user.click(await screen.findByRole('button', {name: 'Uložit změny'}));
        await waitFor(() => expect(writeCalls()).toHaveLength(1));
    };

    const submittedBody = () => JSON.parse((writeCalls()[0][1] as RequestInit).body as string);

    it('has no action and no form when the server offers no edit, even after start', async () => {
        const user = userEvent.setup();
        renderHost({resource: item(), options: {initialEditing: true}});

        await startEditing(user);

        expect(screen.getByTestId('state')).toHaveTextContent(/^none reading$/);
        expect(screen.getByText('read view')).toBeInTheDocument();
    });

    it('does not open by itself when the edit is offered after an ignored start', async () => {
        const user = userEvent.setup();
        const queryClient = createTestQueryClient();
        const page = (resource: HalResponse) => (
            <QueryClientProvider client={queryClient}>
                <MemoryRouter>
                    <ToastProvider>
                        <Host resource={resource}/>
                    </ToastProvider>
                </MemoryRouter>
            </QueryClientProvider>
        );
        const {rerender} = render(page(item()));
        await startEditing(user);

        rerender(page(item({updateItem: template()})));

        expect(screen.getByTestId('state')).toHaveTextContent(/^action reading$/);
    });

    it('shows the form after start', async () => {
        const user = userEvent.setup();
        renderHost({resource: item({updateItem: template()})});
        expect(screen.getByText('read view')).toBeInTheDocument();

        await startEditing(user);

        expect(await screen.findByLabelText(/e-mail/i)).toHaveValue('a@b.cz');
        expect(screen.getByTestId('state')).toHaveTextContent(/^action editing email-editable( |$)/);
        expect(screen.queryByText('read view')).not.toBeInTheDocument();
    });

    it('prefills from formData', async () => {
        renderHost({
            resource: item({updateItem: template()}),
            options: {initialEditing: true, formData: {...item(), email: 'form@b.cz'}},
        });

        expect(await screen.findByLabelText(/e-mail/i)).toHaveValue('form@b.cz');
    });

    it.each([
        ['the template target', '/api/items/1/edit', '/api/items/1/edit'],
        ['the self link when the template has no target', undefined, '/api/items/1'],
    ])('submits to %s', async (_title, target, expected) => {
        const user = userEvent.setup();
        renderHost({resource: item({updateItem: template({target})}), options: {initialEditing: true}});

        await save(user);

        expect(writeCalls()[0][0]).toBe(expected);
    });

    it('drops readOnly and non-template fields before postprocessPayload runs', async () => {
        const user = userEvent.setup();
        const postprocessPayload = vi.fn((payload: Record<string, unknown>) => ({...payload, added: true}));
        renderHost({
            resource: item({updateItem: template()}),
            options: {initialEditing: true, postprocessPayload},
            layout: customLayout,
        });

        await save(user);

        expect(postprocessPayload).toHaveBeenCalledWith({email: 'a@b.cz'});
        expect(submittedBody()).toEqual({email: 'a@b.cz', added: true});
    });

    it('adds read-only resource fields to the form when a layout is given', async () => {
        renderHost({resource: item({updateItem: template()}), options: {initialEditing: true}, layout: customLayout});

        expect(await screen.findByText('layout has registrationNumber')).toBeInTheDocument();
    });

    it('does not add read-only resource fields to the default layout', async () => {
        renderHost({resource: item({updateItem: template()}), options: {initialEditing: true}});

        await screen.findByLabelText(/e-mail/i);

        expect(screen.queryByText('ZBM9500')).not.toBeInTheDocument();
        expect(screen.queryByDisplayValue('ZBM9500')).not.toBeInTheDocument();
    });

    it('shows the saved toast and returns to the read view after save', async () => {
        const user = userEvent.setup();
        renderHost({resource: item({updateItem: template()}), options: {initialEditing: true}});

        await save(user);

        await waitFor(() => expect(screen.getByTestId('toast')).toHaveTextContent('Úspěšně uloženo'));
        expect(screen.getByText('read view')).toBeInTheDocument();
    });

    it('calls onClose instead of leaving edit mode after save', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        renderHost({resource: item({updateItem: template()}), options: {initialEditing: true, onClose}});

        await save(user);

        await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1));
        expect(screen.queryByText('read view')).not.toBeInTheDocument();
    });

    it('returns to the read view on cancel', async () => {
        const user = userEvent.setup();
        renderHost({resource: item({updateItem: template()}), options: {initialEditing: true}});

        await user.click(await screen.findByRole('button', {name: 'Zrušit'}));

        expect(screen.getByText('read view')).toBeInTheDocument();
        expect(writeCalls()).toHaveLength(0);
    });

    it('calls onClose on cancel', async () => {
        const user = userEvent.setup();
        const onClose = vi.fn();
        renderHost({resource: item({updateItem: template()}), options: {initialEditing: true, onClose}});

        await user.click(screen.getByRole('button', {name: 'stop'}));

        expect(onClose).toHaveBeenCalledTimes(1);
    });

    it('does not navigate after a POST edit answered with Location', async () => {
        const fetchSpy = vi.fn(async () => createMockResponse(null, 201, {Location: '/api/items/2'}));
        vi.stubGlobal('fetch', fetchSpy);
        const user = userEvent.setup();
        renderHost({
            resource: item({updateItem: template({method: 'POST', target: '/api/items/1'})}),
            options: {initialEditing: true},
        });

        await user.click(await screen.findByRole('button', {name: 'Uložit změny'}));

        await waitFor(() => expect(screen.getByText('read view')).toBeInTheDocument());
        expect(screen.getByTestId('location')).toHaveTextContent(/^\/items\/1$/);
    });
});
