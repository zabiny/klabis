import '@testing-library/jest-dom';
import {screen, waitFor} from '@testing-library/react';
import {vi} from 'vitest';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch';
import {eventFieldProp, eventFormQueries, renderEventField, type RenderFormOptions} from '../../__mocks__/eventForm';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedQuery: vi.fn(), useAuthorizedMutation: vi.fn()}));
vi.mock('../../contexts/halRouteContext', async (importOriginal) => ({
    ...(await importOriginal<typeof import('../../contexts/halRouteContext')>()),
    useHalRoute: () => ({resourceData: {_links: {categoryPresets: {href: '/api/category-presets'}}}}),
}));

const render = (categories: unknown[] = [], options: Partial<RenderFormOptions<Record<string, unknown>>> = {}) =>
    renderEventField(eventFieldProp('categories', {type: 'CategoryRequest', multi: true}), {initialValues: {categories}, ...options});

const names = () => screen.getAllByRole('textbox', {name: /^Kategorie/});
const fees = () => screen.getAllByRole('textbox', {name: 'Startovné kategorie (volitelné)'});
const removeRow = () => screen.getAllByRole('button', {name: 'Odebrat kategorii'});
const submit = () => screen.getByRole('button', {name: 'Odeslat'});

describe('EventCategoriesField', () => {
    beforeEach(() => {
        vi.mocked(useAuthorizedQuery).mockImplementation(eventFormQueries(() => ({})) as unknown as typeof useAuthorizedQuery);
    });

    it('edits categories in a table: adds and removes rows', async () => {
        const {user, values} = render();

        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));
        expect(screen.getByRole('columnheader', {name: 'Kategorie'})).toBeInTheDocument();
        expect(screen.getByRole('columnheader', {name: 'Vlastní startovné'})).toBeInTheDocument();
        await user.type(names()[0], 'H21');
        expect(values().categories).toEqual([{name: 'H21'}]);

        await user.click(screen.getByRole('button', {name: 'Odebrat kategorii'}));
        expect(values().categories).toEqual([]);
    });

    it('starts a new row with an empty name, the same as a name typed and deleted', async () => {
        const {user, values} = render();

        await user.click(screen.getByRole('button', {name: 'Přidat kategorii'}));
        expect(values().categories).toEqual([{name: ''}]);

        await user.type(names()[0], 'H21');
        await user.clear(names()[0]);
        expect(values().categories).toEqual([{name: ''}]);
    });

    it('removes only the chosen row, keeping the ids of the others', async () => {
        const {user, values} = render([{id: 'c1', name: 'D21'}, {id: 'c2', name: 'H21'}]);

        await user.click(screen.getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

        expect(values().categories).toEqual([{id: 'c2', name: 'H21'}]);
    });

    it('sends an own fee as text and null for an emptied one', async () => {
        const {user, values} = render([{id: 'c1', name: 'D21'}]);

        await user.type(fees()[0], '150');
        expect(values().categories).toEqual([{id: 'c1', name: 'D21', fee: '150 CZK'}]);

        await user.clear(fees()[0]);
        expect(values().categories).toEqual([{id: 'c1', name: 'D21', fee: null}]);
    });

    it('shows locked fields without row actions when read-only', () => {
        renderEventField(eventFieldProp('categories', {type: 'CategoryRequest', multi: true, readOnly: true}),
            {initialValues: {categories: [{id: 'c1', name: 'D21', fee: '150 CZK'}]}});

        expect(fees()[0]).toHaveAttribute('readonly');
        expect(fees()[0]).toBeEnabled();
        expect(screen.getByTestId('money-input-lock')).toBeInTheDocument();
        expect(names()[0]).toHaveAttribute('readonly');
        expect(screen.queryByRole('button', {name: 'Odebrat kategorii'})).not.toBeInTheDocument();
    });

    it('tells that an empty own fee means the base fee', () => {
        render([{id: 'c1', name: 'D21'}]);

        expect(fees()[0]).toHaveAttribute('placeholder', 'základní');
    });

    it('shows an existing own fee with its currency', () => {
        render([{id: 'c1', name: 'D21', fee: '150 CZK'}, {id: 'c2', name: 'H21', fee: '20 EUR'}]);

        expect(fees()[0]).toHaveValue('150 Kč');
        expect(fees()[1]).toHaveValue('20 EUR');
    });

    it.each(['-5', '10 XYZ'])('does not submit the form with the category fee "%s"', async (typed) => {
        const {user, onSubmit} = render([{id: 'c1', name: 'D21'}, {id: 'c2', name: 'H21'}]);

        await user.type(fees()[1], typed);
        await user.click(submit());

        await waitFor(() => expect(fees()[1]).toHaveAttribute('aria-invalid', 'true'));
        expect(fees()[0]).not.toHaveAttribute('aria-invalid', 'true');
        expect(onSubmit).not.toHaveBeenCalled();
    });

    it('submits valid and empty category fees', async () => {
        const {user, onSubmit} = render([{id: 'c1', name: 'D21', fee: '20 EUR'}, {id: 'c2', name: 'H21'}]);

        await user.click(submit());

        await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    });

    it('keeps the text, currency and error with their row when an earlier row is removed', async () => {
        const {user, values} = render([
            {id: 'c1', name: 'D21', fee: '10 EUR'},
            {id: 'c2', name: 'H21'},
            {id: 'c3', name: 'H35', fee: '30 USD'},
        ]);
        await user.type(fees()[1], 'abc');
        await user.tab();

        await user.click(removeRow()[0]);

        expect(fees()[0]).toHaveValue('abc');
        expect(fees()[0]).toHaveAttribute('aria-invalid', 'true');
        expect(fees()[1]).toHaveValue('30 USD');
        expect(fees()[1]).not.toHaveAttribute('aria-invalid', 'true');

        await user.clear(fees()[1]);
        await user.type(fees()[1], '40');
        expect(values().categories).toEqual([
            {id: 'c2', name: 'H21', fee: 'abc'},
            {id: 'c3', name: 'H35', fee: '40 CZK'},
        ]);
    });

    it('does not carry the error of a removed row to the next one', async () => {
        const {user} = render([{id: 'c1', name: 'D21'}, {id: 'c2', name: 'H21'}]);
        await user.type(fees()[0], 'abc');
        await user.tab();

        await user.click(removeRow()[0]);

        expect(fees()[0]).toHaveValue('');
        expect(fees()[0]).not.toHaveAttribute('aria-invalid', 'true');
    });

    it('shows the errors of a row at its inputs', () => {
        render([{name: 'D21'}, {name: ''}], {
            initialErrors: {categories: [undefined, {name: 'Vyplňte název', fee: 'Neznámá měna'}] as never},
        });

        expect(names()[1].closest('tr')).toHaveTextContent('Vyplňte název');
        expect(fees()[1].closest('tr')).toHaveTextContent('Neznámá měna');
        expect(names()[0].closest('tr')).not.toHaveTextContent('Vyplňte název');
    });

    it('moves the row errors with their rows when an earlier row is removed', async () => {
        const {user} = render([{name: 'D21'}, {name: 'H21'}, {name: ''}], {
            initialErrors: {categories: [undefined, undefined, {name: 'Vyplňte název'}] as never},
        });

        await user.click(screen.getAllByRole('button', {name: 'Odebrat kategorii'})[0]);

        expect(names()[0].closest('tr')).not.toHaveTextContent('Vyplňte název');
        expect(names()[1].closest('tr')).toHaveTextContent('Vyplňte název');
    });

    it('does not keep the typed fee of a row replaced by a preset', async () => {
        const {user} = render([{id: 'c1', name: 'H21'}]);
        await user.type(fees()[0], 'abc');
        await user.tab();

        await user.click(screen.getByRole('button', {name: 'Vybrat ze šablon'}));
        await user.click(screen.getByRole('button', {name: 'Sprint'}));

        expect(fees()[0]).toHaveValue('');
        expect(fees()[0]).not.toHaveAttribute('aria-invalid', 'true');
    });

    it('replaces the list by a preset and forgets the errors of the old rows', async () => {
        const {user, values} = render([{name: ''}], {
            initialErrors: {categories: [{name: 'Vyplňte název'}] as never},
        });

        await user.click(screen.getByRole('button', {name: 'Vybrat ze šablon'}));
        await user.click(screen.getByRole('button', {name: 'Sprint'}));

        expect(values().categories).toEqual([{name: 'D21'}]);
        expect(screen.queryByText('Vyplňte název')).not.toBeInTheDocument();
    });
});
