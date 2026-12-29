import {type ReactElement, useEffect, useId, useState} from 'react';
import type {components} from '../../api/klabisApi';
import {Alert, Button, Card, Toggle} from '../../components/UI';
import {useAuthorizedMutation} from '../../hooks/useAuthorizedFetch';
import {labels} from '../../localization';

type Preference = components['schemas']['NotificationPreference'];
type Channel = 'push' | 'email';

interface Props {
    preferences: Preference[];
    updateTarget: string | undefined;
    heading: string;
    note?: string;
}

const CHANNELS: {channel: Channel; label: string}[] = [
    {channel: 'push', label: labels.notifications.channelPush},
    {channel: 'email', label: labels.notifications.channelEmail},
];

type Edits = Record<string, Partial<Preference>>;

const pruneEdits = (edits: Edits, preferences: Preference[]): Edits => {
    let changed = false;
    const pruned: Edits = {};
    for (const [category, edit] of Object.entries(edits)) {
        const server = preferences.find(row => row.category === category);
        const remaining = Object.fromEntries(
            Object.entries(edit).filter(([channel, value]) => server?.[channel as Channel] !== value));
        if (Object.keys(remaining).length !== Object.keys(edit).length) {
            changed = true;
        }
        if (Object.keys(remaining).length > 0) {
            pruned[category] = remaining;
        }
    }
    return changed ? pruned : edits;
};

export const NotificationPreferencesTable = ({preferences, updateTarget, heading, note}: Props): ReactElement => {
    const headingId = useId();
    const [edits, setEdits] = useState<Edits>({});
    const [feedback, setFeedback] = useState<{severity: 'success' | 'error'; text: string} | null>(null);
    const {mutate, isPending} = useAuthorizedMutation({method: 'PUT'});

    useEffect(() => {
        setEdits(current => pruneEdits(current, preferences));
    }, [preferences]);

    const rows = preferences.map(row => ({...row, ...edits[row.category]}));
    const editable = !!updateTarget;
    const dirty = Object.keys(edits).length > 0;

    const toggle = (category: string, channel: Channel, value: boolean) =>
        setEdits(current => pruneEdits({...current, [category]: {...current[category], [channel]: value}}, preferences));

    const save = () => {
        if (!updateTarget) {
            return;
        }
        setFeedback(null);
        mutate({
            url: updateTarget,
            data: {preferences: rows.map(({category, push, email}) => ({category, push, email}))},
        }, {
            onSuccess: () => {
                setFeedback({severity: 'success', text: labels.notifications.preferencesSaved});
            },
            onError: () => setFeedback({severity: 'error', text: labels.notifications.preferencesSaveFailed}),
        });
    };

    return (
        <section aria-labelledby={headingId} className="flex flex-col gap-3">
            <h2 id={headingId} className="text-lg font-semibold text-text lg:text-lg">{heading}</h2>
            {note && <Alert severity="info">{note}</Alert>}
            {feedback && <Alert severity={feedback.severity}>{feedback.text}</Alert>}
            <Card className="overflow-x-auto">
                <table className="w-full text-sm">
                    <thead>
                    <tr className="border-b border-border bg-surface-sunken text-left text-[13px] text-text-muted">
                        <th className="px-4 py-2 font-semibold">{labels.notifications.categoryColumn}</th>
                        {CHANNELS.map(({channel, label}) => (
                            <th key={channel} className="w-24 px-4 py-2 text-center font-semibold">{label}</th>
                        ))}
                    </tr>
                    </thead>
                    <tbody className="divide-y divide-border">
                    {rows.map(row => (
                        <tr key={row.category}>
                            <td className="px-4 py-3 text-text">{row.label}</td>
                            {CHANNELS.map(({channel, label}) => (
                                <td key={channel} className="px-4 py-3 text-center">
                                    <Toggle
                                        label={`${row.label}: ${label}`}
                                        checked={!!row[channel]}
                                        disabled={!editable || isPending}
                                        onChange={() => toggle(row.category, channel, !row[channel])}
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
        </section>
    );
};
