import type {ReactElement} from "react";
import {Card} from "../UI";
import {labels} from "../../localization";
import {formatMoney, parseMoney} from "../../utils/money.ts";

export const BalanceCard = ({balance}: {balance: string | undefined}): ReactElement => {
    const isNegative = !!parseMoney(balance)?.amount.startsWith('-');

    return (
        <Card className="p-5">
            <div className="flex flex-col gap-2">
                <p className="text-[13px] uppercase font-semibold text-text-muted tracking-wide">
                    {labels.finance.balance}
                </p>
                <p className={`num text-3xl font-bold ${isNegative ? 'text-danger' : 'text-success'}`}>
                    {formatMoney(balance)}
                </p>
            </div>
        </Card>
    );
};
