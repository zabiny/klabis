import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {beforeEach, describe, expect, it, vi} from 'vitest';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';
import {NotificationPreferencesTable} from './NotificationPreferencesTable';

vi.mock('../../hooks/useAuthorizedFetch', () => ({useAuthorizedMutation: vi.fn()}));

const mutate = vi.fn();
const TARGET = '/api/notifications/preferences/m1';

const preferences = [
    {category: 'FINANCE', label: 'Finance', push: true, email: false},
    {category: 'TRAINING_GROUPS', label: 'Tréninkové skupiny', push: true, email: false},
    {category: 'GROUPS', label: 'Skupiny', push: false, email: true},
    {category: 'REGISTRATIONS', label: 'Přihlášky', push: true, email: true},
    {category: 'EVENT_COORDINATION', label: 'Vedoucí akce', push: true, email: true},
];

const renderTable = (editable = true) =>
    render(<NotificationPreferencesTable heading={labels.notifications.preferencesHeading} preferences={preferences} updateTarget={editable ? TARGET : undefined}/>);

describe('NotificationPreferencesTable', () => {
    beforeEach(() => {
        vi.clearAllMocks();
        vi.mocked(useAuthorizedMutation).mockReturnValue({mutate, isPending: false} as never);
    });

    it('shows a row per category with push and e-mail switches reflecting the preferences', () => {
        renderTable();

        expect(screen.getByRole('columnheader', {name: 'Kategorie'})).toBeInTheDocument();
        preferences.forEach(({label}) => expect(screen.getByRole('cell', {name: label})).toBeInTheDocument());
        expect(screen.getAllByRole('switch')).toHaveLength(10);
        expect(screen.getByRole('switch', {name: 'Finance: Push'})).toBeChecked();
        expect(screen.getByRole('switch', {name: 'Finance: E-mail'})).not.toBeChecked();
        expect(screen.getByRole('switch', {name: 'Skupiny: E-mail'})).toBeChecked();
        expect(screen.getByRole('switch', {name: 'Skupiny: Push'})).not.toBeChecked();
    });

    it('sends all rows with the toggled values to the template target', async () => {
        renderTable();

        await userEvent.click(screen.getByRole('switch', {name: 'Finance: E-mail'}));
        await userEvent.click(screen.getByRole('button', {name: labels.buttons.save}));

        expect(mutate).toHaveBeenCalledTimes(1);
        expect(mutate.mock.calls[0][0]).toEqual({
            url: TARGET,
            data: {
                preferences: [
                    {category: 'FINANCE', push: true, email: true},
                    {category: 'TRAINING_GROUPS', push: true, email: false},
                    {category: 'GROUPS', push: false, email: true},
                    {category: 'REGISTRATIONS', push: true, email: true},
                    {category: 'EVENT_COORDINATION', push: true, email: true},
                ],
            },
        });
    });

    it('keeps save disabled until something changes', async () => {
        renderTable();

        expect(screen.getByRole('button', {name: labels.buttons.save})).toBeDisabled();
        await userEvent.click(screen.getByRole('switch', {name: 'Skupiny: Push'}));
        expect(screen.getByRole('button', {name: labels.buttons.save})).toBeEnabled();
    });

    it('keeps unsaved edits when the preferences are refetched unchanged', async () => {
        const {rerender} = renderTable();
        await userEvent.click(screen.getByRole('switch', {name: 'Skupiny: Push'}));

        rerender(<NotificationPreferencesTable heading={labels.notifications.preferencesHeading} preferences={preferences.map(row => ({...row}))} updateTarget={TARGET}/>);

        expect(screen.getByRole('switch', {name: 'Skupiny: Push'})).toBeChecked();
        expect(screen.getByRole('button', {name: labels.buttons.save})).toBeEnabled();
    });

    it('disables save again when a switch is toggled back', async () => {
        renderTable();

        await userEvent.click(screen.getByRole('switch', {name: 'Skupiny: Push'}));
        await userEvent.click(screen.getByRole('switch', {name: 'Skupiny: Push'}));

        expect(screen.getByRole('switch', {name: 'Skupiny: Push'})).not.toBeChecked();
        expect(screen.getByRole('button', {name: labels.buttons.save})).toBeDisabled();
    });

    it('shows the saved message and disables save again once saved', async () => {
        mutate.mockImplementation((_vars, options) => options?.onSuccess?.());
        const {rerender} = renderTable();
        await userEvent.click(screen.getByRole('switch', {name: 'Skupiny: Push'}));
        await userEvent.click(screen.getByRole('button', {name: labels.buttons.save}));

        expect(screen.getByRole('switch', {name: 'Skupiny: Push'})).toBeChecked();

        const saved = preferences.map(row => row.category === 'GROUPS' ? {...row, push: true} : row);
        rerender(<NotificationPreferencesTable heading={labels.notifications.preferencesHeading} preferences={saved} updateTarget={TARGET}/>);

        expect(screen.getByText(labels.notifications.preferencesSaved)).toBeInTheDocument();
        expect(screen.getByRole('switch', {name: 'Skupiny: Push'})).toBeChecked();
        expect(screen.getByRole('button', {name: labels.buttons.save})).toBeDisabled();
    });

    it('is read-only without the update template', () => {
        renderTable(false);

        screen.getAllByRole('switch').forEach(toggle => expect(toggle).toBeDisabled());
        expect(screen.queryByRole('button', {name: labels.buttons.save})).not.toBeInTheDocument();
    });
});
