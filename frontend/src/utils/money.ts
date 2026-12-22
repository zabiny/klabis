// Imports nothing on purpose: localization/labels.ts uses this module.

export const DEFAULT_CURRENCY = 'CZK';

/** An amount of the API, kept as decimal text so that no floating point gets into it. */
export interface Money {
    amount: string;
    currency: string;
}

export type MoneyInputProblem = 'format' | 'decimals' | 'currency';

export type MoneyInputResult =
    | {kind: 'empty'}
    | {kind: 'invalid'; problem: MoneyInputProblem}
    | {kind: 'valid'; money: Money};

const API_TEXT = /^(-?\d+(?:\.\d+)?) ([A-Z]{3})$/;
const TYPED_TEXT = /^(-?)(\d{1,3}(?: \d{3})+|\d+)(?:[.,](\d+))? ?(\p{L}+)?$/u;
const CZK_SYMBOL = 'Kč';

let knownCurrencies: Set<string> | undefined;

const isKnownCurrency = (code: string): boolean => {
    knownCurrencies ??= new Set(Intl.supportedValuesOf('currency'));
    return knownCurrencies.has(code);
};

export const parseMoney = (value: unknown): Money | undefined => {
    const match = typeof value === 'string' ? API_TEXT.exec(value) : null;
    return match ? {amount: match[1], currency: match[2]} : undefined;
};

const displayText = ({amount, currency}: Money): string => {
    const [integer, fraction = ''] = amount.split('.');
    const grouped = integer.replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
    const decimals = /^0*$/.test(fraction) ? '' : `,${fraction.padEnd(2, '0')}`;
    return `${grouped}${decimals} ${currency === DEFAULT_CURRENCY ? CZK_SYMBOL : currency}`;
};

/** UI form of an API amount; a placeholder when there is none. */
export const formatMoney = (value: unknown, options?: {absolute?: boolean}): string => {
    const money = parseMoney(value);
    if (!money) return `- ${CZK_SYMBOL}`;
    return displayText(options?.absolute ? {...money, amount: money.amount.replace(/^-/, '')} : money);
};

export const toApiText = ({amount, currency}: Money): string => `${amount} ${currency}`;

/** Parses what a user typed; a number without a currency takes `fieldCurrency`. */
export const parseMoneyInput = (text: string, fieldCurrency: string = DEFAULT_CURRENCY): MoneyInputResult => {
    const normalized = text.normalize('NFC').replace(/\s+/g, ' ').trim();
    if (normalized === '') return {kind: 'empty'};

    const match = TYPED_TEXT.exec(normalized);
    if (!match) return {kind: 'invalid', problem: 'format'};
    const [, sign, typedInteger, typedFraction = '', typedCurrency] = match;

    let currency = fieldCurrency;
    if (typedCurrency) {
        currency = typedCurrency.toUpperCase() === CZK_SYMBOL.toUpperCase() ? DEFAULT_CURRENCY : typedCurrency.toUpperCase();
        if (!isKnownCurrency(currency)) return {kind: 'invalid', problem: 'currency'};
    }
    if (typedFraction.length > 2) return {kind: 'invalid', problem: 'decimals'};

    const integer = typedInteger.replace(/ /g, '').replace(/^0+(?=\d)/, '');
    const fraction = typedFraction.replace(/0+$/, '');
    const absolute = fraction ? `${integer}.${fraction}` : integer;
    const amount = sign && absolute !== '0' ? `-${absolute}` : absolute;
    return {kind: 'valid', money: {amount, currency}};
};
