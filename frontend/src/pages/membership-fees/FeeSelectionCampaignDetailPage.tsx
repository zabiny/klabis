import {type ReactElement} from 'react';
import {CampaignDetail} from '../../components/membership-fees/CampaignDetail.tsx';
import type {FeeSelectionCampaignDetail} from '../../components/membership-fees/CampaignDetail.tsx';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {Card, PageHeader} from '../../components/UI';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

interface FeeSelectionCampaignDetailContentProps {
    resourceData: FeeSelectionCampaignDetail;
}

const FeeSelectionCampaignDetailContent = ({resourceData}: FeeSelectionCampaignDetailContentProps): ReactElement => {
    usePageTitle(resourceData.year?.toString());

    return (
        <CampaignDetail
            renderOverview={(actions, data) => (
                <>
                    <PageHeader
                        breadcrumbs={<BackLink parent={{path: '/membership-fee-types', title: labels.nav['membership-fees']}}/>}
                        title={resourceData.year}
                        actions={actions}
                    />
                    <Card className="px-5 py-2">{data}</Card>
                </>
            )}
        />
    );
};

export const FeeSelectionCampaignDetailPage = (): ReactElement => (
    <HalPageGate<FeeSelectionCampaignDetail>>
        {resourceData => <FeeSelectionCampaignDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
