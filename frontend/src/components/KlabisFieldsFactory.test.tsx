import React from 'react';
import {render, screen, within, waitFor} from '@testing-library/react';
import {Form, Formik} from 'formik';
import {vi} from 'vitest';
import userEvent from '@testing-library/user-event';
import {stubFetch} from '../__mocks__/halDialogTest.tsx';
import {QueryWrapper} from '../__mocks__/queryWrapper.tsx';
import {labels} from '../localization';
import {klabisFieldsFactory} from './KlabisFieldsFactory';
import type {HalFormsInputProps} from './HalNavigator2/halforms';
import {HalFormsForm} from './HalNavigator2/halforms/HalFormsForm.tsx';

const MEMBERS_HREF = 'http://localhost:8443/api/members/options';
const GUARDIANS_HREF = 'http://localhost:8443/api/legal-guardian-options';

// Each endpoint answers only its own options, so an option on screen proves which link was followed
const respond = (url: string): unknown => {
    if (url.endsWith('/members/options')) return [{value: 'm1', prompt: 'Jan Novák'}, {value: 'm2', prompt: 'Eva Svobodová'}];
    if (url.endsWith('/legal-guardian-options')) return [{value: 'g1', prompt: 'Marie Zástupcová'}];
    if (url.endsWith('/event-types')) {
        return {_embedded: {eventTypes: [
            {id: 'uuid-race', name: 'Závod', color: 'red', sortOrder: 1},
            {id: 'uuid-training', name: 'Trénink', color: 'blue', sortOrder: 2},
        ]}};
    }
    if (url.endsWith('/membership-fee-types')) {
        return {_embedded: {feeTypes: [{id: 'uuid-type-a', name: 'Základní'}, {id: 'uuid-type-b', name: 'Premium'}]}};
    }
    return {};
};

const renderField = (field: React.ReactElement | null, initialValues: Record<string, unknown> = {}) => {
    if (!field) throw new Error('Factory returned null');
    return render(
        <Formik initialValues={initialValues} onSubmit={vi.fn()}>
            <Form>{field}</Form>
        </Formik>,
        {wrapper: QueryWrapper},
    );
};

const memberSearchBoxes = () => screen.queryAllByRole('textbox', {name: labels.ui.optionSearch});

const optionValues = (select: HTMLElement) =>
    within(select).getAllByRole('option').map(option => option.getAttribute('value')).filter(Boolean);

function createMockSubElementProps(): HalFormsInputProps['subElementProps'] {
    return vi.fn((attrName: string, configuration?: { prompt?: string; type?: string }) => ({
        prop: {
            name: `parent.${attrName}`,
            prompt: configuration?.prompt,
            type: configuration?.type || 'text',
        },
        errorText: undefined,
        subElementProps: vi.fn(),
    })) as unknown as HalFormsInputProps['subElementProps'];
}

function createMockConf(overrides: Partial<HalFormsInputProps> & { prop: HalFormsInputProps['prop'] }): HalFormsInputProps {
    return {
        errorText: undefined,
        subElementProps: createMockSubElementProps(),
        ...overrides,
    };
}

describe('KlabisFieldsFactory', () => {

    beforeEach(() => {
        stubFetch(respond);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    describe('MemberId field type', () => {

        it('should render HalFormsMemberId for MemberId type', () => {
            const mockConf = createMockConf({
                prop: {name: 'assignedMemberId', prompt: 'Select Member', type: 'MemberId'},
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {assignedMemberId: ''});

            expect(screen.getByRole('combobox', {name: 'Select Member'})).toBeInTheDocument();
            expect(memberSearchBoxes()).toHaveLength(1);
        });

        it('should pass through the backend-provided options.link untouched', async () => {
            const mockConf = createMockConf({
                prop: {name: 'memberId', prompt: 'Choose Member', type: 'MemberId', options: {link: {href: MEMBERS_HREF}}},
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {memberId: ''});

            expect(await screen.findByRole('option', {name: 'Jan Novák'})).toBeInTheDocument();
            expect(screen.getByRole('combobox', {name: 'Choose Member'})).toHaveAttribute('name', 'memberId');
        });

        it('should preserve the original prompt from prop', () => {
            const mockConf = createMockConf({
                prop: {name: 'coordinatorId', prompt: 'Assign Coordinator', type: 'MemberId'},
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {coordinatorId: ''});

            expect(screen.getByRole('combobox', {name: 'Assign Coordinator'})).toBeInTheDocument();
        });

        it('should handle error text when provided', () => {
            const mockConf = createMockConf({
                prop: {name: 'memberId', prompt: 'Member', type: 'MemberId', required: true},
                errorText: 'Member selection is required',
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {memberId: ''});

            expect(screen.getByText('Member selection is required')).toBeInTheDocument();
        });

        // D7: the base factory detects that a custom widget exists for "MemberId" (by probing
        // with a single-value-shaped conf) and, for a multi property, renders one row per item
        // through that same widget via HalFormsCollectionField — the member picker's options
        // link is shared across all rows.
        it('should render one HalFormsMemberId row per item for a multi MemberId field, via HalFormsCollectionField', () => {
            const mockConf = createMockConf({
                prop: {name: 'memberIds', prompt: 'Vyberte členy', type: 'MemberId', multiple: true},
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {memberIds: ['m1', 'm2']});

            expect(screen.getAllByTestId('collection-item')).toHaveLength(2);
            expect(memberSearchBoxes()).toHaveLength(2);
        });

        it('should pass through the backend-provided options.link to each row of a multi MemberId field', async () => {
            const mockConf = createMockConf({
                prop: {
                    name: 'memberIds', prompt: 'Vyberte členy', type: 'MemberId', multiple: true,
                    options: {link: {href: MEMBERS_HREF}},
                },
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {memberIds: ['m1', 'm2']});

            await waitFor(() => expect(screen.getAllByRole('option', {name: 'Jan Novák'})).toHaveLength(2));
            expect(memberSearchBoxes()).toHaveLength(2);
        });

        it('should preserve the original prompt as the collection header for a multi MemberId field', () => {
            const mockConf = createMockConf({
                prop: {name: 'memberIds', prompt: 'Členové rodiny', type: 'MemberId', multiple: true},
            });

            renderField(klabisFieldsFactory('MemberId', mockConf), {memberIds: ['m1']});

            expect(screen.getByText('Členové rodiny')).toBeInTheDocument();
        });
    });

    // A family group parent is a user of the system and need not be a club member, so the API
    // types the add-parent / create-group field as "UserId" instead of "MemberId". The options
    // still come from listMemberOptions (whose UUIDs are identical), so the member picker — not a
    // plain select — is what the field needs.
    describe('UserId field type', () => {

        it('should render the member picker for a UserId field', async () => {
            const mockConf = createMockConf({
                prop: {name: 'userId', prompt: 'Rodič', type: 'UserId', options: {link: {href: MEMBERS_HREF}}},
            });

            renderField(klabisFieldsFactory('UserId', mockConf), {userId: ''});

            expect(await screen.findByRole('option', {name: 'Jan Novák'})).toBeInTheDocument();
            expect(memberSearchBoxes()).toHaveLength(1);
        });

        it('should preserve the original field name and prompt', () => {
            const mockConf = createMockConf({
                prop: {name: 'userId', prompt: 'Rodič', type: 'UserId'},
            });

            renderField(klabisFieldsFactory('UserId', mockConf), {userId: ''});

            expect(screen.getByRole('combobox', {name: 'Rodič'})).toHaveAttribute('name', 'userId');
        });

        it('should respect inline options instead of the member picker', () => {
            const mockConf = createMockConf({
                prop: {name: 'userId', prompt: 'Rodič', type: 'UserId', options: {inline: [{value: 'u1', prompt: 'Jana'}]}},
            });

            renderField(klabisFieldsFactory('UserId', mockConf), {userId: ''});

            expect(within(screen.getByRole('combobox', {name: 'Rodič'})).getByRole('option', {name: 'Jana'}))
                .toBeInTheDocument();
            expect(memberSearchBoxes()).toHaveLength(0);
        });
    });

    describe('AddressRequest field type', () => {
        it('should call subElementProps with "street" (not "streetAndNumber")', () => {
            const mockSubElementProps = createMockSubElementProps();
            const mockConf = createMockConf({
                prop: {name: 'address', prompt: 'Adresa', type: 'AddressRequest'},
                subElementProps: mockSubElementProps,
            });

            renderField(klabisFieldsFactory('AddressRequest', mockConf));

            expect(mockSubElementProps).toHaveBeenCalledWith('street', {prompt: 'Ulice'});
            expect(mockSubElementProps).toHaveBeenCalledWith('city', {prompt: 'Město'});
            expect(mockSubElementProps).toHaveBeenCalledWith('postalCode', {prompt: 'PSČ'});
            expect(mockSubElementProps).toHaveBeenCalledWith('country', {prompt: 'Stát', type: 'Country'});
            expect(mockSubElementProps).not.toHaveBeenCalledWith('streetAndNumber', expect.anything());
        });
    });

    describe('AgeRangeRequest field type', () => {

        it('should call subElementProps with "minAge" and "maxAge" as number fields', () => {
            const mockSubElementProps = createMockSubElementProps();
            const mockConf = createMockConf({
                prop: {name: 'ageRange', prompt: 'Věkové rozmezí', type: 'AgeRangeRequest'},
                subElementProps: mockSubElementProps,
            });

            renderField(klabisFieldsFactory('AgeRangeRequest', mockConf));

            expect(mockSubElementProps).toHaveBeenCalledWith('minAge', {prompt: 'Min. věk', type: 'number'});
            expect(mockSubElementProps).toHaveBeenCalledWith('maxAge', {prompt: 'Max. věk', type: 'number'});
        });
    });

    describe('IdentityCardDto field type', () => {

        it('should call subElementProps with "cardNumber" and "validityDate"', () => {
            const mockSubElementProps = createMockSubElementProps();
            const mockConf = createMockConf({
                prop: {name: 'identityCard', prompt: 'Občanský průkaz', type: 'IdentityCardDto'},
                subElementProps: mockSubElementProps,
            });

            renderField(klabisFieldsFactory('IdentityCardDto', mockConf));

            expect(mockSubElementProps).toHaveBeenCalledWith('cardNumber', {prompt: 'Číslo OP'});
            expect(mockSubElementProps).toHaveBeenCalledWith('validityDate', {prompt: 'Platnost OP', type: 'date'});
            expect(mockSubElementProps).not.toHaveBeenCalledWith('number', expect.anything());
            expect(mockSubElementProps).not.toHaveBeenCalledWith('expiryDate', expect.anything());
        });
    });

    describe('MedicalCourseDto field type', () => {

        it('should be registered and render sub-fields', () => {
            const mockSubElementProps = createMockSubElementProps();
            const mockConf = createMockConf({
                prop: {name: 'medicalCourse', prompt: 'Zdravotní kurz', type: 'MedicalCourseDto'},
                subElementProps: mockSubElementProps,
            });

            renderField(klabisFieldsFactory('MedicalCourseDto', mockConf));

            expect(mockSubElementProps).toHaveBeenCalledWith('completionDate', {prompt: 'Datum absolvování kurzu', type: 'date'});
            expect(mockSubElementProps).toHaveBeenCalledWith('validityDate', {prompt: 'Platnost', type: 'date'});
        });
    });

    describe('TrainerLicenseDto field type', () => {

        it('should be registered and render sub-fields', () => {
            const mockSubElementProps = createMockSubElementProps();
            const mockConf = createMockConf({
                prop: {name: 'trainerLicense', prompt: 'Trenérská licence', type: 'TrainerLicenseDto'},
                subElementProps: mockSubElementProps,
            });

            renderField(klabisFieldsFactory('TrainerLicenseDto', mockConf));

            expect(mockSubElementProps).toHaveBeenCalledWith('level', {prompt: 'Stupeň'});
            expect(mockSubElementProps).toHaveBeenCalledWith('validityDate', {prompt: 'Platnost', type: 'date'});
        });
    });

    // D7: "UUID" alone no longer implies a member picker (that regressed multi UUID fields with
    // link options — coordinators, disciplineIds — into a single select). The member picker is
    // used only for the explicit "MemberId" field type hint (see 'MemberId field type' above);
    // a bare "UUID" field renders by its options/basic type instead.
    describe('UUID field type (no member picker without the MemberId hint)', () => {

        it('should render nothing for a single UUID field with no options (no widget registered for bare UUID)', () => {
            const mockConf = createMockConf({
                prop: {name: 'someId', prompt: 'Some Id', type: 'UUID'},
            });

            const fieldElement = klabisFieldsFactory('UUID', mockConf);

            expect(fieldElement).toBeNull();
        });

        it('should render the plain select (not the member picker) for a single UUID field with options.link', async () => {
            const mockConf = createMockConf({
                prop: {name: 'memberId', prompt: 'Vyberte člena', type: 'UUID', options: {link: {href: MEMBERS_HREF}}},
            });

            renderField(klabisFieldsFactory('UUID', mockConf), {memberId: ''});

            expect(await screen.findByRole('option', {name: 'Jan Novák'})).toBeInTheDocument();
            expect(screen.getByRole('combobox', {name: 'Vyberte člena'})).toHaveAttribute('name', 'memberId');
            expect(memberSearchBoxes()).toHaveLength(0);
        });

        it('should render the plain select (not the member picker) when the backend sends inline options for a UUID field', () => {
            const mockConf = createMockConf({
                prop: {name: 'level', prompt: 'Úroveň', type: 'UUID', options: {inline: [{value: 'a', prompt: 'A'}]}},
            });

            renderField(klabisFieldsFactory('UUID', mockConf), {level: ''});

            expect(within(screen.getByRole('combobox', {name: 'Úroveň'})).getByRole('option', {name: 'A'}))
                .toBeInTheDocument();
            expect(memberSearchBoxes()).toHaveLength(0);
        });

        // Regression test: before the fix, a multi UUID field with backend-provided
        // options.link fell through to the single-value member picker (HalFormsMemberId),
        // submitting a scalar instead of an array — this is exactly the coordinators/
        // disciplineIds bug. Now, since "UUID" has no registered custom widget, it falls to
        // the generic multi-select — per row member pickers are reserved for the "MemberId"
        // field type hint (see 'MemberId field type' describe block above).
        it('should render the generic multi-select (not per-row member pickers) for a multi UUID field with options.link', async () => {
            const user = userEvent.setup();
            const mockConf = createMockConf({
                prop: {
                    name: 'memberIds', prompt: 'Vyberte členy', type: 'UUID', multiple: true,
                    options: {link: {href: MEMBERS_HREF}},
                },
            });

            renderField(klabisFieldsFactory('UUID', mockConf), {memberIds: ['m1']});

            expect(await screen.findByRole('button', {name: `${labels.buttons.removeItem} Jan Novák`})).toBeInTheDocument();
            await user.click(screen.getByRole('combobox', {name: 'Vyberte členy'}));
            expect(screen.getByRole('option', {name: 'Eva Svobodová'})).toBeInTheDocument();
            expect(memberSearchBoxes()).toHaveLength(0);
            expect(screen.queryByTestId('collection-item')).not.toBeInTheDocument();
        });

        it('should render nothing per row for a multi UUID field without options (no widget registered for bare UUID)', () => {
            const mockConf = createMockConf({
                prop: {name: 'memberIds', prompt: 'Vyberte členy', type: 'UUID', multi: true},
            });

            renderField(klabisFieldsFactory('UUID', mockConf), {memberIds: ['m1']});

            // Falls back to HalFormsCollectionField (no custom widget, no options), but each
            // row itself has nothing to render for bare "UUID" — no member picker appears.
            expect(screen.getAllByTestId('collection-item')).toHaveLength(1);
            expect(memberSearchBoxes()).toHaveLength(0);
            expect(screen.queryByRole('combobox')).not.toBeInTheDocument();
        });
    });

    describe('LegalGuardianInputRequest field type', () => {

        const optionsLink = {link: {href: GUARDIANS_HREF}};

        it('should delegate the multi property to HalFormsCollectionField', () => {
            const mockConf = createMockConf({
                prop: {name: 'legalGuardians', prompt: 'Zástupci', type: 'LegalGuardianInputRequest', multiple: true, options: optionsLink},
            });

            renderField(klabisFieldsFactory('LegalGuardianInputRequest', mockConf), {legalGuardians: []});

            expect(screen.getByRole('button', {name: labels.buttons.addItem})).toBeInTheDocument();
            expect(screen.queryByTestId('collection-item')).not.toBeInTheDocument();
        });

        it('should render each item as an existing-guardian picker using the collection options link', async () => {
            const mockConf = createMockConf({
                prop: {name: 'legalGuardians.0', prompt: 'Zástupci', type: 'LegalGuardianInputRequest', options: optionsLink},
            });

            renderField(klabisFieldsFactory('LegalGuardianInputRequest', mockConf), {legalGuardians: [{}]});

            expect(await screen.findByRole('option', {name: 'Marie Zástupcová'})).toBeInTheDocument();
            expect(screen.getByRole('combobox', {name: labels.ui.legalGuardianPickExisting}))
                .toHaveAttribute('name', 'parent.userId');
        });
    });

    describe('PaymentRuleRequest field type', () => {

        const renderRule = () => renderField(klabisFieldsFactory('PaymentRuleRequest', createMockConf({
            prop: {name: 'rules.0', prompt: 'Pravidlo', type: 'PaymentRuleRequest'},
        })));

        it('should delegate to HalFormsCollectionField for multiple/collection PaymentRuleRequest', () => {
            const mockConf = createMockConf({
                prop: {name: 'rules', prompt: 'Pravidla', type: 'PaymentRuleRequest', multiple: true},
            });

            renderField(klabisFieldsFactory('PaymentRuleRequest', mockConf), {rules: []});

            expect(screen.getByText('Pravidla')).toBeInTheDocument();
            expect(screen.getByRole('button', {name: labels.buttons.addItem})).toBeInTheDocument();
        });

        it('should render eventTypeId as a select with event type options', async () => {
            renderRule();

            const select = screen.getByRole('combobox', {name: labels.eventForm.fields.eventTypeId});
            // subElementProps mock returns "parent.<attr>" as the field name
            expect(select).toHaveAttribute('name', 'parent.eventTypeId');
            expect(await within(select).findByRole('option', {name: 'Závod'})).toHaveValue('uuid-race');
            expect(within(select).getByRole('option', {name: 'Trénink'})).toHaveValue('uuid-training');
        });

        it('should render ruleType as a select with PERCENTAGE and FIXED_AMOUNT options', () => {
            renderRule();

            const select = screen.getByRole('combobox', {name: labels.fields.ruleType});
            expect(select).toHaveAttribute('name', 'parent.ruleType');
            expect(optionValues(select)).toEqual(['PERCENTAGE', 'FIXED_AMOUNT']);
        });

        it('should render rankingShortName and percent as inputs and fixedAmount as a money field', () => {
            renderRule();

            expect(screen.getByRole('textbox', {name: labels.membershipFees.rankingCode}))
                .toHaveAttribute('name', 'parent.rankingShortName');
            expect(screen.getByRole('spinbutton', {name: labels.fields.percent}))
                .toHaveAttribute('name', 'parent.percent');
            const amount = screen.getByRole('textbox', {name: labels.fields.fixedAmount});
            expect(amount).toHaveAttribute('name', 'parent.fixedAmount');
            expect(amount).toHaveAttribute('placeholder', labels.moneyInput.placeholder);
        });
    });

    describe('yearly fee', () => {

        it.each([
            ['another currency', '2 EUR', 'Příspěvky jsou v Kč.'],
            ['zero', '0', 'Částka musí být větší než 0.'],
        ])('refuses %s', async (_title, typed, message) => {
            const user = userEvent.setup();
            const onSubmit = vi.fn();
            render(
                <HalFormsForm
                    data={{}}
                    template={{method: 'POST', properties: [{name: 'yearlyFee', prompt: 'Roční poplatek', type: 'Money'}]}}
                    fieldsFactory={klabisFieldsFactory}
                    onSubmit={onSubmit}
                />
            );

            await user.type(screen.getByRole('textbox', {name: /Roční poplatek/}), `${typed}{Enter}`);

            expect(await screen.findByText(message)).toBeInTheDocument();
            expect(onSubmit).not.toHaveBeenCalled();
        });
    });

    describe('MembershipFeeTypeMultiSelect field type', () => {

        it('renders the field with the fee types as options', async () => {
            const mockConf = createMockConf({
                prop: {name: 'typeIds', prompt: 'Výběr tarifů', type: 'MembershipFeeTypeMultiSelect'},
            });

            renderField(klabisFieldsFactory('MembershipFeeTypeMultiSelect', mockConf), {typeIds: []});

            expect(screen.getByText('Výběr tarifů')).toBeInTheDocument();
            expect(await screen.findByRole('checkbox', {name: 'Základní'})).toBeInTheDocument();
            expect(screen.getByRole('checkbox', {name: 'Premium'})).toBeInTheDocument();
        });
    });

    describe('fallback behavior', () => {

        it('should return null for unknown field types', () => {
            const mockConf = createMockConf({
                prop: {name: 'test', type: 'unknownType'},
            });

            const result = klabisFieldsFactory('unknownType', mockConf);
            expect(result).toBeNull();
        });
    });
});
