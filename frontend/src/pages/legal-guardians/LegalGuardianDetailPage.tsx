import type {ReactElement} from 'react';
import {Pencil, UserPlus} from 'lucide-react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {Button, Card, DetailRow} from '../../components/UI';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import type {GetLegalGuardianResource} from '../../api';
import {asLinkArray, selfHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath.ts';
import type {TakeOverState} from '../members/useTakeOverRegistration.ts';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

const LegalGuardianDetailContent = ({resourceData}: {resourceData: GetLegalGuardianResource}): ReactElement => {
    usePageTitle(formatPersonName(resourceData));
    const {navigateToResource} = useHalPageData();
    const registerAsMember = resourceData._links?.registerAsMember;
    const selfLink = selfHref(resourceData);

    const registerAsMemberClick = () => {
        const registerLink = asLinkArray(registerAsMember)[0];
        if (!registerLink || !selfLink) return;
        const state: TakeOverState = {takeOverLegalGuardianId: resourceData.userId, returnTo: toRoutePath(selfLink)};
        navigateToResource(registerLink, {state});
    };

    return (
        <div className="flex flex-col gap-8">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
                <h1 className="text-3xl font-bold text-text-primary">
                    {formatPersonName(resourceData)}
                </h1>
                <div className="flex gap-2">
                    {registerAsMember && (
                        <Button variant="secondary" startIcon={<UserPlus className="w-4 h-4"/>} onClick={registerAsMemberClick}>
                            {labels.buttons.registerAsMember}
                        </Button>
                    )}
                    <HalFormButton name="updateLegalGuardian" icon={<Pencil className="w-4 h-4"/>}/>
                </div>
            </div>

            <hr className="border-border"/>

            <Card className="p-6">
                <dl>
                    <DetailRow label={labels.fields.loginName}>
                        <span className="font-mono">{resourceData.loginName}</span>
                    </DetailRow>
                    <DetailRow label={labels.fields.email}>{resourceData.email}</DetailRow>
                    <DetailRow label={labels.fields.phone}>{resourceData.phone}</DetailRow>
                </dl>
            </Card>
        </div>
    );
};

export const LegalGuardianDetailPage = (): ReactElement => (
    <HalPageGate<GetLegalGuardianResource>>
        {(resourceData) => <LegalGuardianDetailContent resourceData={resourceData}/>}
    </HalPageGate>
);
