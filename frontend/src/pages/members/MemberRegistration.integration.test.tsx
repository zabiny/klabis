import '@testing-library/jest-dom';
import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import type {HalFormsTemplate} from '../../api';
import {HalFormsForm} from '../../components/HalNavigator2/halforms/HalFormsForm.tsx';
import {klabisFieldsFactory} from '../../components/KlabisFieldsFactory';
import {ApiError} from '../../api/authorizedFetch.ts';
import {RegistrationContactSection, RegistrationGuardianSections} from './RegistrationGuardianSections.tsx';


const guardianProfiles = vi.hoisted(() => ({current: undefined as Record<string, unknown> | undefined}));
const requestedUrls = vi.hoisted(() => [] as string[]);
const candidates = vi.hoisted(() => [
    {value: 'user-1', prompt: 'Jana Nováková'},
    {value: 'user-2', prompt: 'Petr Svoboda'},
]);
vi.mock('../../hooks/useAuthorizedFetch', () => ({
    useAuthorizedQuery: vi.fn((url: string, options?: { enabled?: boolean; select?: (data: unknown) => unknown }) => {
        if (options?.enabled === false) return {data: undefined, isLoading: false, error: null};
        if (url.startsWith('/legal-guardians/')) {
            requestedUrls.push(url);
            return {data: guardianProfiles.current, isLoading: false, error: null};
        }
        return {data: options?.select ? options.select(candidates) : candidates, isLoading: false, error: null};
    }),
    useAuthorizedMutation: vi.fn(),
}));
vi.mock('../../hooks/useEventTypes', () => ({useEventTypes: () => ({eventTypes: [], isLoading: false})}));
vi.mock('../../hooks/useMembershipFeeTypeOptions', () => ({useMembershipFeeTypeOptions: () => []}));

const prop = (p: Record<string, unknown>) => p as unknown as HalFormsTemplate['properties'][number];

const template: HalFormsTemplate = {
    method: 'POST',
    target: '/api/members',
    title: 'Registrovat člena',
    properties: [
        prop({name: 'firstName', prompt: 'Jméno', type: 'text'}),
        prop({name: 'lastName', prompt: 'Příjmení', type: 'text'}),
        prop({name: 'dateOfBirth', prompt: 'Datum narození', type: 'date'}),
        prop({name: 'email', prompt: 'E-mail', type: 'email'}),
        prop({name: 'phone', prompt: 'Telefon', type: 'tel'}),
        prop({
            name: 'legalGuardians', prompt: 'Zástupci', type: 'LegalGuardianInputRequest', multi: true,
            options: {link: {href: '/api/legal-guardian-options'}},
        }),
        prop({
            name: 'legalGuardianUserId', prompt: 'Zástupce', type: 'UserId',
            options: {link: {href: '/api/legal-guardian-options?kind=LEGAL_GUARDIAN'}},
        }),
    ],
};

const textbox = (label: string) => screen.getByRole('textbox', {name: label});
const dateOfBirth = () => screen.getByLabelText('Datum narození');

/** The new guardian repeats the labels of the member's own fields and is rendered after them. */
const guardianTextbox = (label: string) => {
    const fields = screen.getAllByRole('textbox', {name: new RegExp(`^${label}`)});
    expect(fields).toHaveLength(2);
    return fields[1];
};

const renderForm = (onSubmit = vi.fn().mockResolvedValue(undefined), serverError?: ApiError | null, initialTakeOverId?: string) => {
    render(
        <HalFormsForm
            data={{}}
            template={template}
            onSubmit={onSubmit}
            serverError={serverError}
            fieldsFactory={klabisFieldsFactory}
            renderForm={({renderInput, renderField}) => {
                const hasField = (n: string) => template.properties.some(p => p.name === n);
                return (
                    <div>
                        {renderInput('firstName')}
                        {renderInput('lastName')}
                        {renderInput('dateOfBirth')}
                        <RegistrationContactSection renderInput={renderInput} hasField={hasField}/>
                        <RegistrationGuardianSections renderInput={renderInput} hasField={hasField} initialTakeOverId={initialTakeOverId}/>
                        {renderField('submit')}
                    </div>
                );
            }}
        />,
    );
    return onSubmit;
};

const setBirthDate = async (value: string) => {
    await userEvent.type(dateOfBirth(), value);
};

describe('member registration form sections', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        guardianProfiles.current = undefined;
        requestedUrls.length = 0;
    });

    it('shows only the takeover section until date of birth is filled', () => {
        renderForm();
        expect(screen.queryByText('ZÁKONNÍ ZÁSTUPCI')).not.toBeInTheDocument();
        expect(screen.getByText('PŘEVZETÍ ZÁKONNÉHO ZÁSTUPCE')).toBeInTheDocument();
    });

    it('registers a minor with a new guardian and optional own contacts', async () => {
        const onSubmit = renderForm();
        await userEvent.type(textbox('Jméno'), 'Karel');
        await userEvent.type(textbox('Příjmení'), 'Malý');
        await setBirthDate('2015-05-05');

        expect(screen.getByText('ZÁKONNÍ ZÁSTUPCI')).toBeInTheDocument();
        expect(screen.queryByText('E-mail *')).not.toBeInTheDocument();

        await userEvent.click(screen.getByRole('button', {name: 'Přidat'}));
        await userEvent.click(screen.getByRole('button', {name: 'Založit nového zástupce'}));
        await userEvent.type(guardianTextbox('Jméno'), 'Eva');
        await userEvent.type(guardianTextbox('Příjmení'), 'Malá');
        await userEvent.type(guardianTextbox('E-mail'), 'eva@example.com');
        await userEvent.type(guardianTextbox('Telefon'), '+420777111222');
        await userEvent.click(screen.getByRole('button', {name: 'Odeslat'}));

        await waitFor(() => expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({
            firstName: 'Karel',
            dateOfBirth: '2015-05-05',
            legalGuardians: [{firstName: 'Eva', lastName: 'Malá', email: 'eva@example.com', phone: '+420777111222'}],
        })));
    });

    it('preselects the taking-over guardian and prefills data from the profile', async () => {
        guardianProfiles.current = {
            userId: 'user-1', firstName: 'Jana', lastName: 'Nováková',
            email: 'jana@example.com', phone: '+420601000000', loginName: 'EXT0001',
        };
        const onSubmit = renderForm(undefined, undefined, 'user-1');

        await waitFor(() => expect(textbox('Jméno')).toHaveValue('Jana'));
        expect(requestedUrls).toContain('/legal-guardians/user-1');
        expect(textbox('E-mail')).toHaveValue('jana@example.com');

        await setBirthDate('1985-01-01');
        await userEvent.click(screen.getByRole('button', {name: 'Odeslat'}));
        await waitFor(() => expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({
            legalGuardianUserId: 'user-1',
        })));
    });

    it('registers an adult taking over a guardian, prefilling data from the guardian profile', async () => {
        guardianProfiles.current = {
            userId: 'user-1', firstName: 'Jana', lastName: 'Nováková',
            email: 'jana@example.com', phone: '+420601000000', loginName: 'EXT0001',
        };
        const onSubmit = renderForm();
        await setBirthDate('1985-01-01');

        expect(screen.getByText('PŘEVZETÍ ZÁKONNÉHO ZÁSTUPCE')).toBeInTheDocument();
        expect(screen.queryByText('ZÁKONNÍ ZÁSTUPCI')).not.toBeInTheDocument();
        expect(screen.getByText('E-mail *')).toBeInTheDocument();

        await userEvent.selectOptions(screen.getByRole('combobox'), 'user-1');

        await waitFor(() => expect(textbox('Jméno')).toHaveValue('Jana'));
        expect(requestedUrls).toContain('/legal-guardians/user-1');
        expect(textbox('Příjmení')).toHaveValue('Nováková');
        expect(textbox('E-mail')).toHaveValue('jana@example.com');
        expect(textbox('Telefon')).toHaveValue('+420601000000');

        await userEvent.click(screen.getByRole('button', {name: 'Odeslat'}));
        await waitFor(() => expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({
            legalGuardianUserId: 'user-1',
            email: 'jana@example.com',
        })));
    });

    it('keeps the chosen takeover guardian when the birth date turns the member into a minor', async () => {
        guardianProfiles.current = {firstName: 'Jana', lastName: 'N', email: 'j@e.cz', phone: '+420601000000'};
        const onSubmit = renderForm();
        await setBirthDate('1985-01-01');
        await userEvent.selectOptions(screen.getByRole('combobox'), 'user-1');
        await waitFor(() => expect(textbox('Jméno')).toHaveValue('Jana'));

        await userEvent.clear(dateOfBirth());
        await setBirthDate('2015-05-05');
        await screen.findByText('ZÁKONNÍ ZÁSTUPCI');
        expect(screen.getByRole('combobox')).toHaveValue('user-1');
        await userEvent.click(screen.getByRole('button', {name: 'Odeslat'}));

        await waitFor(() => expect(onSubmit).toHaveBeenCalled());
        expect(onSubmit.mock.calls[0][0].legalGuardianUserId).toBe('user-1');
    });

    it('shows the backend minor-cannot-take-over-guardian error at the takeover picker', async () => {
        renderForm(undefined, new ApiError(400, {
            type: '/errors/minor-cannot-take-over-guardian',
            field: 'legalGuardianUserId',
        }));

        expect(await screen.findByText('Nezletilý člen nemůže převzít roli zákonného zástupce.')).toBeInTheDocument();
    });
});
