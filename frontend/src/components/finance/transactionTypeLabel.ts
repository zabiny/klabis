import {labels} from '../../localization';

export const transactionTypeLabel = (type: string | undefined): string =>
    type === 'DEPOSIT' ? labels.finance.typeDeposit : labels.finance.typeCharge;
