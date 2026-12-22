import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {vi} from 'vitest';
import type {HalFormsTemplate} from '../../../../api';
import {ApiError} from '../../../../api/apiError.ts';
import {HalFormsForm} from '../HalFormsForm.tsx';
import {expandHalFormsFieldFactory} from '../HalFormsFieldFactory.tsx';
import {HalFormsMoney} from './HalFormsMoney.tsx';

const template = (property: Partial<HalFormsTemplate['properties'][number]> = {}): HalFormsTemplate => ({
    method: 'POST',
    properties: [{name: 'fee', prompt: 'Startovné', type: 'Money', ...property}],
});

const czkOnlyFactory = expandHalFormsFieldFactory((type, conf) =>
    type === 'Money' ? <HalFormsMoney {...conf} czkOnly positive/> : null);

const renderForm = (props: Partial<React.ComponentProps<typeof HalFormsForm>> = {}) => {
    const onSubmit = vi.fn().mockResolvedValue(undefined);
    render(<HalFormsForm data={{}} template={template()} onSubmit={onSubmit} {...props}/>);
    return {onSubmit, user: userEvent.setup()};
};

const input = () => screen.getByRole<HTMLInputElement>('textbox', {name: /Startovné/});

describe('HAL-FORMS Money field', () => {
    it('submits the typed amount when Enter is pressed in the field', async () => {
        const {onSubmit, user} = renderForm({data: {fee: '20 EUR'}});

        await user.clear(input());
        await user.type(input(), '250{Enter}');

        await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({fee: '250 CZK'}));
    });

    it('submits a loaded value unchanged', async () => {
        const {onSubmit, user} = renderForm({data: {fee: '20 EUR'}});

        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({fee: '20 EUR'}));
    });

    it('submits null for an empty optional field', async () => {
        const {onSubmit, user} = renderForm();

        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({fee: null}));
    });

    it('does not submit an invalid amount', async () => {
        const {onSubmit, user} = renderForm({data: {fee: '20 EUR'}});

        await user.clear(input());
        await user.type(input(), '250 XYZ{Enter}');

        expect(await screen.findByText(/Neplatná částka/)).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('does not submit an empty required field', async () => {
        const {onSubmit, user} = renderForm({template: template({required: true})});

        await user.click(screen.getByRole('button', {name: /odeslat/i}));

        await waitFor(() => expect(input()).toHaveAttribute('aria-invalid', 'true'));
        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('accepts CZK only when the factory says so', async () => {
        const {onSubmit, user} = renderForm({fieldsFactory: czkOnlyFactory});

        await user.type(input(), '20 EUR{Enter}');

        expect(await screen.findByText('Částka musí být v Kč.')).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('shows the server error at the field', async () => {
        renderForm({
            serverError: new ApiError(400, {fieldErrors: {fee: 'Účet je veden v Kč.'}}),
        });

        expect(await screen.findByText('Účet je veden v Kč.')).toBeInTheDocument();
    });

    it('shows a read-only amount in the UI form', () => {
        renderForm({data: {fee: '1200 CZK'}, template: template({readOnly: true})});

        expect(screen.getByText('1 200 Kč')).toBeInTheDocument();
        expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
    });
});
