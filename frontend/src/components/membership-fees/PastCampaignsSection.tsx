import {type ReactElement} from 'react';
import {Link} from 'react-router-dom';
import {ArrowRight} from 'lucide-react';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {toRoutePath} from '../../api/apiPath';
import {formatDate} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';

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

export const PastCampaignsSection = ({pastCampaignsHref}: PastCampaignsSectionProps): ReactElement | null => {
    const {items: campaigns, isLoading} = useHalCollection<CampaignSummary>(pastCampaignsHref ?? undefined);

    if (!pastCampaignsHref) {
        return null;
    }

    if (isLoading) {
        return null;
    }

    return (
        <div className="flex flex-col gap-4">
            <h2 className="text-xl font-bold text-text-primary">{labels.sections.pastCampaigns}</h2>

            {campaigns.length === 0 ? (
                <p className="text-sm text-text-secondary">{labels.membershipFees.noPastCampaigns}</p>
            ) : (
                <div className="bg-surface border border-border-subtle rounded-xl overflow-hidden">
                    <table className="w-full text-sm">
                        <thead>
                            <tr className="bg-bg-subtle border-b border-border-subtle" style={{height: '44px'}}>
                                <th className="px-5 text-left text-xs font-semibold text-text-secondary">{labels.fields.year}</th>
                                <th className="px-5 text-left text-xs font-semibold text-text-secondary">{labels.fields.votingDeadline}</th>
                                <th className="px-5 w-12"></th>
                            </tr>
                        </thead>
                        <tbody>
                            {campaigns.map((campaign) => (
                                <tr
                                    key={campaign.id}
                                    className="border-b border-border-subtle last:border-0 hover:bg-bg-subtle"
                                    style={{height: '60px'}}
                                >
                                    <td className="px-5 text-text-primary font-medium">
                                        <Link
                                            to={toRoutePath(campaign._links.self.href)}
                                            className="hover:text-primary-hover"
                                        >
                                            {campaign.year}
                                        </Link>
                                    </td>
                                    <td className="px-5 text-text-primary">
                                        {campaign.votingDeadline ? formatDate(campaign.votingDeadline) : '—'}
                                    </td>
                                    <td className="px-5">
                                        <Link
                                            to={toRoutePath(campaign._links.self.href)}
                                            className="flex items-center justify-center w-8 h-8 rounded-[6px] bg-bg-subtle text-text-secondary hover:bg-primary-subtle"
                                            aria-label={labels.membershipFees.openCampaignDetail}
                                        >
                                            <ArrowRight size={16}/>
                                        </Link>
                                    </td>
                                </tr>
                            ))}
                        </tbody>
                    </table>
                </div>
            )}
        </div>
    );
};
