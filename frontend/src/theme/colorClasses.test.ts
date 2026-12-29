import {readdirSync, readFileSync} from 'node:fs';
import {join, relative} from 'node:path';
import {describe, expect, it} from 'vitest';
import config from '../../tailwind.config';

// Tailwind silently generates no CSS for a class with an undefined shade, or with an opacity
// modifier on a colour given by a CSS variable without an alpha channel.

const SRC = join(__dirname, '..');

const colors = config.theme?.extend?.colors as Record<string, Record<string, string>>;

const SEMANTIC_CLASS = new RegExp(
    '(?<=^|[\\s\'"`:!])'
    + '(?:bg|text|border(?:-[trblxy])?|ring(?:-offset)?|divide|outline|fill|stroke|from|via|to|placeholder|decoration|shadow|caret|accent)'
    + `-(${Object.keys(colors).join('|')})`
    + '(?:-([a-z][a-z-]*))?'
    + '(/[\\w.\\[\\]]+)?'
    + '(?=$|[\\s\'"`;!}$])',
    'gm',
);

const findClassesWithoutCss = (source: string): string[] =>
    Array.from(source.matchAll(SEMANTIC_CLASS))
        .filter(([, color, shade = 'DEFAULT', opacity]) => opacity || !(shade in colors[color]))
        .map(([className]) => className);

const sourceFiles = readdirSync(SRC, {recursive: true, encoding: 'utf-8'})
    .filter((file) => /\.(tsx?|css)$/.test(file) && !/\.test\.tsx?$|__tests__|__mocks__/.test(file))
    .map((file) => join(SRC, file));

describe('semantic colour classes', () => {
    it('recognises an undefined shade and an opacity modifier behind any variant', () => {
        expect(findClassesWithoutCss('"text-text-muted hover:text-primary-light dark:hover:bg-primary/20 border-l-primary ring-focus-ring text-on-primary"'))
            .toEqual(['text-primary-light', 'bg-primary/20']);
    });

    it('generate CSS everywhere in the sources', () => {
        const found = sourceFiles.flatMap((file) =>
            findClassesWithoutCss(readFileSync(file, 'utf-8'))
                .map((className) => `${relative(SRC, file)}: ${className}`));

        expect(found).toEqual([]);
    });
});
