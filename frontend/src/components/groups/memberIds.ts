export const memberIdsOf = (items: { memberId?: string }[] | undefined): string[] =>
    (items ?? []).flatMap(item => item.memberId ? [item.memberId] : []);
