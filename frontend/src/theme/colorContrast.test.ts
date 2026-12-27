import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import {describe, expect, it} from 'vitest';

const MIN_CONTRAST = 4.5;

type Mode = 'light' | 'dark';
type Rgba = [red: number, green: number, blue: number, alpha: number];

const css = readFileSync(join(__dirname, '../index.css'), 'utf-8');

const readTokens = (selector: string): Map<string, string> => {
    const block = new RegExp(`^\\s*${selector.replace('.', '\\.')} \\{([^}]*--color-[^}]*)\\}`, 'm').exec(css);
    if (!block) throw new Error(`No colour tokens for ${selector} in index.css`);
    return new Map(Array.from(block[1].matchAll(/--color-([\w-]+):\s*([^;]+);/g), ([, name, value]) => [name, value.trim()]));
};

const tokens: Record<Mode, Map<string, string>> = {light: readTokens(':root'), dark: readTokens('.dark')};

const parseColor = (value: string): Rgba => {
    const hex = /^#([0-9a-f]{2})([0-9a-f]{2})([0-9a-f]{2})$/i.exec(value);
    if (hex) return [parseInt(hex[1], 16), parseInt(hex[2], 16), parseInt(hex[3], 16), 1];
    const rgba = /^rgba\(\s*(\d+),\s*(\d+),\s*(\d+),\s*([\d.]+)\s*\)$/.exec(value);
    if (rgba) return [Number(rgba[1]), Number(rgba[2]), Number(rgba[3]), Number(rgba[4])];
    throw new Error(`Unsupported colour value: ${value}`);
};

const color = (mode: Mode, name: string): Rgba => {
    if (name === 'white') return [255, 255, 255, 1];
    if (name === 'transparent') return [0, 0, 0, 0];
    const value = tokens[mode].get(name);
    if (!value) throw new Error(`Unknown colour token ${name} in ${mode} mode`);
    return parseColor(value);
};

const blend = ([red, green, blue, alpha]: Rgba, under: Rgba): Rgba => [
    red * alpha + under[0] * (1 - alpha),
    green * alpha + under[1] * (1 - alpha),
    blue * alpha + under[2] * (1 - alpha),
    1,
];

const luminance = (rgba: Rgba): number => {
    const [red, green, blue] = rgba.slice(0, 3).map((channel) => {
        const c = channel / 255;
        return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
    });
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
};

const contrast = (first: Rgba, second: Rgba): number => {
    const [lighter, darker] = [luminance(first), luminance(second)].sort((a, b) => b - a);
    return (lighter + 0.05) / (darker + 0.05);
};

/** Backgrounds a translucent tint or a plain coloured text can lie on: page, card and nested section. */
const SURFACES = ['bg-base', 'bg-elevated', 'bg-subtle'];

interface Pair {
    text: string;
    /** Tint or solid colour under the text; without it the text lies directly on a surface. */
    background?: string;
    modes?: Mode[];
}

// Every pair is used by some component in src; extend the list together with the components.
const PAIRS: Pair[] = [
    // Messages, validation errors, icons
    {text: 'success'},
    {text: 'warning'},
    {text: 'error'},
    // Badges, ghost buttons, toast icons, tinted icon circles
    {text: 'success', background: 'success-bg'},
    {text: 'warning', background: 'warning-bg'},
    {text: 'error', background: 'error-bg'},
    {text: 'info', background: 'info-bg'},
    // Row error in a registration row marked for unregistering
    {text: 'error', background: 'warning-bg'},
    // Hovered remove icon of a multiselect chip
    {text: 'error', background: 'primary-subtle'},
    // Primary text on a tint: badges, buttons, chips, unread notification, calendar entries
    {text: 'primary-on-subtle', background: 'primary-subtle'},
    // Plain primary and accent text
    {text: 'primary'},
    {text: 'accent'},
    // Solid buttons; white on solid colours in dark mode is out of scope
    {text: 'white', background: 'error', modes: ['light']},
    {text: 'white', background: 'warning', modes: ['light']},
    {text: 'white', background: 'primary', modes: ['light']},
    // Hovered solid buttons
    {text: 'white', background: 'error-solid-hover', modes: ['light']},
    {text: 'white', background: 'warning-solid-hover', modes: ['light']},
    // Under the mouse pointer: ghost buttons, calendar entries, links
    {text: 'primary-on-subtle', background: 'primary-subtle-hover'},
    {text: 'warning', background: 'warning-bg-hover'},
    {text: 'error', background: 'error-bg-hover'},
    {text: 'primary-hover'},
    // Under the mouse pointer: ghost and secondary buttons, icon links, "add rule" button
    {text: 'warning', background: 'primary-subtle'},
    {text: 'primary-hover', background: 'primary-subtle'},
    // Hovered primary button, darker than at rest in both modes
    {text: 'white', background: 'primary-solid-hover'},
];

/** Below this the eye hardly notices that the background has changed. */
const MIN_HOVER_CHANGE = 1.08;

/** For pairs that can afford a change which is noticed at once. */
const CLEAR_HOVER_CHANGE = 1.15;

const HOVERS: [rest: string, hover: string, minChange?: number][] = [
    // Primary ghost button and calendar entry
    ['primary-subtle', 'primary-subtle-hover', CLEAR_HOVER_CHANGE],
    ['warning-bg', 'warning-bg-hover'],
    // danger-ghost cannot change more without losing the text contrast, so it is also outlined
    ['error-bg', 'error-bg-hover'],
    // Solid buttons
    ['primary', 'primary-solid-hover', CLEAR_HOVER_CHANGE],
    ['error', 'error-solid-hover', CLEAR_HOVER_CHANGE],
    ['warning', 'warning-solid-hover', CLEAR_HOVER_CHANGE],
    // Ghost button and elements resting on a card
    ['transparent', 'primary-subtle'],
    // Secondary button: rests on the card colour, the hover tint lies on whatever is behind it
    ['bg-elevated', 'primary-subtle-hover'],
    // Icon links and "add rule" button resting on a nested section colour
    ['bg-subtle', 'primary-subtle'],
    // Rows of the ORIS import dialog
    ['bg-elevated', 'bg-base'],
];

/** The text of solid buttons is white, so in dark mode their hover must not get lighter than the resting colour. */
const SOLID_BUTTONS = ['primary', 'error', 'warning'];

const cases = PAIRS.flatMap(({text, background, modes = ['light', 'dark']}) =>
    modes.flatMap((mode) => SURFACES.map((surface) =>
        ({mode, text, background, surface, on: background ?? 'no tint'}))));

const hoverCases = HOVERS.flatMap(([rest, hover, minChange = MIN_HOVER_CHANGE]) =>
    (['light', 'dark'] as const).flatMap((mode) =>
        SURFACES.map((surface) => ({mode, rest, hover, surface, minChange}))));

describe('colour token contrast', () => {
    it.each(cases)('$mode: $text on $on over $surface', ({mode, text, background, surface}) => {
        const page = color(mode, surface);
        const shown = background ? blend(color(mode, background), page) : page;

        expect(contrast(blend(color(mode, text), shown), shown)).toBeGreaterThanOrEqual(MIN_CONTRAST);
    });

    it.each(hoverCases)('$mode: $hover differs from $rest over $surface', ({mode, rest, hover, surface, minChange}) => {
        const page = color(mode, surface);

        expect(contrast(blend(color(mode, hover), page), blend(color(mode, rest), page)))
            .toBeGreaterThanOrEqual(minChange);
    });

    it.each(SOLID_BUTTONS)('dark: white text on the hovered %s button is not weaker than at rest', (name) => {
        const white = color('dark', 'white');

        expect(contrast(white, color('dark', `${name}-solid-hover`)))
            .toBeGreaterThanOrEqual(contrast(white, color('dark', name)));
    });
});
