import {labels} from '../../localization';
import {DEFAULT_CURRENCY, parseMoneyInput} from '../../utils/money.ts';

export interface MoneyRules {
    /** Zero is refused too; a negative amount always is. */
    positive?: boolean;
    czkOnly?: boolean;
    czkOnlyMessage?: string;
}

/** Why the value of a money field must not be sent; `required` is left to the form. */
export const moneyInputError = (value: unknown, {positive, czkOnly, czkOnlyMessage}: MoneyRules): string | undefined => {
    const result = parseMoneyInput(typeof value === 'string' ? value : '');
    if (result.kind === 'empty') return undefined;
    if (result.kind === 'invalid') {
        return result.problem === 'decimals' ? labels.moneyInput.tooManyDecimals : labels.moneyInput.invalid;
    }
    const {amount, currency} = result.money;
    if (amount.startsWith('-')) return labels.moneyInput.negative;
    if (positive && amount === '0') return labels.moneyInput.notPositive;
    if (czkOnly && currency !== DEFAULT_CURRENCY) return czkOnlyMessage ?? labels.moneyInput.czkOnly;
    return undefined;
};
