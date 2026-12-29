import {readdirSync, readFileSync} from 'node:fs';
import {join, relative} from 'node:path';
import {describe, expect, it} from 'vitest';

const TEXT_CONTRAST = 4.5;
const CONTROL_CONTRAST = 3;

/** Below this the eye hardly notices that the background has changed. */
const MIN_HOVER_CHANGE = 1.08;

type Mode = 'light' | 'dark';

const MODES: Mode[] = ['light', 'dark'];

const css = ['../index.css', './brand.css']
    .map((file) => readFileSync(join(__dirname, file), 'utf-8'))
    .join('\n');

const readTokens = (selector: string): Map<string, string> => {
    const blocks = css.matchAll(new RegExp(`^\\s*${selector.replace('.', '\\.')} \\{([^}]*)\\}`, 'gm'));
    return new Map(Array.from(blocks).flatMap(([, block]) =>
        Array.from(block.matchAll(/--([\w-]+):\s*([^;]+);/g), ([, name, value]): [string, string] => [name, value.trim()])));
};

const tokens: Record<Mode, Map<string, string>> = {light: readTokens(':root'), dark: readTokens('.dark')};

const luminance = (mode: Mode, name: string): number => {
    const value = tokens[mode].get(name);
    const hex = /^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})$/i.exec(value ?? '');
    if (!hex) throw new Error(`Colour token --${name} in ${mode} mode is not a hex colour: ${value}`);
    const [red, green, blue] = hex.slice(1).map((channel) => {
        const c = parseInt(channel, 16) / 255;
        return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
    });
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
};

const contrast = (mode: Mode, first: string, second: string): number => {
    const [lighter, darker] = [luminance(mode, first), luminance(mode, second)].sort((a, b) => b - a);
    return (lighter + 0.05) / (darker + 0.05);
};

const SURFACES = ['bg', 'surface', 'surface-sunken'];
const STATUSES = ['success', 'warning', 'danger', 'info'];
const SUBTLES = ['primary-subtle', ...STATUSES.map((status) => `${status}-subtle`)];

const pairs = (texts: string[], backgrounds: string[]): [string, string][] =>
    texts.flatMap((text) => backgrounds.map((background): [string, string] => [text, background]));

const TEXT_PAIRS: [text: string, background: string][] = [
    ...pairs(['text', 'text-muted'], [...SURFACES, 'surface-hover']),
    ...pairs(['text', 'text-muted'], SUBTLES),
    ...pairs(['link', ...STATUSES], SURFACES),
    ...STATUSES.map((status): [string, string] => [status, `${status}-subtle`]),
    ['primary-subtle-text', 'primary-subtle'],
    ...pairs(['on-primary'], ['primary', 'primary-hover']),
    ['on-danger', 'danger'],
];

const CONTROL_PAIRS = pairs(['border-strong', 'focus-ring'], SURFACES);

const inBothModes = (list: [string, string][]) =>
    MODES.flatMap((mode) => list.map(([foreground, background]) => ({mode, foreground, background})));

describe('colour token contrast', () => {
    it.each(inBothModes(TEXT_PAIRS))('$mode: text $foreground on $background', ({mode, foreground, background}) => {
        expect(contrast(mode, foreground, background)).toBeGreaterThanOrEqual(TEXT_CONTRAST);
    });

    it.each(inBothModes(CONTROL_PAIRS))('$mode: control $foreground on $background', ({mode, foreground, background}) => {
        expect(contrast(mode, foreground, background)).toBeGreaterThanOrEqual(CONTROL_CONTRAST);
    });

    it.each(inBothModes([
        ['primary-hover', 'primary'],
        ['surface-hover', 'surface'],
        ['surface-hover', 'bg'],
    ]))('$mode: hover $foreground differs from $background', ({mode, foreground, background}) => {
        expect(contrast(mode, foreground, background)).toBeGreaterThanOrEqual(MIN_HOVER_CHANGE);
    });
});

// The primary colours are fills: as text on the dark surfaces they are below the contrast limit.
describe('hover text colour', () => {
    const src = join(__dirname, '..');
    const files = readdirSync(src, {recursive: true, encoding: 'utf-8'})
        .filter((file) => /\.tsx?$/.test(file) && !/\.test\.tsx?$/.test(file))
        .map((file) => join(src, file));

    it('is never a primary fill colour', () => {
        const offending = files
            .filter((file) => /hover:text-primary(-hover)?(?![\w-])/.test(readFileSync(file, 'utf-8')))
            .map((file) => relative(src, file));

        expect(offending).toEqual([]);
    });
});
