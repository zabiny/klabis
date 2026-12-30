import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {MemoryRouter} from 'react-router-dom';
import {Field, Form, Formik} from 'formik';
import {vi} from 'vitest';
import {renderRegistrationForm} from './RegistrationForm.tsx';
import {useInlineCreate} from '../../hooks/useInlineCreate.tsx';
import type {InlineFormHelpers} from '../../hooks/inlineForm.tsx';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {mockHalFormsTemplate} from '../../__mocks__/halData.ts';
import type {HalFormsTemplate} from '../../api';
import {createMockResponse} from '../../__mocks__/mockFetch';

vi.mock('./RegistrationGuardianSections.tsx', () => ({
    RegistrationGuardianSections: () => null,
    RegistrationContactSection: () => null,
}));

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

const helpers = {
    renderInput: (name: string) => name === 'address'
        ? <Field key={name} as="input" data-testid="input-address-country" name="address.country"/>
        : <Field key={name} as="input" data-testid={`input-${name}`} name={name}/>,
    renderField: () => null,
    hasField: (name: string) => ['nationality', 'birthNumber'].includes(name),
    hasType: (type: string) => type === 'AddressRequest',
} as unknown as InlineFormHelpers;

const renderForm = (initialValues: Record<string, unknown>) =>
    render(
        <Formik initialValues={initialValues} onSubmit={vi.fn()}>
            <Form>{renderRegistrationForm()(helpers)}</Form>
        </Formik>
    );

describe('renderRegistrationForm nationality default', () => {
    it('starts with CZ nationality and shows the birth number when empty', async () => {
        renderForm({nationality: '', birthNumber: ''});

        expect(await screen.findByTestId('input-nationality')).toHaveValue('CZ');
        expect(screen.getByText('Rodné číslo')).toBeInTheDocument();
    });

    it('keeps an existing nationality', () => {
        renderForm({nationality: 'SK', birthNumber: ''});

        expect(screen.getByTestId('input-nationality')).toHaveValue('SK');
    });
});

describe('renderRegistrationForm address country default', () => {
    it('starts with CZ address country when empty', async () => {
        renderForm({nationality: 'SK', birthNumber: '', address: {country: ''}});

        expect(await screen.findByTestId('input-address-country')).toHaveValue('CZ');
    });

    it('keeps an existing address country', () => {
        renderForm({nationality: 'SK', birthNumber: '', address: {country: 'DE'}});

        expect(screen.getByTestId('input-address-country')).toHaveValue('DE');
    });
});

const RegistrationPage = ({template, onCancel}: { template: HalFormsTemplate; onCancel: () => void }) => {
    const create = useInlineCreate({_links: {self: {href: '/api/members'}}, _templates: {registerMember: template}}, 'registerMember', {
        layout: renderRegistrationForm(),
    });
    return create.form() ?? <button type="button" onClick={() => create.open({onCancel})}>open</button>;
};

describe('member registration refused by the server', () => {
    afterEach(() => vi.unstubAllGlobals());

    it('shows that no registration number is free and keeps the entered data', async () => {
        const fetchSpy = vi.fn().mockResolvedValue(createMockResponse(
            {type: '/errors/no-free-registration-number', status: 400, birthYear: 1995, gender: 'MALE'},
            400,
            {'Content-Type': 'application/problem+json'},
        ));
        vi.stubGlobal('fetch', fetchSpy);
        const template = mockHalFormsTemplate({
            method: 'POST',
            target: '/api/members',
            properties: [
                {name: 'firstName', prompt: 'Jméno', type: 'text'},
                {name: 'lastName', prompt: 'Příjmení', type: 'text'},
                {name: 'dateOfBirth', prompt: 'Datum narození', type: 'date'},
            ],
        });
        const onCancel = vi.fn();
        render(
            <QueryClientProvider client={new QueryClient()}>
                <MemoryRouter>
                    <ToastProvider>
                        <RegistrationPage template={template} onCancel={onCancel}/>
                    </ToastProvider>
                </MemoryRouter>
            </QueryClientProvider>
        );
        await userEvent.click(screen.getByRole('button', {name: 'open'}));
        const input = (label: string) => screen.getByLabelText(label);
        await userEvent.type(input('Jméno'), 'Karel');
        await userEvent.type(input('Příjmení'), 'Malý');
        await userEvent.type(input('Datum narození'), '1995-05-05');

        await userEvent.click(screen.getByRole('button', {name: 'Odeslat'}));

        expect(await screen.findByText('Pro muže ročníku 1995 už není volné registrační číslo.')).toBeInTheDocument();
        expect(fetchSpy).toHaveBeenCalledTimes(1);
        expect(input('Jméno')).toHaveValue('Karel');
        expect(input('Příjmení')).toHaveValue('Malý');
        expect(input('Datum narození')).toHaveValue('1995-05-05');
        expect(onCancel).not.toHaveBeenCalled();
    });
});
