import {type ReactElement} from 'react';
import {Link} from 'react-router-dom';
import {ArrowRight} from 'lucide-react';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {toRoutePath} from '../../api/apiPath';
import {formatDate} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';
import {ListItem, SectionCard} from '../UI';
import {KlabisTable, TableCell} from '../KlabisTable';

interface CampaignSummary {
    id: string;
    year: number;
    votingDeadline: string;
    _links: {
        self: {href: string};
    };
}

interface PastCampaignsSectionProps {
    pastCampaignsHref: string | null;
}

const YearLink = ({campaign}: {campaign: CampaignSummary}): ReactElement => (
    <Link to={toRoutePath(campaign._links.self.href)} className="num font-medium text-link hover:underline">
        {campaign.year}
    </Link>
);

const DetailLink = ({campaign}: {campaign: CampaignSummary}): ReactElement => (
    <Link
        to={toRoutePath(campaign._links.self.href)}
        className="ml-auto flex h-control-sm w-control-sm items-center justify-center rounded-md text-text-muted hover:bg-surface-hover hover:text-text"
        aria-label={labels.membershipFees.openCampaignDetail}
    >
        <ArrowRight size={16}/>
    </Link>
);

const deadline = (campaign: CampaignSummary): string =>
    campaign.votingDeadline ? formatDate(campaign.votingDeadline) : '—';

export const PastCampaignsSection = ({pastCampaignsHref}: PastCampaignsSectionProps): ReactElement | null => {
    const {items: campaigns, isLoading} = useHalCollection<CampaignSummary>(pastCampaignsHref ?? undefined);

    if (!pastCampaignsHref) {
        return null;
    }

    if (isLoading) {
        return null;
    }

    return (
        <SectionCard flush title={labels.sections.pastCampaigns}>
            <KlabisTable<CampaignSummary>
                data={campaigns}
                emptyMessage={labels.membershipFees.noPastCampaigns}
                renderMobileItem={(campaign) => (
                    <ListItem
                        title={<YearLink campaign={campaign}/>}
                        meta={<span className="num">{labels.fields.votingDeadline}: {deadline(campaign)}</span>}
                        trailing={<DetailLink campaign={campaign}/>}
                    />
                )}
            >
                <TableCell<CampaignSummary> column="year" dataRender={({item}) => <YearLink campaign={item}/>}>
                    {labels.fields.year}
                </TableCell>
                <TableCell<CampaignSummary>
                    column="votingDeadline"
                    dataRender={({item}) => <span className="num">{deadline(item)}</span>}
                >
                    {labels.fields.votingDeadline}
                </TableCell>
                <TableCell<CampaignSummary> column="_actions" dataRender={({item}) => <DetailLink campaign={item}/>}>
                    {''}
                </TableCell>
            </KlabisTable>
        </SectionCard>
    );
};
