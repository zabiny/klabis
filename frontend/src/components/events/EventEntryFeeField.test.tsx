import '@testing-library/jest-dom';
import {screen} from '@testing-library/react';
import {eventFieldProp, input, renderEventField} from '../../__mocks__/eventForm';

const prop = eventFieldProp('baseEntryFee', {type: 'EntryFeeRequest'});

const render = (baseEntryFee: unknown) => renderEventField(prop, {initialValues: {baseEntryFee}});

describe('EventEntryFeeField', () => {
    it('enters a new fee in CZK', async () => {
        const {user, values} = render('');

        await user.type(input('Základní startovné'), '250');

        expect(values().baseEntryFee).toEqual({amount: '250', currency: 'CZK'});
        expect(screen.getByText('Kč')).toBeInTheDocument();
    });

    it('sends null for an emptied fee', async () => {
        const {user, values} = render({amount: 100, currency: 'CZK'});

        await user.clear(input('Základní startovné'));

        expect(values().baseEntryFee).toBeNull();
    });

    it('keeps the currency of an existing fee that was cleared and retyped', async () => {
        const {user, values} = render({amount: 20, currency: 'EUR'});

        await user.clear(input('Základní startovné'));
        await user.type(input('Základní startovné'), '30');

        expect(values().baseEntryFee).toEqual({amount: '30', currency: 'EUR'});
        expect(screen.getByText('EUR')).toBeInTheDocument();
    });

    it('shows its error', () => {
        renderEventField(prop, {initialValues: {baseEntryFee: null}}, 'Musí být kladné');

        expect(screen.getByText('Musí být kladné')).toBeInTheDocument();
    });
});
