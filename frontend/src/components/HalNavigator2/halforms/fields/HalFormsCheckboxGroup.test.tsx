import {fireEvent, render, screen, waitFor} from '@testing-library/react';
import {vi} from 'vitest';
import {createTestQueryClient, stubFetch} from '../../../../__mocks__/halDialogTest.tsx';
import {Form, Formik} from 'formik';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {HalFormsCheckboxGroup} from './HalFormsCheckboxGroup.tsx';
import type {HalFormsInputProps} from '../types.ts';
import {labels} from '../../../../localization';

const TRAINER_OPTIONS = [
    {value: 'uuid-1', prompt: 'Jan Novák (ZBM0001)'},
    {value: 'uuid-2', prompt: 'Eva Svobodová (ZBM0002)'},
];

// Waits for link options, which arrive after the first render
const findOption = (name: string) => screen.findByRole('checkbox', {name});

const renderWithFormik = (initialValues: Record<string, unknown>, prop: HalFormsInputProps['prop']) => {
    const queryClient = createTestQueryClient();
    const onSubmit = vi.fn();

    const {container} = render(
        <QueryClientProvider client={queryClient}>
            <Formik initialValues={initialValues} onSubmit={onSubmit}>
                {() => (
                    <Form>
                        <HalFormsCheckboxGroup
                            prop={prop}
                            errorText={undefined}
                            subElementProps={vi.fn()}
                        />
                        <button type="submit">Submit</button>
                    </Form>
                )}
            </Formik>
        </QueryClientProvider>
    );

    return {container, onSubmit};
};

const trainersProp: HalFormsInputProps['prop'] = {
    name: 'trainers',
    prompt: 'Trenéři',
    type: 'List',
    options: {link: {href: '/members/options'}},
};

describe('HalFormsCheckboxGroup', () => {

    beforeEach(() => {
        stubFetch(() => TRAINER_OPTIONS);
    });

    afterEach(() => {
        vi.unstubAllGlobals();
    });

    describe('basic rendering', () => {

        it('renders all options from useHalFormOptions', async () => {
            renderWithFormik({trainers: []}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            expect(screen.getByLabelText('Jan Novák (ZBM0001)')).toBeInTheDocument();
            expect(screen.getByLabelText('Eva Svobodová (ZBM0002)')).toBeInTheDocument();
        });

        it('shows option as checked when its UUID string is in the form value array', async () => {
            renderWithFormik({trainers: ['uuid-1']}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            expect(screen.getByLabelText('Jan Novák (ZBM0001)')).toBeChecked();
            expect(screen.getByLabelText('Eva Svobodová (ZBM0002)')).not.toBeChecked();
        });

        it('shows no options checked when form value array is empty', async () => {
            renderWithFormik({trainers: []}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            expect(screen.getByLabelText('Jan Novák (ZBM0001)')).not.toBeChecked();
            expect(screen.getByLabelText('Eva Svobodová (ZBM0002)')).not.toBeChecked();
        });
    });

    describe('initial value normalization for HAL objects', () => {

        it('shows option as checked when initial value contains HAL trainer object with matching memberId', async () => {
            const initialTrainers = [
                {memberId: 'uuid-1', _links: {member: {href: '/api/members/uuid-1'}}},
            ];

            renderWithFormik({trainers: initialTrainers}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            expect(screen.getByLabelText('Jan Novák (ZBM0001)')).toBeChecked();
            expect(screen.getByLabelText('Eva Svobodová (ZBM0002)')).not.toBeChecked();
        });

        it('shows both options checked when initial value contains two HAL trainer objects', async () => {
            const initialTrainers = [
                {memberId: 'uuid-1', _links: {member: {href: '/api/members/uuid-1'}}},
                {memberId: 'uuid-2', _links: {member: {href: '/api/members/uuid-2'}}},
            ];

            renderWithFormik({trainers: initialTrainers}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            expect(screen.getByLabelText('Jan Novák (ZBM0001)')).toBeChecked();
            expect(screen.getByLabelText('Eva Svobodová (ZBM0002)')).toBeChecked();
        });

        it('submits UUID strings when initial value was HAL trainer objects (without user interaction)', async () => {
            const initialTrainers = [
                {memberId: 'uuid-1', _links: {member: {href: '/api/members/uuid-1'}}},
            ];
            const {onSubmit} = renderWithFormik({trainers: initialTrainers}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {trainers: ['uuid-1']},
                    expect.anything()
                );
            });
        });

        it('submits empty array when initial value was empty HAL object array', async () => {
            const {onSubmit} = renderWithFormik({trainers: []}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {trainers: []},
                    expect.anything()
                );
            });
        });
    });

    describe('number value normalization for options with string values', () => {
        const disciplineProp: HalFormsInputProps['prop'] = {
            name: 'disciplineIds',
            prompt: 'ORIS disciplíny',
            type: 'number',
            multi: true,
            options: {inline: [{value: '1', prompt: 'Orientační běh'}, {value: '2', prompt: 'Krátká trať'}]},
        };

        it('shows option as checked when initial value contains number matching string option value', () => {
            renderWithFormik({disciplineIds: [1, 3]}, disciplineProp);

            expect(screen.getByLabelText('Orientační běh')).toBeChecked();
            expect(screen.getByLabelText('Krátká trať')).not.toBeChecked();
        });

        it('shows no options checked when initial numeric array has no matching option values', () => {
            renderWithFormik({disciplineIds: [99]}, disciplineProp);

            expect(screen.getByLabelText('Orientační běh')).not.toBeChecked();
            expect(screen.getByLabelText('Krátká trať')).not.toBeChecked();
        });

        it('submits number values when initial value was number array (type:number property)', async () => {
            const {onSubmit} = renderWithFormik({disciplineIds: [1]}, disciplineProp);

            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {disciplineIds: [1]},
                    expect.anything()
                );
            });
        });

        it('submits numbers when user checks an option on a number-typed field', async () => {
            const {onSubmit} = renderWithFormik({disciplineIds: []}, disciplineProp);

            fireEvent.click(screen.getByLabelText('Orientační běh'));
            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {disciplineIds: [1]},
                    expect.anything()
                );
            });
        });
    });

    describe('type-aware submission: number vs string fields', () => {

        it('submits UUID strings for List-typed trainer field (regression guard)', async () => {
            const {onSubmit} = renderWithFormik({trainers: ['uuid-1']}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {trainers: ['uuid-1']},
                    expect.anything()
                );
            });
        });

        it('submits UUID strings when user checks a trainer option (regression guard)', async () => {
            const {onSubmit} = renderWithFormik({trainers: []}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            fireEvent.click(screen.getByLabelText('Jan Novák (ZBM0001)'));
            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {trainers: ['uuid-1']},
                    expect.anything()
                );
            });
        });
    });

    describe('checkbox interaction after HAL object initialization', () => {

        it('unchecks a pre-selected trainer when user clicks it', async () => {
            const initialTrainers = [
                {memberId: 'uuid-1', _links: {member: {href: '/api/members/uuid-1'}}},
            ];

            renderWithFormik({trainers: initialTrainers}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            const checkbox = screen.getByLabelText('Jan Novák (ZBM0001)');
            expect(checkbox).toBeChecked();

            fireEvent.click(checkbox);

            expect(checkbox).not.toBeChecked();
        });

        it('adds a new trainer UUID when user checks an unchecked option alongside pre-selected HAL objects', async () => {
            const initialTrainers = [
                {memberId: 'uuid-1', _links: {member: {href: '/api/members/uuid-1'}}},
            ];
            const {onSubmit} = renderWithFormik({trainers: initialTrainers}, trainersProp);
            await findOption('Jan Novák (ZBM0001)');

            fireEvent.click(screen.getByLabelText('Eva Svobodová (ZBM0002)'));
            fireEvent.click(screen.getByRole('button', {name: 'Submit'}));

            await waitFor(() => {
                expect(onSubmit).toHaveBeenCalledWith(
                    {trainers: expect.arrayContaining(['uuid-1', 'uuid-2'])},
                    expect.anything()
                );
            });
        });
    });

    describe('input render mode', () => {
        const renderInputMode = (prop: HalFormsInputProps['prop']) =>
            render(
                <QueryClientProvider client={new QueryClient()}>
                    <Formik initialValues={{[prop.name]: []}} onSubmit={vi.fn()}>
                        <Form>
                            <HalFormsCheckboxGroup prop={prop} errorText={undefined} subElementProps={vi.fn()}
                                                   renderMode="input"/>
                        </Form>
                    </Formik>
                </QueryClientProvider>
            );

        it('names the group by the localized field label', () => {
            renderInputMode({name: 'ruleType', type: 'List', options: {link: {href: '/members/options'}}});
            expect(screen.getByRole('group', {name: labels.fields.ruleType})).toBeInTheDocument();
        });

        it('names the group by prompt when provided', () => {
            renderInputMode(trainersProp);
            expect(screen.getByRole('group', {name: 'Trenéři'})).toBeInTheDocument();
        });
    });
});
