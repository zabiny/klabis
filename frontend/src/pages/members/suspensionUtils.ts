import {ApiError} from "../../api/apiError.ts";
import type {components} from "../../api/klabisApi";
import {parseMoney} from "../../utils/money.ts";

export type AffectedGroup = components["schemas"]["AffectedGroup"];

export type NegativeBalanceWarning = components["schemas"]["OutstandingDebtWarning"];

export type DependentMemberWarning = Omit<components["schemas"]["DependentMemberWarning"], 'debt' | 'groups'> & {
    debt?: NegativeBalanceWarning;
    groups?: AffectedGroup[];
};

export interface SuspensionBlockedWarning {
    groups: AffectedGroup[] | null;
    debt: NegativeBalanceWarning | null;
    dependentMembers?: DependentMemberWarning[];
}

export const parseSuspensionBlockedWarning409 = (error: unknown): SuspensionBlockedWarning | null => {
    if (!(error instanceof ApiError) || error.status !== 409) return null;
    const {groups: rawGroups, debt: rawDebt, dependentMembers: rawDependents} = error.params as {
        dependentMembers?: unknown;
        groups?: {affectedGroups?: unknown};
        debt?: {balance?: unknown; accountLink?: unknown};
    };

    const groups = Array.isArray(rawGroups?.affectedGroups)
        ? (rawGroups.affectedGroups as AffectedGroup[])
        : null;

    const debt =
        rawDebt && parseMoney(rawDebt.balance) && typeof rawDebt.accountLink === 'string'
            ? (rawDebt as NegativeBalanceWarning)
            : null;

    const dependentMembers = Array.isArray(rawDependents) && rawDependents.length > 0
        ? (rawDependents as Array<Omit<DependentMemberWarning, 'groups'> & {groups?: {affectedGroups?: AffectedGroup[]}}>)
            .map(({groups: dependentGroups, ...rest}) => ({...rest, groups: dependentGroups?.affectedGroups}))
        : undefined;

    return groups || debt || dependentMembers ? {groups, debt, dependentMembers} : null;
};
