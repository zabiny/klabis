import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useInlineCreate, type InlineCreateRequest, type InlineFormLayout} from './useInlineCreate.tsx';
import {ToastProvider} from '../contexts/ToastContext.tsx';
import {createTestQueryClient, LocationProbe, stubFetch} from '../__mocks__/halDialogTest.tsx';
import {createMockResponse} from '../__mocks__/mockFetch.ts';
import {mockHalFormsTemplate} from '../__mocks__/halData';
import type {HalFormsTemplate, HalResponse} from '../api';

vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const template = (overrides?: Partial<HalFormsTemplate>): HalFormsTemplate => mockHalFormsTemplate({
    title: 'Přidat položku',
    method: 'POST',
    target: '/api/items/create',
    properties: [{name: 'name', prompt: 'Název', type: 'text'}],
    ...overrides,
});

const list = (templates?: Record<string, HalFormsTemplate>): HalResponse => ({
    name: 'must not be prefilled',
    _links: {self: {href: '/api/items'}},
    _templates: templates,
});

const layoutTitled = (title: string): InlineFormLayout => ({renderInput, renderField}) => (
    <div>
        <span>{title}</span>
        {renderInput('name')}
        {renderField('cancel')}
        {renderField('submit')}
    </div>
);

const Host = ({resource, request}: { resource: HalResponse; request?: InlineCreateRequest }) => {
    const create = useInlineCreate(resource, 'createItem', {layout: layoutTitled('default layout')});
    return (
        <div>
            <span data-testid="state">{create.action ? 'action' : 'none'} {create.isOpen ? 'open' : 'closed'}</span>
            <button type="button" onClick={() => create.open(request)}>open</button>
            <div data-testid="slot">{create.form() ?? <p>list view</p>}</div>
        </div>
    );
};

const Page = ({showHost, ...props}: { showHost: boolean; resource: HalResponse; request?: InlineCreateRequest }) => (
    <QueryClientProvider client={createTestQueryClient()}>
        <MemoryRouter initialEntries={['/items']}>
            <ToastProvider>
                {showHost ? <Host {...props}/> : <p>elsewhere</p>}
                <LocationProbe/>
            </ToastProvider>
        </MemoryRouter>
    </QueryClientProvider>
);

const offered = list({createItem: template()});

describe('useInlineCreate', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        ({writeCalls} = stubFetch());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    const open = async (resource: HalResponse = offered, request?: InlineCreateRequest) => {
        const user = userEvent.setup();
        const view = render(<Page showHost resource={resource} request={request}/>);
        await user.click(screen.getByRole('button', {name: 'open'}));
        return {user, ...view};
    };

    const save = async (user: ReturnType<typeof userEvent.setup>) => {
        await user.click(await screen.findByRole('button', {name: 'Odeslat'}));
    };

    it('has no action and open does nothing when the server offers no create', async () => {
        await open(list());

        expect(screen.getByTestId('state')).toHaveTextContent('none closed');
        expect(screen.getByText('list view')).toBeInTheDocument();
    });

    it('shows the dialog title as heading and an empty form in the layout', async () => {
        await open();

        expect(screen.getByRole('heading', {level: 1, name: 'Přidat položku'})).toBeInTheDocument();
        expect(screen.getByText('default layout')).toBeInTheDocument();
        expect(await screen.findByLabelText(/název/i)).toHaveValue('');
        expect(screen.getByTestId('state')).toHaveTextContent('action open');
    });

    it('wraps the heading and the form in one spaced container', async () => {
        await open();

        const container = screen.getByTestId('slot').firstElementChild!;
        expect(screen.getByTestId('slot').children).toHaveLength(1);
        expect(container).toHaveClass('space-y-6');
        expect(container).toContainElement(screen.getByRole('heading', {level: 1}));
        expect(container).toContainElement(await screen.findByLabelText(/název/i));
    });

    it.each([
        ['the template target', '/api/items/create', '/api/items/create'],
        ['the self link when the template has no target', undefined, '/api/items'],
    ])('submits to %s', async (_title, target, expected) => {
        const {user} = await open(list({createItem: template({target})}));

        await save(user);

        await waitFor(() => expect(writeCalls()).toHaveLength(1));
        expect(writeCalls()[0][0]).toBe(expected);
    });

    it('navigates to the Location of the created resource', async () => {
        vi.stubGlobal('fetch', vi.fn(async () => createMockResponse(null, 201, {Location: '/api/items/2'})));
        const onCancel = vi.fn();
        const {user} = await open(offered, {onCancel});

        await save(user);

        await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent(/^\/items\/2$/));
        expect(onCancel).not.toHaveBeenCalled();
    });

    it('closes without calling onCancel after success without Location', async () => {
        const onCancel = vi.fn();
        const {user} = await open(offered, {onCancel});

        await save(user);

        await waitFor(() => expect(screen.getByText('list view')).toBeInTheDocument());
        expect(onCancel).not.toHaveBeenCalled();
    });

    it('closes on cancel and calls the onCancel of the request', async () => {
        const onCancel = vi.fn();
        const {user} = await open(offered, {onCancel});

        await user.click(await screen.findByRole('button', {name: 'Zrušit'}));

        expect(screen.getByText('list view')).toBeInTheDocument();
        expect(onCancel).toHaveBeenCalledTimes(1);
        expect(writeCalls()).toHaveLength(0);
    });

    it('uses the layout of the request instead of the default one', async () => {
        await open(offered, {layout: layoutTitled('request layout')});

        expect(screen.getByText('request layout')).toBeInTheDocument();
        expect(screen.queryByText('default layout')).not.toBeInTheDocument();
    });

    it('drops the open form when unmounted', async () => {
        const {rerender} = await open();

        rerender(<Page showHost={false} resource={offered}/>);
        rerender(<Page showHost resource={offered}/>);

        expect(screen.getByText('list view')).toBeInTheDocument();
    });
});
