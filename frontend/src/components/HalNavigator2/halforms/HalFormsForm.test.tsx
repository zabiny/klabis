import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type {HalFormsProperty, HalFormsTemplate} from '../../../api';
import {HalFormsForm, HalFormsFormField} from './HalFormsForm.tsx';
import {vi} from 'vitest';
import {useFormikContext} from 'formik';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import type {HalFormFieldFactory, HalFormsInputProps} from './types.ts';
import {ApiError} from '../../../api/authorizedFetch.ts';
import {labels} from '../../../localization';
import {klabisFieldsFactory} from '../../KlabisFieldsFactory.tsx';

const createProperty = (overrides: Partial<HalFormsProperty> = {}): HalFormsProperty => ({
    name: 'testField',
    prompt: 'Test Label',
    type: 'text',
    required: false,
    readOnly: false,
    value: undefined,
    ...overrides,
});

const createTemplate = (properties: HalFormsProperty[]): HalFormsTemplate => ({
    method: 'PUT',
    properties,
});

const renderForm = (
    template: HalFormsTemplate,
    data: Record<string, unknown> = {},
    fieldsFactory?: HalFormFieldFactory
) => {
    return render(
        <HalFormsForm
            data={data}
            template={template}
            onSubmit={vi.fn()}
            fieldsFactory={fieldsFactory}
        />
    );
};

describe('HalFormsForm readOnly field rendering', () => {
    it('renders readOnly property as plain text, not as an input', () => {
        const prop = createProperty({readOnly: true, prompt: 'Registration Number'});
        const template = createTemplate([prop]);

        renderForm(template, {testField: '12345'});

        expect(screen.getByText('12345')).toBeInTheDocument();
        expect(screen.queryByRole('textbox')).not.toBeInTheDocument();
    });

    it('does not block submit on a required readOnly property with an empty value', async () => {
        const onSubmit = vi.fn();
        const user = userEvent.setup();
        const template = createTemplate([
            createProperty({name: 'locked', readOnly: true, required: true}),
            createProperty({name: 'free', prompt: 'Free'}),
        ]);
        render(
            <HalFormsForm
                data={{free: 'x'}}
                template={template}
                onSubmit={onSubmit}
                submitButtonLabel="Send"
            />
        );

        await user.click(screen.getByRole('button', {name: 'Send'}));

        await vi.waitFor(() => expect(onSubmit).toHaveBeenCalled());
    });

    it('uses property prompt as label for readOnly field', () => {
        const prop = createProperty({readOnly: true, prompt: 'My Label'});
        const template = createTemplate([prop]);

        renderForm(template, {testField: 'some value'});

        expect(screen.getByText('My Label')).toBeInTheDocument();
        expect(screen.getByText('some value')).toBeInTheDocument();
    });

    it('renders non-readOnly property through fieldFactory as normal input', () => {
        const prop = createProperty({readOnly: false, prompt: 'Editable Field'});
        const template = createTemplate([prop]);

        renderForm(template, {testField: 'edit me'});

        expect(screen.getByRole('textbox')).toBeInTheDocument();
    });

    it('renders em dash for readOnly property with null value', () => {
        const prop = createProperty({readOnly: true, prompt: 'Empty Field'});
        const template = createTemplate([prop]);

        renderForm(template, {testField: null});

        expect(screen.getByText('\u2014')).toBeInTheDocument();
    });

    it('renders em dash for readOnly property with undefined value', () => {
        const prop = createProperty({readOnly: true, prompt: 'Missing Field'});
        const template = createTemplate([prop]);

        renderForm(template, {});

        expect(screen.getByText('\u2014')).toBeInTheDocument();
    });

    it('does not intercept composite (unknown) type fields even if readOnly', () => {
        const prop = createProperty({readOnly: true, type: 'compositeAddress', prompt: 'Address'});
        const template = createTemplate([prop]);

        const mockFactory: HalFormFieldFactory = vi.fn((_type: string, conf: HalFormsInputProps) => {
            return <div data-testid="custom-composite">{conf.prop.prompt}</div>;
        });

        renderForm(template, {testField: {street: 'Main St'}}, mockFactory);

        expect(mockFactory).toHaveBeenCalled();
    });
});

describe('createValidationSchema — required field validation', () => {
    it('blocks submit when required text field is empty', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'firstName', type: 'text', required: true, prompt: 'Jméno'});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('blocks submit when required email field is empty', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'email', type: 'email', required: true, prompt: 'Email'});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('allows submit when required text field is filled', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'firstName', type: 'text', required: true, prompt: 'Jméno'});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{firstName: 'Jan'}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalled();
    });

    it('shows a required-field error under a mandatory field left empty after leaving it', async () => {
        const template = createTemplate([createProperty({name: 'firstName', required: true, prompt: 'Jméno'})]);

        render(<HalFormsForm data={{}} template={template} onSubmit={vi.fn()} />);
        await userEvent.click(screen.getByRole('textbox'));
        await userEvent.tab();

        expect(await screen.findByText(labels.validation.requiredField)).toBeInTheDocument();
    });

    it('shows required-field errors for every empty mandatory field after a submit attempt', async () => {
        const template = createTemplate([
            createProperty({name: 'firstName', required: true, prompt: 'Jméno'}),
            createProperty({name: 'lastName', required: true, prompt: 'Příjmení'}),
        ]);

        render(<HalFormsForm data={{}} template={template} onSubmit={vi.fn()} />);
        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(await screen.findAllByText(labels.validation.requiredField)).toHaveLength(2);
    });

    it('rejects a malformed e-mail', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const template = createTemplate([createProperty({name: 'email', type: 'email', prompt: 'E-mail'})]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);
        await userEvent.type(screen.getByRole('textbox'), 'not-an-email');
        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(await screen.findByText(labels.validation.invalidEmail)).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('rejects a number below the min from the template', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const template = createTemplate([createProperty({name: 'count', type: 'number', min: 1})]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);
        await userEvent.type(screen.getByRole('spinbutton'), '0');
        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(await screen.findByText(labels.validation.minValue(1))).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('submits an empty optional number as null', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const template = createTemplate([createProperty({name: 'count', type: 'number', min: 1})]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);
        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalledWith({count: null});
    });

    it('does not require optional text field', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'nickname', type: 'text', required: false});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalled();
    });
});

describe('HalFormsForm — multi: true (backend shorthand for multiple)', () => {
    it('initializes field with multi:true as empty array when no data provided', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'memberIds', type: 'UUID', multi: true});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalledWith(
            expect.objectContaining({memberIds: []})
        );
    });

    it('initializes field with multi:true as existing array when data provided', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'memberIds', type: 'UUID', multi: true});
        const template = createTemplate([prop]);
        const existingIds = ['id-1', 'id-2'];

        render(<HalFormsForm data={{memberIds: existingIds}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalledWith(
            expect.objectContaining({memberIds: existingIds})
        );
    });
});

describe('HalFormsForm onSubmit value sanitization', () => {
    it('submits null instead of empty string for unfilled text field', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'bankAccountNumber', type: 'text'});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalledWith(
            expect.objectContaining({bankAccountNumber: null})
        );
    });

    it('submits null instead of empty string for object-type field', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'guardian', type: 'GuardianDTO'});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalledWith(
            expect.objectContaining({guardian: null})
        );
    });

    it('preserves non-empty string values on submit', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const prop = createProperty({name: 'firstName', type: 'text'});
        const template = createTemplate([prop]);

        render(<HalFormsForm data={{firstName: 'Jan'}} template={template} onSubmit={onSubmit} />);

        await userEvent.click(screen.getByRole('button', {name: /odeslat/i}));

        expect(onSubmit).toHaveBeenCalledWith(
            expect.objectContaining({firstName: 'Jan'})
        );
    });
});

describe('HalFormsForm — conditional boolean checkboxes (event-shared-transport-accommodation 6.2/6.3)', () => {
    // Registration / edit-registration templates carry wantsShared* properties
    // (type "Boolean") only for the offers the event enables — the form must
    // render a checkbox iff the property is present.
    it('renders a checkbox for a Boolean property present in the template', () => {
        const template = createTemplate([
            createProperty({name: 'siCardNumber', type: 'text'}),
            createProperty({name: 'wantsToRentSi', type: 'Boolean', prompt: undefined}),
        ]);
        renderForm(template);
        expect(screen.getByRole('checkbox')).toBeInTheDocument();
    });

    it('does not render a checkbox when no Boolean property is in the template', () => {
        const template = createTemplate([createProperty({name: 'siCardNumber', type: 'text'})]);
        renderForm(template);
        expect(screen.queryByRole('checkbox')).not.toBeInTheDocument();
    });

    it('prefills the checkbox from the data (edit-own-registration)', () => {
        const template = createTemplate([
            createProperty({name: 'wantsSharedAccommodation', type: 'Boolean', prompt: undefined}),
        ]);
        renderForm(template, {wantsSharedAccommodation: true});
        expect(screen.getByRole('checkbox')).toBeChecked();
    });

    it('leaves the checkbox unchecked by default when data omits the value', () => {
        const template = createTemplate([
            createProperty({name: 'wantsToRentSi', type: 'Boolean', prompt: undefined}),
        ]);
        renderForm(template);
        expect(screen.getByRole('checkbox')).not.toBeChecked();
    });
});

describe('HalFormsForm custom layout with HalFormsFormField', () => {
    it('shows a changed submitButtonLabel', () => {
        const template = createTemplate([createProperty()]);
        const ui = (label: string) => (
            <HalFormsForm data={{}} template={template} onSubmit={vi.fn()} submitButtonLabel={label}>
                <HalFormsFormField fieldName="submit"/>
            </HalFormsForm>
        );
        const {rerender} = render(ui('Uložit'));

        rerender(ui('Potvrdit'));

        expect(screen.getByRole('button', {name: 'Potvrdit'})).toBeInTheDocument();
    });
});

describe('HalFormsForm server errors', () => {
    const template = createTemplate([
        createProperty({name: 'name', prompt: 'Název'}),
        createProperty({name: 'votingDeadline', prompt: 'Termín'}),
    ]);

    const renderWithError = (serverError?: ApiError | null) => {
        const ui = (error?: ApiError | null) => (
            <HalFormsForm data={{name: 'Tier', votingDeadline: '2026-01-01'}} template={template} onSubmit={vi.fn()} serverError={error}/>
        );
        const view = render(ui(serverError));
        return {...view, setError: (error: ApiError | null) => view.rerender(ui(error))};
    };

    it('shows fieldErrors at their fields after the error arrives on an already mounted form', async () => {
        const {setError} = renderWithError(null);
        expect(screen.queryByText('nesmí být prázdné')).not.toBeInTheDocument();

        setError(new ApiError(400, {type: '/errors/validation-failed', fieldErrors: {name: 'nesmí být prázdné'}}));

        expect(await screen.findByText('nesmí být prázdné')).toBeInTheDocument();
    });

    it('keeps entered values when the error is applied', async () => {
        const user = userEvent.setup();
        const {setError} = renderWithError(null);
        const input = screen.getByLabelText(/Název/);
        await user.clear(input);
        await user.type(input, 'Nový název');

        setError(new ApiError(400, {fieldErrors: {name: 'chyba'}}));

        expect(await screen.findByText('chyba')).toBeInTheDocument();
        expect(screen.getByLabelText(/Název/)).toHaveValue('Nový název');
    });

    it('shows the Czech text of a typed error at the field named by field', async () => {
        const {setError} = renderWithError(null);

        setError(new ApiError(400, {type: '/errors/voting-deadline-not-in-future', field: 'votingDeadline'}));

        expect(await screen.findByText('Uzávěrka výběru musí být v budoucnosti.')).toBeInTheDocument();
    });

    it('keeps the error when another field is left, until the rejected value changes', async () => {
        const user = userEvent.setup();
        const {setError} = renderWithError(null);
        setError(new ApiError(400, {fieldErrors: {name: 'chyba'}}));
        await screen.findByText('chyba');

        await user.click(screen.getByLabelText(/Termín/));
        await user.click(document.body);
        await new Promise(resolve => setTimeout(resolve, 50));
        expect(screen.getByText('chyba')).toBeInTheDocument();

        await user.type(screen.getByLabelText(/Název/), ' 2');
        await user.tab();
        await waitFor(() => expect(screen.queryByText('chyba')).not.toBeInTheDocument());
    });

    it('drops the error as soon as the rejected value changes and keeps the errors of other fields', async () => {
        const {setError} = renderWithError(null);
        setError(new ApiError(400, {fieldErrors: {name: 'chyba jména', votingDeadline: 'chyba termínu'}}));
        await screen.findByText('chyba jména');

        await userEvent.type(screen.getByLabelText(/Název/), ' 2');

        await waitFor(() => expect(screen.queryByText('chyba jména')).not.toBeInTheDocument());
        expect(screen.getByText('chyba termínu')).toBeInTheDocument();
        expect(screen.getByLabelText(/Název/)).toHaveFocus();
        expect(screen.queryByText(/povinn/i)).not.toBeInTheDocument();
    });

    it('shows the client error of the changed field when the new value is invalid', async () => {
        const requiredTemplate = createTemplate([createProperty({name: 'name', prompt: 'Název', required: true})]);
        render(
            <HalFormsForm
                data={{name: 'Tier'}}
                template={requiredTemplate}
                onSubmit={vi.fn()}
                serverError={new ApiError(400, {fieldErrors: {name: 'chyba jména'}})}
            />
        );
        await screen.findByText('chyba jména');

        await userEvent.clear(screen.getByLabelText(/Název/));

        await waitFor(() => expect(screen.queryByText('chyba jména')).not.toBeInTheDocument());
        expect(await screen.findByText(/povinn/i)).toBeInTheDocument();
    });

    it('allows submitting the rejected value again', async () => {
        const onSubmit = vi.fn();
        render(
            <HalFormsForm
                data={{name: 'Tier', votingDeadline: '2026-01-01'}}
                template={template}
                onSubmit={onSubmit}
                serverError={new ApiError(400, {fieldErrors: {name: 'chyba'}})}
            />
        );
        await screen.findByText('chyba');

        await userEvent.click(screen.getByRole('button', {name: 'Odeslat'}));

        await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    });

    it('applies an error that is present when the form mounts', async () => {
        renderWithError(new ApiError(400, {fieldErrors: {name: 'chyba při načtení'}}));

        expect(await screen.findByText('chyba při načtení')).toBeInTheDocument();
    });

    it('does not show an error for a typed error bound to no template field', () => {
        const { setError } = renderWithError(null);

        setError(new ApiError(400, {type: '/errors/voting-deadline-not-in-future', field: 'other'}));

        expect(screen.queryByText('Uzávěrka výběru musí být v budoucnosti.')).not.toBeInTheDocument();
    });

    it('ignores field errors whose key matches no template property', async () => {
        const {setError} = renderWithError(null);

        setError(new ApiError(400, {fieldErrors: {orphan: 'osiřelá chyba', name: 'chyba jména'}}));

        expect(await screen.findByText('chyba jména')).toBeInTheDocument();
        expect(screen.queryByText('osiřelá chyba')).not.toBeInTheDocument();
    });

    it('applies a nested key under its first-segment template property without showing a duplicate', async () => {
        const addressTemplate = createTemplate([createProperty({name: 'address', prompt: 'Adresa'})]);
        const {rerender} = render(
            <HalFormsForm data={{address: ''}} template={addressTemplate} onSubmit={vi.fn()}/>
        );

        rerender(
            <HalFormsForm
                data={{address: ''}}
                template={addressTemplate}
                onSubmit={vi.fn()}
                serverError={new ApiError(400, {fieldErrors: {'address.street': 'nesmí být prázdné'}})}
            />
        );

        expect(screen.queryAllByText("nesmí být prázdné").length).toBeLessThanOrEqual(1);
    });
});

describe('server errors of collection items', () => {
    const renderWithError = (property: HalFormsProperty, data: Record<string, unknown>, fieldErrors: Record<string, string>) =>
        render(
            <QueryClientProvider client={new QueryClient()}>
                <HalFormsForm
                    data={data}
                    template={createTemplate([property])}
                    onSubmit={vi.fn()}
                    serverError={new ApiError(400, {type: '/errors/validation-failed', fieldErrors})}
                />
            </QueryClientProvider>
        );

    it.each([
        {kind: 'a list of values', property: createProperty({name: 'tags', multi: true}), data: {tags: ['a', 'b']}},
        {
            kind: 'a multi select',
            property: createProperty({name: 'tags', multi: true, options: {inline: ['a', 'b']}}),
            data: {tags: ['a', 'b']},
        },
        {
            kind: 'a checkbox group',
            property: createProperty({name: 'tags', multi: true, type: 'checkboxGroup', options: {inline: ['a', 'b']}}),
            data: {tags: ['a', 'b']},
        },
    ])('shows the error of an item of $kind', async ({property, data}) => {
        renderWithError(property, data, {'tags[1]': 'Neplatný štítek'});

        expect(await screen.findByText('Neplatný štítek')).toBeInTheDocument();
    });

    it('moves the item errors with their items when an item is removed', async () => {
        renderWithError(createProperty({name: 'tags', multi: true}), {tags: ['a', 'b', 'c']}, {'tags[2]': 'Neplatný štítek'});
        await screen.findByText('Neplatný štítek');

        await userEvent.click(screen.getAllByRole('button', {name: labels.buttons.removeItem})[0]);

        const items = screen.getAllByTestId('collection-item');
        expect(items[1]).toHaveTextContent('Neplatný štítek');
        expect(items[0]).not.toHaveTextContent('Neplatný štítek');
    });

    it('keeps the error of a later item after an item is removed and another field is changed', async () => {
        renderWithError(createProperty({name: 'tags', multi: true}), {tags: ['a', 'b', 'c']}, {'tags[2]': 'Neplatný štítek'});
        await screen.findByText('Neplatný štítek');

        await userEvent.click(screen.getAllByRole('button', {name: labels.buttons.removeItem})[0]);
        await userEvent.type(screen.getByDisplayValue('b'), 'x');
        await userEvent.tab();
        await new Promise(resolve => setTimeout(resolve, 50));

        expect(screen.getAllByTestId('collection-item')[1]).toHaveTextContent('Neplatný štítek');
    });
});

describe('HalFormsForm field width of the application composite fields', () => {
    it.each(['AddressRequest', 'IdentityCardDto', 'TrainerLicenseDto'])('marks %s as a full width field', (type) => {
        const {container} = render(
            <QueryClientProvider client={new QueryClient()}>
                <HalFormsForm data={{}} template={createTemplate([createProperty({type})])} onSubmit={vi.fn()}
                              fieldsFactory={klabisFieldsFactory}/>
            </QueryClientProvider>
        );

        expect(container.querySelector('[data-full-width]')).toBeInTheDocument();
    });
});

describe('HalFormsForm — a property missing from the template is neither rendered nor sent', () => {
    const StrayValueField = ({conf}: {conf: HalFormsInputProps}) => {
        const {setFieldValue} = useFormikContext();
        return (
            <button type="button" onClick={() => void setFieldValue('offeredCarSeats', 3)}>
                {conf.prop.prompt}
            </button>
        );
    };

    it('sends only the keys of template.properties on submit', async () => {
        const onSubmit = vi.fn().mockResolvedValue(undefined);
        const user = userEvent.setup();
        render(
            <HalFormsForm
                data={{testField: 'kept'}}
                template={createTemplate([createProperty({prompt: 'Set stray value'})])}
                onSubmit={onSubmit}
                submitButtonLabel="Send"
                fieldsFactory={(_type, conf) => <StrayValueField conf={conf}/>}
            />
        );

        await user.click(screen.getByRole('button', {name: 'Set stray value'}));
        await user.click(screen.getByRole('button', {name: 'Send'}));

        await waitFor(() => expect(onSubmit).toHaveBeenCalled());
        expect(onSubmit.mock.calls[0][0]).toStrictEqual({testField: 'kept'});
    });

    it('reports the presence of a property through helpers.hasField', () => {
        render(
            <HalFormsForm
                data={{}}
                template={createTemplate([createProperty()])}
                onSubmit={vi.fn()}
                renderForm={({hasField}) => (
                    <p>{`testField: ${hasField('testField')}, missing: ${hasField('missing')}`}</p>
                )}
            />
        );

        expect(screen.getByText('testField: true, missing: false')).toBeInTheDocument();
    });

    it('still shows an error alert when renderField asks for a missing property', () => {
        render(
            <HalFormsForm
                data={{}}
                template={createTemplate([createProperty()])}
                onSubmit={vi.fn()}
                renderForm={({renderField}) => renderField('missing')}
            />
        );

        expect(screen.getByRole('alert')).toHaveTextContent(labels.errors.unexpectedError);
    });
});
