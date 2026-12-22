import '@testing-library/jest-dom';
import {screen, within} from '@testing-library/react';
import {renderInForm, section, sectionTitles} from '../../__mocks__/eventForm';
import {TextField} from '../UI/forms';
import {EventFormLayout, type EventFormLayoutProps} from './EventFormLayout';

const ALL_FIELDS = [
    'name', 'eventDate', 'organizer', 'location', 'websiteUrl', 'eventTypeId', 'baseEntryFee', 'ranking', 'coordinators',
    'deadlines', 'categories', 'transportMode', 'busCapacity', 'sharedAccommodationEnabled', 'siUsage', 'memberInfo',
];

const render = (props: Partial<EventFormLayoutProps> = {}, fields: string[] = ALL_FIELDS) => renderInForm(
    <EventFormLayout
        renderField={(name) => name === 'submit' || name === 'cancel'
            ? <button type="button">{name}</button>
            : <TextField label={name} name={name}/>}
        renderInput={(name) => <span>input of {name}</span>}
        hasField={(name) => fields.includes(name)}
        {...props}
    />,
    {initialValues: {transportMode: 'NONE'}},
);

const fieldBox = (name: string) => screen.getByTestId(`event-field-${name}`);

describe('EventFormLayout', () => {
    it('shows the six sections in order', () => {
        render();

        expect(sectionTitles()).toEqual([
            'Základní údaje', 'Uzávěrky přihlášek', 'Kategorie', 'Doprava a ubytování', 'Čipy SI', 'Informace pro členy',
        ]);
    });

    it('shows only the sections and fields the template has', () => {
        render({}, ['name']);

        expect(sectionTitles()).toEqual(['Základní údaje']);
        expect(screen.queryByTestId('event-field-baseEntryFee')).not.toBeInTheDocument();
    });

    it('shows only the capacity fields the template has', () => {
        renderInForm(
            <EventFormLayout
                renderField={(name) => <span>field {name}</span>}
                renderInput={(name) => <span>{name}</span>}
                hasField={(name) => ['transportMode', 'busCapacity', 'siUsage'].includes(name)}
            />,
            {initialValues: {transportMode: 'CLUB_BUS', siUsage: 'REQUIRED'}},
        );

        expect(screen.getByTestId('event-field-busCapacity')).toBeInTheDocument();
        expect(screen.queryByTestId('event-field-busSubstitutes')).not.toBeInTheDocument();
        expect(screen.queryByTestId('event-field-siRentalAllowed')).not.toBeInTheDocument();
    });

    it('ends with the cancel and submit buttons', () => {
        render();

        expect(screen.getAllByRole('button').slice(-3, -1).map(b => b.textContent)).toEqual(['cancel', 'submit']);
    });

    it('keeps the cancel and submit buttons together, apart from the notes', () => {
        render({orisImported: true});

        const buttons = screen.getByRole('button', {name: 'submit'}).parentElement as HTMLElement;
        expect(within(buttons).getAllByRole('button').map(b => b.textContent)).toEqual(['cancel', 'submit']);
        expect(buttons).not.toHaveTextContent('povinné pole');
    });

    it('marks what ORIS owns, keeping the marker out of the accessible name', () => {
        render({orisImported: true});

        for (const name of ['name', 'eventDate', 'organizer', 'location', 'websiteUrl', 'ranking', 'baseEntryFee']) {
            expect(within(fieldBox(name)).getByText('ORIS')).toBeInTheDocument();
            expect(within(fieldBox(name)).getByRole('textbox', {name})).toBeInTheDocument();
        }
        for (const name of ['eventTypeId', 'coordinators']) {
            expect(within(fieldBox(name)).queryByText('ORIS')).not.toBeInTheDocument();
        }
        expect(within(section('Uzávěrky přihlášek')).getByText('ORIS')).toBeInTheDocument();
        expect(within(section('Informace pro členy')).queryByText('ORIS')).not.toBeInTheDocument();
        expect(within(section('Kategorie')).getByText('Seznam a názvy kategorií pochází z ORIS; vlastní startovné a ručně přidané kategorie se nesynchronizují.')).toBeInTheDocument();
    });

    it('leads the note about paused synchronisation with the ORIS marker', () => {
        render({orisImported: true});

        const note = screen.getByText('Změna pole označeného „ORIS“ pozastaví synchronizaci, dokud správce nerozhodne.');
        expect(within(note).getByText('ORIS')).toBeInTheDocument();
    });

    it('marks nothing on an event that is not imported', () => {
        render();

        expect(screen.queryByText('ORIS')).not.toBeInTheDocument();
        expect(screen.queryByText(/pochází z ORIS/)).not.toBeInTheDocument();
        expect(screen.queryByText(/pozastaví synchronizaci/)).not.toBeInTheDocument();
    });
});
