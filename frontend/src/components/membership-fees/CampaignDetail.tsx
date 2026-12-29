import type {ReactElement, ReactNode} from 'react';
import {Calendar, Lock} from 'lucide-react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {useTemplateDialog} from '../HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import type {GetPublicationResource} from '../../api';
import {labels} from '../../localization';
import {formatDate} from '../../utils/dateUtils.ts';
import {toHref} from '../../api/hateoas.ts';
import {Button, DetailRow, SectionCard} from '../UI';
import {FeeGroupsTable} from './FeeGroupsTable.tsx';
import type {FeeGroupSummary} from './FeeGroupsTable.tsx';

export type FeeSelectionCampaignDetail = GetPublicationResource;

interface CampaignDetailProps {
    /** Places the campaign actions and data; by default an "active campaign" card. */
    renderOverview?: (actions: ReactNode, data: ReactNode) => ReactNode;
}

const activeCampaignCard = (actions: ReactNode, data: ReactNode): ReactNode => (
    <SectionCard title={labels.sections.activeCampaign} actions={actions}>{data}</SectionCard>
);

export const CampaignDetail = ({renderOverview = activeCampaignCard}: CampaignDetailProps): ReactElement | null => {
    const {resourceData} = useHalPageData<FeeSelectionCampaignDetail>();
    const campaignActions = halResource(resourceData);
    const changeDeadlineAction = campaignActions.template('changeDeadline');
    const closeCampaignAction = campaignActions.template('closeCampaign');
    const changeDeadlineDialog = useTemplateDialog({
        navigateOnSuccess: false,
    });
    const closeCampaignDialog = useTemplateDialog({navigateOnSuccess: false});

    const levelsHref = resourceData?._links?.levels ? toHref(resourceData._links.levels) : undefined;
    const {items: groups} = useHalCollection<FeeGroupSummary>(levelsHref);

    if (!resourceData) {
        return null;
    }

    const actions = (changeDeadlineAction || closeCampaignAction) && (
        <div className="flex flex-wrap gap-2">
            {changeDeadlineAction && (
                <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => changeDeadlineDialog.open(changeDeadlineAction)}
                    startIcon={<Calendar className="w-4 h-4"/>}
                >
                    {labels.templates.changeDeadline}
                </Button>
            )}
            {closeCampaignAction && (
                <Button
                    variant="danger-ghost"
                    size="sm"
                    onClick={() => closeCampaignDialog.open(closeCampaignAction)}
                    startIcon={<Lock className="w-4 h-4"/>}
                >
                    {labels.templates.closeCampaign}
                </Button>
            )}
        </div>
    );

    const data = (
        <dl className="grid grid-cols-1 gap-x-5 sm:grid-cols-2">
            <DetailRow label={labels.fields.year}>
                <span className="num">{resourceData.year}</span>
            </DetailRow>
            <DetailRow label={labels.fields.votingDeadline}>
                <span className="num">
                    {resourceData.votingDeadline ? formatDate(resourceData.votingDeadline) : '—'}
                </span>
            </DetailRow>
        </dl>
    );

    return (
        <div className="flex flex-col gap-4">
            {renderOverview(actions, data)}

            <SectionCard flush title={labels.sections.membershipFeeGroups}>
                <FeeGroupsTable groups={groups}/>
            </SectionCard>

            {changeDeadlineDialog.dialog}
            {closeCampaignDialog.dialog}
        </div>
    );
};
