import {type ReactElement} from 'react';
import {HalSubresourceProvider} from '../../contexts/HalRouteContext.tsx';
import {CampaignDetail} from '../../components/membership-fees/CampaignDetail.tsx';
import {TypeCatalogSection} from '../../components/membership-fees/TypeCatalogSection.tsx';
import {PastCampaignsSection} from '../../components/membership-fees/PastCampaignsSection.tsx';
import type {ListFeeTypesResource} from '../../api';
import {toHref} from '../../api/hateoas.ts';
import {labels} from '../../localization';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {PageHeader} from '../../components/UI';

const MembershipFeesAdminContent = ({resourceData}: {resourceData: ListFeeTypesResource}): ReactElement => {
    const activeCampaignHref = resourceData._links?.activeCampaign
        ? toHref(resourceData._links.activeCampaign) : null;
    const pastCampaignsHref = resourceData._links?.pastCampaigns
        ? toHref(resourceData._links.pastCampaigns) : null;
    usePageTitle(labels.nav['membership-fees']);

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                title={labels.nav['membership-fees']}
                actions={!activeCampaignHref && <HalFormButton name="publishYear"/>}
            />

            {activeCampaignHref && (
                <HalSubresourceProvider subresourceLinkName="activeCampaign">
                    <CampaignDetail/>
                </HalSubresourceProvider>
            )}

            <TypeCatalogSection/>

            <PastCampaignsSection pastCampaignsHref={pastCampaignsHref}/>
        </div>
    );
};

export const MembershipFeesAdminPage = (): ReactElement => (
    <HalPageGate<ListFeeTypesResource>>
        {(resourceData) => <MembershipFeesAdminContent resourceData={resourceData}/>}
    </HalPageGate>
);
