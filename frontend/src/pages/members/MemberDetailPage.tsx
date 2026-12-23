import {type ReactElement, useState} from 'react';
import {Link, useLocation, useNavigate} from 'react-router-dom';
import {Check} from 'lucide-react';
import {PermissionsDialog} from '../../components/members/PermissionsDialog';
import {usePermissionsEditor} from '../../hooks/usePermissionsEditor.ts';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {Alert, Button} from '../../components/UI';
import {HalPageGate} from '../HalPageGate.tsx';
import {type FormRenderHelpers} from '../../components/HalNavigator2/halforms';
import type {HalFormsTemplate} from '../../api';
import {HalFormDisplay} from '../../components/HalNavigator2/HalFormDisplay.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {labels, getEnumLabel} from '../../localization';
import {useMembershipSuspension} from './useMembershipSuspension.tsx';
import {useInlineEditing} from '../../hooks/useInlineEditing.ts';
import {ChangePasswordDialog} from '../../components/auth/ChangePasswordDialog.tsx';
import {LegalGuardiansSection} from '../../components/legal-guardians/LegalGuardiansSection.tsx';
import {formatPersonName} from '../../components/members/formatPersonName.ts';
import {type FieldRenderer, type MemberDetail, memberRel} from './memberDetailFields';
import {MemberAddressSection} from './MemberAddressSection';
import {MemberContactSection} from './MemberContactSection';
import {MemberDeactivationSection} from './MemberDeactivationSection';
import {MemberDetailHeader} from './MemberDetailHeader';
import {MemberDocumentsSection} from './MemberDocumentsSection';
import {MemberPersonalInfoSection} from './MemberPersonalInfoSection';
import {MemberSupplementarySection} from './MemberSupplementarySection';

export const MemberDetailPage = (): ReactElement => {
    const location = useLocation();
    const initialEditing = !!(location.state as { editing?: boolean })?.editing;

    return (
        <HalPageGate<MemberDetail>>
            {(resourceData) => <MemberDetailContent resourceData={resourceData} initialEditing={initialEditing}/>}
        </HalPageGate>
    );
};

interface MemberDetailContentProps {
    resourceData: MemberDetail;
    initialEditing?: boolean;
}

const MemberDetailContent = ({resourceData, initialEditing = false}: MemberDetailContentProps) => {
    const {navigateToResource, getResourceLink} = useHalPageData();
    const [isPermissionsDialogOpen, setIsPermissionsDialogOpen] = useState(false);
    const permissionsUrl = getResourceLink(memberRel('permissions'))?.href;
    const permissionsEditor = usePermissionsEditor(
        permissionsUrl,
        {enabled: isPermissionsDialogOpen, onSaved: () => setIsPermissionsDialogOpen(false)},
    );
    const openPermissionsDialog = () => {
        permissionsEditor.resetError();
        setIsPermissionsDialogOpen(true);
    };
    const accountActivationDialog = useTemplateDialog({
        size: '2xl',
        note: <p className="text-text-secondary">{labels.accountActivation.confirm}</p>,
        submitLabel: labels.templates.sendMemberAccountActivation,
    });

    const suspension = useMembershipSuspension();
    const [isChangePasswordOpen, setIsChangePasswordOpen] = useState(false);
    const navigate = useNavigate();

    const member = resourceData;
    const showDeactivation = member.active === false;
    const setGuardiansTemplate = resourceData._templates?.setMemberLegalGuardians ?? null;
    const showGuardiansSection = !!resourceData._links?.legalGuardians || setGuardiansTemplate !== null;

    const template: HalFormsTemplate | null = resourceData?._templates?.updateMember ?? null;
    const hasEditTemplate = template !== null;

    const {isEditing, enrichedTemplate, enrichedFieldNames, editableFieldNames, startEditing, cancelEditing, postprocessPayload} =
        useInlineEditing(template, resourceData as Record<string, unknown>, {
            initialEditing,
            onCancel: initialEditing ? () => navigate(-1) : undefined,
        });

    const renderContent = (helpers?: FormRenderHelpers) => {
        // Only fields editable in the original template render as inputs; fields synthesised
        // as read-only (e.g. gender for a self-editing member without MEMBERS:MANAGE) fall
        // through to the formatted read-only value.
        const field: FieldRenderer = (name, readOnlyValue) =>
            (isEditing && editableFieldNames.has(name) && helpers
                ? helpers.renderInput(name)
                : null) ?? readOnlyValue;

        const leftColumn = (
            <div className="flex flex-col gap-8">
                {hasEditTemplate && (
                    <MemberPersonalInfoSection
                        member={member}
                        isEditing={isEditing}
                        field={field}
                        hasBirthNumberField={enrichedFieldNames.has('birthNumber')}
                    />
                )}
                <MemberContactSection member={member} field={field}/>
                <MemberAddressSection member={member} isEditing={isEditing} field={field}/>
            </div>
        );

        const rightColumn = hasEditTemplate ? (
            <div className="flex flex-col gap-8">
                <MemberSupplementarySection member={member} isEditing={isEditing} field={field}/>
                <MemberDocumentsSection member={member} isEditing={isEditing} field={field}/>
            </div>
        ) : null;

        return (
            <div className="flex flex-col gap-8">
                <div>
                    <Link to="/members" className="text-sm text-primary hover:text-primary-light">
                        {labels.ui.backToList}
                    </Link>
                </div>

                <MemberDetailHeader
                    member={member}
                    isEditing={isEditing}
                    onEdit={startEditing}
                    onChangePassword={() => setIsChangePasswordOpen(true)}
                    onOpenRel={(rel) => navigateToResource(getResourceLink(rel)!)}
                    onOpenPermissions={openPermissionsDialog}
                    onSuspend={(action) => suspension.open(action, member)}
                    onSendActivation={(action) => accountActivationDialog.open(action, {
                        successMessage: labels.accountActivation.sent,
                    })}
                />

                {!isEditing && member.missingData && member.missingData.length > 0 && (
                    <Alert severity="warning">
                        {labels.memberCompleteness.missingDataWarning(
                            member.missingData.map((item) => getEnumLabel('missingDataItem', item)).join(', ')
                        )}
                    </Alert>
                )}

                <hr className="border-border"/>

                {hasEditTemplate ? (
                    <div className="grid grid-cols-1 lg:grid-cols-2 gap-10">
                        {leftColumn}
                        {rightColumn}
                    </div>
                ) : leftColumn}

                {showGuardiansSection && (
                    <LegalGuardiansSection
                        guardiansLink={resourceData._links?.legalGuardians}
                        resource={resourceData}
                        editTemplateName="setMemberLegalGuardians"
                    />
                )}

                {showDeactivation && <MemberDeactivationSection member={member}/>}

                {isEditing && (
                    <div className="flex justify-end gap-3 pt-4 border-t border-border">
                        <Button
                            variant="secondary"
                            onClick={cancelEditing}
                        >
                            {labels.buttons.cancel}
                        </Button>
                        {helpers?.renderField('submit')}
                    </div>
                )}
            </div>
        );
    };

    return (
        <>
            <ChangePasswordDialog
                isOpen={isChangePasswordOpen}
                onClose={() => setIsChangePasswordOpen(false)}
            />
            {accountActivationDialog.dialog}
            {suspension.dialog}
            {isPermissionsDialogOpen && (
                <PermissionsDialog
                    key={permissionsUrl}
                    onClose={() => setIsPermissionsDialogOpen(false)}
                    memberName={formatPersonName(member)}
                    memberRegistrationNumber={member.registrationNumber ?? undefined}
                    {...permissionsEditor}
                />
            )}
            {isEditing && enrichedTemplate ? (
                <HalFormDisplay
                    template={enrichedTemplate}
                    templateName="updateMember"
                    resourceData={resourceData}
                    onClose={cancelEditing}
                    postprocessPayload={postprocessPayload}
                    successMessage={labels.ui.savedSuccessfully}
                    submitButtonLabel={labels.buttons.saveChanges}
                    submitIcon={<Check className="w-4 h-4"/>}
                    customLayout={renderContent}
                />
            ) : renderContent() as ReactElement}
        </>
    );
};
