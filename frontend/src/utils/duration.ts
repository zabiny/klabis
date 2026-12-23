import {labels} from '../localization';

const ISO_DURATION = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+(?:\.\d+)?)S)?$/;

const secondsOf = (value: string): number | undefined => {
    const match = ISO_DURATION.exec(value);
    if (!match) return undefined;
    const [, hours = 0, minutes = 0, seconds = 0] = match;
    return Number(hours) * 3600 + Number(minutes) * 60 + Number(seconds);
};

/** How long something took, from an ISO-8601 duration. */
export const formatElapsed = (value: string): string => {
    const total = secondsOf(value);
    if (total === undefined) return value;

    const millis = Math.round(total * 1000);
    if (millis === 0) return '< 1 ms';
    if (millis < 1000) return `${millis} ms`;

    const tenths = Math.round(total * 10) / 10;
    if (tenths < 60) return `${tenths.toLocaleString('cs-CZ')} s`;

    const whole = Math.round(total);
    return [
        [Math.floor(whole / 3600), 'h'],
        [Math.floor(whole / 60) % 60, 'min'],
        [whole % 60, 's'],
    ].filter(([count]) => count !== 0).map(([count, unit]) => `${count} ${unit}`).join(' ');
};

/** How often something repeats, from an ISO-8601 duration, in the largest unit that fits exactly. */
export const formatInterval = (value: string): string => {
    const total = secondsOf(value);
    if (total === undefined) return value;

    if (total % 3600 === 0) return labels.scheduledJobs.every(total / 3600, 'h');
    if (total % 60 === 0) return labels.scheduledJobs.every(total / 60, 'min');
    return labels.scheduledJobs.every(total, 's');
};
