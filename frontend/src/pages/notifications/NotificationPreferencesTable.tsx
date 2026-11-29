import {type ReactElement, useState} from 'react';
import type {components} from '../../api/klabisApi';
import {Alert, Button, Card} from '../../components/UI';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';

type Preference = components['schemas']['NotificationPreference'];
type Channel = 'push' | 'email';

interface Props {
    preferences: Preference[];
    updateTarget: string | undefined;
}

const CHANNELS: {channel: Channel; label: string}[] = [
    {channel: 'push', label: labels.notifications.channelPush},
    {channel: 'email', label: labels.notifications.channelEmail},
];

export const NotificationPreferencesTable = ({preferences, updateTarget}: Props): ReactElement => {
    const [draft, setDraft] = useState<Preference[]>(preferences);
    const [feedback, setFeedback] = useState<{severity: 'success' | 'error'; text: string} | null>(null);
    const {mutate, isPending} = useAuthorizedMutation({method: 'PUT'});

    const editable = !!updateTarget;
    const dirty = draft.some((row, index) =>
        row.push !== preferences[index]?.push || row.email !== preferences[index]?.email);

    const toggle = (type: string, channel: Channel, value: boolean) =>
        setDraft(rows => rows.map(row => row.type === type ? {...row, [channel]: value} : row));

    const save = () => {
        if (!updateTarget) {
            return;
        }
        setFeedback(null);
        mutate({
            url: updateTarget,
            data: {preferences: draft.map(({type, push, email}) => ({type, push, email}))},
        }, {
            onSuccess: () => setFeedback({severity: 'success', text: labels.notifications.preferencesSaved}),
            onError: () => setFeedback({severity: 'error', text: labels.notifications.preferencesSaveFailed}),
        });
    };

    return (
        <div className="flex flex-col gap-3">
            <h2 className="text-xl font-bold text-text-primary">{labels.notifications.preferencesHeading}</h2>
            {feedback && <Alert severity={feedback.severity}>{feedback.text}</Alert>}
            <Card className="overflow-x-auto">
                <table className="w-full text-sm">
                    <thead>
                    <tr className="border-b border-border text-left text-text-secondary">
                        <th className="p-4 font-medium">{labels.notifications.typeColumn}</th>
                        {CHANNELS.map(({channel, label}) => (
                            <th key={channel} className="p-4 font-medium text-center">{label}</th>
                        ))}
                    </tr>
                    </thead>
                    <tbody className="divide-y divide-border">
                    {draft.map(row => (
                        <tr key={row.type}>
                            <td className="p-4 text-text-primary">{row.label}</td>
                            {CHANNELS.map(({channel, label}) => (
                                <td key={channel} className="p-4 text-center">
                                    <input
                                        type="checkbox"
                                        role="switch"
                                        className="h-4 w-4 accent-primary"
                                        aria-label={`${row.label}: ${label}`}
                                        checked={row[channel]}
                                        disabled={!editable || isPending}
                                        onChange={event => toggle(row.type, channel, event.target.checked)}
                                    />
                                </td>
                            ))}
                        </tr>
                    ))}
                    </tbody>
                </table>
            </Card>
            {editable && (
                <div>
                    <Button onClick={save} disabled={!dirty || isPending}>{labels.buttons.save}</Button>
                </div>
            )}
        </div>
    );
};
