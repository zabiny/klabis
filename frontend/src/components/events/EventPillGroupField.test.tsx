import '@testing-library/jest-dom';
import {screen, within} from '@testing-library/react';
import {vi} from 'vitest';
import * as Yup from 'yup';
import {getIn, useFormikContext} from 'formik';
import {eventFieldConf, eventFieldProp, inline, renderEventField, renderInForm} from '../../__mocks__/eventForm';
import {eventFormFieldsFactory} from './eventFormFieldsFactory';

const transport = eventFieldProp('transportMode', {type: 'TransportMode', options: inline(['NONE', 'COMBINED'])});
const siUsage = eventFieldProp('siUsage', {type: 'SiUsage', required: true, options: inline(['NOT_USED', 'OPTIONAL'])});

const matchMedia = (narrow: boolean) => vi.spyOn(window, 'matchMedia').mockImplementation((query) => ({
    matches: narrow,
    media: query,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
}) as unknown as MediaQueryList);

describe('EventPillGroupField', () => {
    beforeEach(() => {
        matchMedia(false);
    });
    afterEach(() => vi.restoreAllMocks());

    it.each([
        {prop: transport, group: 'Doprava', before: 'Bez dopravy', after: 'Kombinovaná', initial: 'NONE', value: 'COMBINED'},
        {prop: siUsage, group: 'Použití SI čipu', before: 'Nepoužívá se', after: 'Volitelný', initial: 'NOT_USED', value: 'OPTIONAL'},
    ])('moves the highlight to the clicked button of "$group"', async ({prop, group, before, after, initial, value}) => {
        const {user, values} = renderEventField(prop, {initialValues: {[prop.name]: initial}});
        const buttons = within(screen.getByRole('group', {name: group}));
        expect(buttons.getByRole('button', {name: before})).toHaveAttribute('aria-pressed', 'true');

        await user.click(buttons.getByRole('button', {name: after}));

        expect(buttons.getByRole('button', {name: after})).toHaveAttribute('aria-pressed', 'true');
        expect(buttons.getByRole('button', {name: before})).toHaveAttribute('aria-pressed', 'false');
        expect(values()[prop.name]).toBe(value);
    });

    it('drops the required error once a button is picked', async () => {
        const Field = () => {
            const form = useFormikContext();
            return <>{eventFormFieldsFactory(siUsage.type, eventFieldConf(siUsage, getIn(form.errors, 'siUsage')))}</>;
        };
        const {user} = renderInForm(<Field/>, {
            initialValues: {siUsage: ''},
            initialErrors: {siUsage: 'Povinné pole'},
            validationSchema: Yup.object({siUsage: Yup.string().required('Povinné pole')}),
        });
        expect(screen.getByText('Povinné pole')).toBeInTheDocument();

        await user.click(screen.getByRole('button', {name: 'Volitelný'}));

        await vi.waitFor(() => expect(screen.queryByText('Povinné pole')).not.toBeInTheDocument());
    });

    it.each([
        {narrow: true, label: 'Kombin.'},
        {narrow: false, label: 'Kombinovaná'},
    ])('labels the combined transport "$label" when the screen is narrow: $narrow', ({narrow, label}) => {
        matchMedia(narrow);
        renderEventField(transport, {initialValues: {transportMode: 'NONE'}});

        expect(screen.getByRole('button', {name: label})).toBeInTheDocument();
    });
});
