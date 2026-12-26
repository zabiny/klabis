import {type ReactElement} from 'react';
import {CampaignDetail} from '../../components/membership-fees/CampaignDetail.tsx';
import type {FeeSelectionCampaignDetail} from '../../components/membership-fees/CampaignDetail.tsx';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {BackLink} from '../../components/navigation/BackLink.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

interface FeeSelectionCampaignDetailContentProps {
    resourceData: FeeSelectionCampaignDetail;
}

const FeeSelectionCampaignDetailContent = ({resourceData}: FeeSelectionCampaignDetailContentProps): ReactElement => {
    usePageTitle(resourceData.year?.toString());

    return (
        <div className="flex flex-col gap-6">
            <div className="flex items-center gap-2 text-sm text-text-secondary">
                <BackLink parent={{path: '/membership-fee-types', title: labels.nav['membership-fees']}}/>
                <span>/</span>
                <span className="text-text-primary font-medium">{resourceData.year}</span>
            </div>

            <h1 className="text-[28px] font-bold text-text-primary">{resourceData.year}</h1>

            <CampaignDetail/>
        </div>
    );
};

export const FeeSelectionCampaignDetailPage = (): ReactElement => (
    <HalPageGate<FeeSelectionCampaignDetail>>
        {resourceData => <FeeSelectionCampaignDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
