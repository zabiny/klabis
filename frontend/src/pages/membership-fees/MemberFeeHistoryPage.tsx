import {type ReactElement} from 'react';
import {KlabisTable, TableCell} from '../../components/KlabisTable';
import {HalPageGate} from '../HalPageGate.tsx';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath.ts';
import {getEnumLabel, labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import type {GetFeeHistoryResource, GetMemberResource} from '../../api';
import {MemberFeeSection} from '../../components/membership-fees/MemberFeeSection';

const l = labels.memberFee;

type FeeAssignment = NonNullable<GetFeeHistoryResource['assignments']>[number];

const MemberBackLink = ({path}: {path: string}): ReactElement => {
    const {resourceData} = useHalPageData<GetMemberResource>();
    const title = resourceData ? formatPersonName(resourceData) : labels.sections.memberDetail;
    return <BackLink parent={{path, title}}/>;
};

const MemberFeeHistoryContent = ({resourceData}: {resourceData: GetFeeHistoryResource}): ReactElement => {
    const memberLink = resourceData._links?.member;
    const feeSummaryLink = resourceData._links?.feeSummary;
    const assignments = resourceData.assignments ?? [];
    usePageTitle(l.pageTitle);

    return (
        <div className="flex flex-col gap-6">
            {memberLink && (
                <HalSubresourceProvider subresourceLinkName="member">
                    <MemberBackLink path={toRoutePath(toHref(memberLink))}/>
                </HalSubresourceProvider>
            )}

            <h1 className="text-3xl font-bold text-text-primary">{l.pageTitle}</h1>

            {feeSummaryLink && (
                <MemberFeeSection feeSummaryHref={toHref(feeSummaryLink)}/>
            )}

            <div className="flex flex-col gap-3">
                <h2 className="text-xl font-bold text-text-primary">{l.historyTitle}</h2>
                <KlabisTable<FeeAssignment>
                    data={assignments}
                    emptyMessage={l.noHistory}
                >
                    <TableCell column="year">{l.historyYear}</TableCell>
                    <TableCell column="groupName">{l.historyLevel}</TableCell>
                    <TableCell
                        column="yearlyFee"
                        dataRender={({value}) => <span className="whitespace-nowrap">{formatMoney(value)}</span>}
                    >
                        {l.historyFee}
                    </TableCell>
                    <TableCell
                        column="source"
                        dataRender={({value}) => getEnumLabel('feeMemberSource', String(value))}
                    >
                        {l.historySource}
                    </TableCell>
                </KlabisTable>
            </div>
        </div>
    );
};

export const MemberFeeHistoryPage = (): ReactElement => (
    <HalPageGate<GetFeeHistoryResource>>
        {(resourceData) => <MemberFeeHistoryContent resourceData={resourceData}/>}
    </HalPageGate>
);
