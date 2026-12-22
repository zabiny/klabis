import {screen, render} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {Form, Formik, type FormikErrors, type FormikTouched} from 'formik';
import type {ReactElement, ReactNode} from 'react';
import {vi} from 'vitest';
import * as Yup from 'yup';
import type {HalFormsProperty} from '../api';
import type {HalFormsInputProps} from '../components/HalNavigator2/halforms';
import {eventFormFieldsFactory} from '../components/events/eventFormFieldsFactory.tsx';

export const inline = (values: string[]) => ({inline: values});

export const eventFieldProp = (name: string, overrides: Partial<HalFormsProperty> = {}): HalFormsProperty => ({
    name,
    type: 'text',
    ...overrides,
});

export const eventFieldConf = (prop: HalFormsProperty, errorText?: string): HalFormsInputProps => ({
    prop,
    errorText,
    renderMode: 'field',
    subElementProps: () => {
        throw new Error('event fields have no sub elements');
    },
});

export interface RenderFormOptions<V> {
    initialValues: V;
    initialErrors?: FormikErrors<V>;
    initialTouched?: FormikTouched<V>;
    validationSchema?: Yup.AnySchema;
}

/** Renders children inside a real Formik form; `values()` reads the current form values. */
export const renderInForm = <V extends Record<string, unknown>>(
    children: ReactNode,
    {initialValues, initialErrors, initialTouched, validationSchema}: RenderFormOptions<V>,
) => {
    let current: V = initialValues;
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    const tree = (content: ReactNode): ReactElement => (
        <QueryClientProvider client={new QueryClient()}>
            <Formik<V>
                initialValues={initialValues}
                initialErrors={initialErrors}
                initialTouched={initialTouched}
                validationSchema={validationSchema}
                validateOnChange={false}
                onSubmit={onSubmit}
            >
                {({values}) => {
                    current = values;
                    return <Form noValidate>{content}<button type="submit">Odeslat</button></Form>;
                }}
            </Formik>
        </QueryClientProvider>
    );
    const result = render(tree(children));
    return {...result, user, onSubmit, values: () => current};
};

export const renderEventField = <V extends Record<string, unknown>>(
    prop: HalFormsProperty,
    options: RenderFormOptions<V>,
    errorText?: string,
) => renderInForm(eventFormFieldsFactory(prop.type, eventFieldConf(prop, errorText)), options);

/** The input of a labelled field, matched by its exact label with or without the required asterisk. */
export const input = (label: string) =>
    screen.getByLabelText(new RegExp(`^${label.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')} ?\\*?$`));

export const section = (title: string) =>
    screen.getByRole('heading', {level: 2, name: title}).closest('section') as HTMLElement;

export const sectionTitles = () => screen.getAllByRole('heading', {level: 2}).map(h => h.textContent);

/** `useAuthorizedQuery` answering by URL, applying `select` the way TanStack Query does. */
export const eventFormQueries = (responses: () => Record<string, unknown>) =>
    (url: string | undefined, opts?: {select?: (d: unknown) => unknown}) => {
        const raw = url ? {
            '/api/category-presets': {_embedded: {categoryPresetDtoList: [{name: 'Sprint', categories: ['D21']}]}},
            '/api/event-types': {_embedded: {eventTypeDtoList: []}},
            ...responses(),
        }[url] : undefined;
        return {data: raw && opts?.select ? opts.select(raw) : raw, isLoading: false, error: null};
    };

export const submittedData = async (
    user: ReturnType<typeof userEvent.setup>,
    buttonName: string,
    submit: ReturnType<typeof vi.fn>,
) => {
    await user.click(screen.getByRole('button', {name: buttonName}));
    await vi.waitFor(() => expect(submit).toHaveBeenCalled());
    return submit.mock.calls[0][0].data as Record<string, unknown>;
};
