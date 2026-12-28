import {type ReactElement, useEffect, useState} from 'react';
import {useNavigate} from 'react-router-dom';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {PageHeader, SectionCard, Skeleton} from '../../components/UI';
import {LegalGuardiansSection} from '../../components/legal-guardians/LegalGuardiansSection.tsx';
import {GroupMembersTable} from '../../components/groups/GroupMembersTable.tsx';
import type {GetLegalGuardianGroupResource, HalResourceLinks} from '../../api';
import {labels} from '../../localization';
import {ApiError} from '../../api/apiError.ts';
import {useToast} from '../../contexts/toastContext.ts';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';
import {MainAndSideLayout} from '../../components/UI/layout/MainAndSideLayout.tsx';
import {BackLink} from '../../components/navigation/BackLink.tsx';

const LegalGuardianGroupDetailContent = ({resourceData, onEditStarted}: {
    resourceData: GetLegalGuardianGroupResource;
    onEditStarted: () => void;
}): ReactElement => {
    usePageTitle(resourceData.name);
    const minors = resourceData.minors ?? [];

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                breadcrumbs={<BackLink parent={{path: '/legal-guardian-groups', title: labels.nav.legalGuardianGroups}}/>}
                title={resourceData.name}
            />

            <MainAndSideLayout
                main={(
                    <SectionCard caption flush title={labels.sections.legalGuardianGroupMinors}>
                        <GroupMembersTable
                            emptyMessage={labels.ui.noMinorsInGroup}
                            linkMembers
                            nameVariant="fullNameWithRegNumber"
                            members={minors.map(minor => ({
                                memberId: minor.memberId ?? '',
                                member: minor,
                                joinedAt: minor.joinedAt ?? '',
                                memberLink: minor._links?.member as HalResourceLinks | undefined,
                            }))}
                        />
                    </SectionCard>
                )}
                side={(
                    <LegalGuardiansSection
                        guardiansLink={resourceData._links?.legalGuardians}
                        resource={resourceData}
                        editTemplateName="setLegalGuardianGroupGuardians"
                        onEditStarted={onEditStarted}
                    />
                )}
            />
        </div>
    );
};

export const LegalGuardianGroupDetailPage = (): ReactElement => {
    const {error} = useHalPageData<GetLegalGuardianGroupResource>();
    const navigate = useNavigate();
    const {addToast} = useToast();
    const [guardiansEdited, setGuardiansEdited] = useState(false);

    // Changing guardians may merge this group into an existing one, which deletes it: the refetch then answers 404.
    const groupGone = guardiansEdited && error instanceof ApiError && error.status === 404;

    useEffect(() => {
        if (!groupGone) return;
        addToast(labels.ui.legalGuardianGroupMerged, 'info');
        navigate('/legal-guardian-groups', {replace: true});
    }, [groupGone, addToast, navigate]);

    if (groupGone) {
        return <Skeleton/>;
    }

    return (
        <HalPageGate<GetLegalGuardianGroupResource>>
            {(resourceData) => (
                <LegalGuardianGroupDetailContent resourceData={resourceData} onEditStarted={() => setGuardiansEdited(true)}/>
            )}
        </HalPageGate>
    );
};
