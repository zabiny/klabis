import '@testing-library/jest-dom';
import {render, screen, waitFor, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {RulesTable} from './RulesTable';
import {HalRouteContext} from '../../contexts/halRouteContext.ts';
import {ToastProvider} from '../../contexts/ToastContext.tsx';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {HalFormsForm} from '../HalNavigator2/halforms/HalFormsForm.tsx';
import {klabisFieldsFactory} from '../KlabisFieldsFactory.tsx';
import {ApiError} from '../../api/apiError.ts';
import {halRouteValue, stubFetch, ToastProbe, createTestQueryClient, LocationProbe} from '../../__mocks__/halDialogTest.tsx';
import type {HalFormsTemplate, HalResponse} from '../../api';

vi.mock('../../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({access_token: 'test-token', token_type: 'Bearer'}),
    },
}));

interface PaymentRuleItem {
    eventTypeId: string;
    rankingShortName: string;
    ruleType: 'PERCENTAGE' | 'FIXED_AMOUNT';
    percentage?: number;
    fixedAmount?: string;
    _templates?: Record<string, HalFormsTemplate>;
}

const collectionHref = '/api/membership-fee-types/type-1/rules';

const sprintRule: PaymentRuleItem = {eventTypeId: 'sprint', rankingShortName: 'A', ruleType: 'PERCENTAGE', percentage: 50};
const relayRule: PaymentRuleItem = {
    eventTypeId: 'relay', rankingShortName: 'B', ruleType: 'FIXED_AMOUNT', fixedAmount: '1200 CZK',
};

const buildRulesCollection = (rules: PaymentRuleItem[], templates?: Record<string, HalFormsTemplate>): HalResponse => ({
    _embedded: {
        paymentRuleResponseList: rules.map(rule => ({
            ...rule,
            _links: {self: {href: `${collectionHref}/${rule.eventTypeId}/${rule.rankingShortName}`}},
        })),
    },
    _links: {self: {href: collectionHref}},
    ...(templates && {_templates: templates}),
});

const template = (title: string, method: 'POST' | 'PATCH' | 'DELETE') =>
    mockHalFormsTemplate({title, method, target: undefined, properties: []});

const addRuleWithRankingOptions = () => mockHalFormsTemplate({
    title: 'Přidat pravidlo',
    method: 'POST',
    properties: [{
        name: 'rankingShortName',
        prompt: 'Žebříček',
        type: 'text',
        options: {inline: [{value: 'ŽA', prompt: 'Žebříček A'}, {value: 'ŽB', prompt: 'Žebříček B'}]},
    }],
});

const renderTable = (collection: HalResponse) =>
    render(
        <QueryClientProvider client={createTestQueryClient()}>
            <MemoryRouter initialEntries={['/administration/membership-fee-types/type-1']}>
                <ToastProvider>
                    <HalRouteContext.Provider value={halRouteValue(collection, collectionHref)}>
                        <RulesTable/>
                    </HalRouteContext.Provider>
                    <ToastProbe/>
                    <LocationProbe/>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );

describe('RulesTable', () => {
    let writeCalls: ReturnType<typeof stubFetch>['writeCalls'];

    beforeEach(() => {
        vi.clearAllMocks();
        ({writeCalls} = stubFetch());
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    it('renders the section heading and the table headers', () => {
        renderTable(buildRulesCollection([]));

        expect(screen.getByRole('heading', {name: 'PRAVIDLA SPOLUÚČASTI'})).toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Typ závodu'})).toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Žebříček'})).toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Typ pravidla'})).toBeInTheDocument();
    });

    it('changes the colour of the add rule button under the mouse pointer', async () => {
        renderTable(buildRulesCollection([], {addRule: template('Přidat pravidlo', 'POST')}));

        expect(await screen.findByRole('button', {name: /přidat pravidlo/i}))
            .toHaveClass('hover:bg-surface-hover');
    });

    it('renders percentage and fixed amount rules', () => {
        renderTable(buildRulesCollection([sprintRule, relayRule]));

        expect(screen.getByRole('row', {name: /sprint A .*50 %/})).toBeInTheDocument();
        expect(screen.getByRole('row', {name: /relay B .*1 200 Kč/})).toBeInTheDocument();
    });

    it('shows the ranking label taken from the addRule template options', () => {
        renderTable(buildRulesCollection(
            [{...sprintRule, rankingShortName: 'ŽA'}],
            {addRule: addRuleWithRankingOptions()},
        ));

        expect(screen.getByText('Žebříček A')).toBeInTheDocument();
        expect(screen.queryByText('ŽA')).not.toBeInTheDocument();
    });

    it('falls back to the raw ranking code when the addRule template has no matching option', () => {
        renderTable(buildRulesCollection(
            [{...sprintRule, rankingShortName: 'unknown'}],
            {addRule: addRuleWithRankingOptions()},
        ));

        expect(screen.getByText('unknown')).toBeInTheDocument();
    });

    it.each<[string, RegExp, HalResponse, number]>([
        ['add button with the addRule template', /přidat pravidlo/i,
            buildRulesCollection([sprintRule], {addRule: template('Přidat pravidlo', 'POST')}), 1],
        ['no add button without the addRule template', /přidat pravidlo/i,
            buildRulesCollection([sprintRule]), 0],
        ['an edit button for each rule with the editRule template', /upravit pravidlo/i,
            buildRulesCollection([sprintRule, relayRule].map(rule => ({
                ...rule, _templates: {editRule: template('Upravit pravidlo', 'PATCH')},
            }))), 2],
        ['no edit button without the editRule template', /upravit pravidlo/i,
            buildRulesCollection([sprintRule]), 0],
        ['a delete button for each rule with the removeRule template', /smazat pravidlo/i,
            buildRulesCollection([sprintRule, relayRule].map(rule => ({
                ...rule, _templates: {removeRule: template('Smazat pravidlo', 'DELETE')},
            }))), 2],
        ['no delete button without the removeRule template', /smazat pravidlo/i,
            buildRulesCollection([sprintRule]), 0],
    ])('renders %s', (_title, name, collection, count) => {
        renderTable(collection);

        expect(screen.queryAllByRole('button', {name})).toHaveLength(count);
    });

    it('marks the delete button under the mouse pointer with the error hover colour', () => {
        renderTable(buildRulesCollection([
            {...sprintRule, _templates: {removeRule: template('Smazat pravidlo', 'DELETE')}},
        ]));

        expect(screen.getByRole('button', {name: /smazat pravidlo/i})).toHaveClass('hover:bg-surface-hover');
    });

    describe('dialog submits', () => {
        it('submits editRule to the rule self link and shows the default toast', async () => {
            const user = userEvent.setup();
            renderTable(buildRulesCollection([
                {...sprintRule, _templates: {editRule: template('Upravit pravidlo', 'PATCH')}},
            ]));

            await user.click(screen.getByRole('button', {name: /upravit pravidlo/i}));
            await user.click(await screen.findByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe(`${collectionHref}/sprint/A`);
            expect((writeCalls()[0][1] as RequestInit).method).toBe('PATCH');
            await waitFor(() => expect(screen.getByTestId('toast')).toHaveTextContent('Upravit pravidlo — úspěšně uloženo'));
            expect(screen.getByTestId('location')).toHaveTextContent('/administration/membership-fee-types/type-1');
        });

        it('submits removeRule to the rule self link', async () => {
            const user = userEvent.setup();
            renderTable(buildRulesCollection([
                {...sprintRule, _templates: {removeRule: template('Smazat pravidlo', 'DELETE')}},
            ]));

            await user.click(screen.getByRole('button', {name: /smazat pravidlo/i}));
            await user.click(await within(await screen.findByRole('dialog')).findByRole('button', {name: 'Smazat pravidlo'}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe(`${collectionHref}/sprint/A`);
            expect((writeCalls()[0][1] as RequestInit).method).toBe('DELETE');
        });

        it('opens addRule with the template title and submits to the collection', async () => {
            const user = userEvent.setup();
            renderTable(buildRulesCollection([], {addRule: template('Přidat pravidlo', 'POST')}));

            await user.click(screen.getByRole('button', {name: /přidat pravidlo/i}));
            expect(await screen.findByTestId('modal-title')).toHaveTextContent('Přidat pravidlo');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(writeCalls()[0][0]).toBe(collectionHref);
        });
    });

    describe('fixed amount in the rule dialogs', () => {
        const ruleTemplate = (title: string, method: 'POST' | 'PATCH') => mockHalFormsTemplate({
            title,
            method,
            target: undefined,
            properties: [
                {
                    name: 'ruleType',
                    prompt: 'Typ pravidla',
                    type: 'CoParticipationRuleType',
                    options: {inline: ['PERCENTAGE', 'FIXED_AMOUNT']},
                },
                {name: 'fixedAmount', prompt: 'Fixní částka', type: 'Money'},
            ],
        });
        const amountInput = () => screen.getByRole<HTMLInputElement>('textbox', {name: /Fixní částka/});
        const submittedBody = () => JSON.parse((writeCalls()[0][1] as RequestInit).body as string);

        const openEditRule = async (rule: PaymentRuleItem) => {
            const user = userEvent.setup();
            renderTable(buildRulesCollection([{...rule, _templates: {editRule: ruleTemplate('Upravit pravidlo', 'PATCH')}}]));
            await user.click(screen.getByRole('button', {name: /upravit pravidlo/i}));
            await screen.findByRole('button', {name: /odeslat/i});
            return user;
        };

        it('prefills the amount and sends it with its currency', async () => {
            const user = await openEditRule(relayRule);
            expect(amountInput()).toHaveValue('1 200 Kč');

            await user.clear(amountInput());
            await user.type(amountInput(), '300{Enter}');

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(submittedBody().fixedAmount).toBe('300 CZK');
        });

        it.each([
            ['another currency', '2 EUR', 'Příspěvky jsou v Kč.'],
            ['zero', '0', 'Částka musí být větší než 0.'],
        ])('refuses %s', async (_title, typed, message) => {
            const user = await openEditRule(relayRule);

            await user.clear(amountInput());
            await user.type(amountInput(), `${typed}{Enter}`);

            expect(await screen.findByText(message)).toBeInTheDocument();
            expect(writeCalls()).toHaveLength(0);
        });

        it('has no amount for a percentage rule', async () => {
            const user = await openEditRule(sprintRule);
            expect(screen.queryByRole('textbox', {name: /Fixní částka/})).not.toBeInTheDocument();

            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(submittedBody().fixedAmount).toBeNull();
        });

        it('drops a refused amount when the rule is switched to percentage', async () => {
            const user = await openEditRule(relayRule);
            await user.clear(amountInput());
            await user.type(amountInput(), '2 EUR');

            await user.selectOptions(screen.getByRole('combobox', {name: /Typ pravidla/}), 'PERCENTAGE');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));

            await waitFor(() => expect(writeCalls()).toHaveLength(1));
            expect(submittedBody()).toEqual({ruleType: 'PERCENTAGE', fixedAmount: null});
        });
    });

    describe('fixed amounts of the rules in a fee type form', () => {
        const template: HalFormsTemplate = mockHalFormsTemplate({
            method: 'PATCH',
            properties: [{name: 'rules', prompt: 'Pravidla', type: 'PaymentRuleRequest', multiple: true}],
        });
        const data = {
            rules: [
                {eventTypeId: 'relay', rankingShortName: 'A', ruleType: 'FIXED_AMOUNT', fixedAmount: '100 CZK'},
                {eventTypeId: 'relay', rankingShortName: 'B', ruleType: 'FIXED_AMOUNT', fixedAmount: '200 CZK'},
            ],
        };

        const renderForm = (serverError?: ApiError) => {
            const onSubmit = vi.fn().mockResolvedValue(undefined);
            const form = (error?: ApiError) => (
                <QueryClientProvider client={createTestQueryClient()}>
                    <HalFormsForm
                        data={data}
                        template={template}
                        fieldsFactory={klabisFieldsFactory}
                        onSubmit={onSubmit}
                        serverError={error}
                    />
                </QueryClientProvider>
            );
            const {rerender} = render(form(serverError));
            return {onSubmit, user: userEvent.setup(), rerender};
        };
        const amountInputs = () => screen.getAllByRole<HTMLInputElement>('textbox', {name: /Fixní částka/});
        const rows = () => screen.getAllByTestId('collection-item');

        it('blocks the submit while a row has a refused amount', async () => {
            const {onSubmit, user} = renderForm();

            await user.clear(amountInputs()[1]);
            await user.type(amountInputs()[1], '2 EUR{Enter}');

            expect(await within(rows()[1]).findByText('Příspěvky jsou v Kč.')).toBeInTheDocument();
            expect(onSubmit).not.toHaveBeenCalled();
        });

        it('shows a server error at its row', async () => {
            renderForm(new ApiError(400, {fieldErrors: {'rules[1].fixedAmount': 'Chyba serveru.'}}));

            expect(await within(rows()[1]).findByText('Chyba serveru.')).toBeInTheDocument();
            expect(screen.getAllByText('Chyba serveru.')).toHaveLength(1);
        });

        it('keeps the text of the remaining row when an earlier one is removed', async () => {
            const {onSubmit, user} = renderForm();
            await user.clear(amountInputs()[1]);
            await user.type(amountInputs()[1], '2 EUR');

            await user.click(within(rows()[0]).getByRole('button', {name: /odebrat/i}));

            expect(amountInputs()).toHaveLength(1);
            expect(amountInputs()[0]).toHaveValue('2 EUR');
            await user.click(screen.getByRole('button', {name: /odeslat/i}));
            expect(await screen.findByText('Příspěvky jsou v Kč.')).toBeInTheDocument();
            expect(onSubmit).not.toHaveBeenCalled();
        });
    });
});
