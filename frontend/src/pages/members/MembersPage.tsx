import {type ReactElement, type ReactNode, useMemo, useState} from "react";
import type {HalResponse, Link, ListMembersItemResource} from "../../api";
import {FinanceTransactionDialog} from "../../components/finance/FinanceTransactionDialog.tsx";
import {TableCell} from "../../components/KlabisTable";
import {HalEmbeddedTable} from "../../components/HalNavigator2/HalEmbeddedTable.tsx";
import {useHalPageData} from "../../hooks/useHalPageData.ts";
import {MemberPermissionsDialog} from "../../components/members/MemberPermissionsDialog.tsx";
import {useTemplateDialog} from "../../components/HalNavigator2/useTemplateDialog.tsx";
import {halResource} from "../../api/halResource";
import {Badge, Button, PageHeader, RowActionButton} from "../../components/UI";
import {HalFormTemplateButton} from "../../components/HalNavigator2/HalFormTemplateButton.tsx";
import {useInlineCreate} from "../../hooks/useInlineCreate.tsx";
import {OrisSyncDialog} from "../../components/sync/OrisSyncDialog.tsx";
import {useAuthorizedMutation} from "../../hooks/useAuthorizedFetch.ts";
import {DisplayContactText} from "./DisplayContactText.tsx";
import {Banknote, Pencil, RefreshCw, Shield, UserCheck, UserX} from "lucide-react";
import type {TableCellRenderProps} from "../../components/KlabisTable/types.ts";
import {labels} from "../../localization";
import {SyncStatusIndicator} from "../../components/sync/SyncStatusIndicator.tsx";
import {useMembershipSuspension} from "./useMembershipSuspension.tsx";
import {formatPersonName} from "../../components/members/formatPersonName.ts";
import {
    DEFAULT_MEMBER_STATUS,
    MembersFilterBar,
    type MembersFilterValue
} from "../../components/members/MembersFilterBar.tsx";
import {useUrlFilters} from "../../hooks/useUrlFilters.ts";
import {toQuery} from "./membersQuery.ts";
import {useTakeOverRegistration} from "./useTakeOverRegistration.ts";
import {renderRegistrationForm} from "./RegistrationForm.tsx";
import {HalPageGate} from "../HalPageGate.tsx";
import {usePageTitle} from "../../hooks/usePageTitle.ts";

type MemberSummaryData = ListMembersItemResource;

interface MemberPermissionsDialogState {
    member: MemberSummaryData;
    permissionsUrl: string;
}

const MembersPageContent = ({resourceData}: {resourceData: HalResponse}): ReactElement => {
    usePageTitle(labels.sections.members);
    const {navigateToResource, refetch} = useHalPageData();
    const [permissionsDialog, setPermissionsDialog] = useState<MemberPermissionsDialogState | null>(null);
    const [transactionDialogAccount, setTransactionDialogAccount] = useState<Link | null>(null);
    const [isSyncDialogOpen, setIsSyncDialogOpen] = useState(false);
    const orisSync = useAuthorizedMutation({method: 'POST'});

    const importFromOrisTemplate = resourceData._templates?.importFromOris;
    const importFromOrisHref = halResource(resourceData).template('importFromOris')?.href;
    const hasImportFromOris = !!importFromOrisTemplate;

    const startOrisSync = () => {
        setIsSyncDialogOpen(true);
        if (importFromOrisHref) {
            orisSync.mutate({url: importFromOrisHref}, {onSuccess: () => refetch()});
        }
    };

    const suspension = useMembershipSuspension();

    const actionDialog = useTemplateDialog({
        size: '2xl',
        title: (template, name) => template.title ?? name,
    });

    const hasManageAuthority = resourceData._templates?.registerMember !== undefined;

    const {values, setValues} = useUrlFilters({
        status: {type: 'string', default: DEFAULT_MEMBER_STATUS},
        q: {type: 'string'},
        incomplete: {type: 'boolean'},
    });
    const filterValue = values as MembersFilterValue;
    const extraParams = useMemo(() => toQuery(filterValue), [filterValue]);

    const create = useInlineCreate(resourceData, 'registerMember', {layout: renderRegistrationForm()});
    useTakeOverRegistration(create);

    const renderActionsCell = ({item: member}: TableCellRenderProps<MemberSummaryData>) => {
        const actions = halResource(member);
        const accountAction = actions.link('account');
        const editAction = actions.template('updateMember');
        const permissionsAction = actions.link('permissions');
        const suspendAction = actions.template('suspendMember');
        const resumeAction = actions.template('resumeMember');

        return (
            <div className="flex flex-wrap items-center gap-1" onClick={(e) => e.stopPropagation()}>
                {accountAction && (
                    <RowActionButton
                        icon={Banknote}
                        label={labels.finance.openTransactionDialogAriaLabel}
                        onClick={() => setTransactionDialogAccount(accountAction.link)}
                    />
                )}
                {editAction && (
                    <RowActionButton
                        icon={Pencil}
                        label={labels.buttons.edit}
                        onClick={() => navigateToResource(member, {state: {editing: true}})}
                    />
                )}
                {permissionsAction && (
                    <RowActionButton
                        icon={Shield}
                        label={labels.permissions['MEMBERS:PERMISSIONS'].label}
                        onClick={() => setPermissionsDialog({member, permissionsUrl: permissionsAction.href})}
                    />
                )}
                {suspendAction && (
                    <RowActionButton
                        icon={UserX}
                        label={labels.templates.suspendMember}
                        className="text-danger hover:text-danger"
                        onClick={() => suspension.open(suspendAction, member)}
                    />
                )}
                {resumeAction && (
                    <RowActionButton
                        icon={UserCheck}
                        label={labels.templates.resumeMember}
                        className="text-success hover:text-success"
                        onClick={() => actionDialog.open(resumeAction)}
                    />
                )}
                <SyncStatusIndicator syncLink={member._links?.sync} mode="icon"/>
            </div>
        );
    };

    const renderContactCell = ({item}: TableCellRenderProps<MemberSummaryData>) => {
        const contact = item.displayContact;
        if (!contact) return null;
        return (
            <div className="flex flex-col">
                <div><DisplayContactText contact={contact.email}/></div>
                <div><DisplayContactText contact={contact.phone}/></div>
            </div>
        );
    };

    const renderDataIncompleteCell = ({item: member}: TableCellRenderProps<MemberSummaryData>) => {
        if (!member.dataIncomplete) return null;
        return <Badge variant="warning" size="sm">{labels.membersFilter.incompleteBadge}</Badge>;
    };

    const renderMobileItem = (member: MemberSummaryData): ReactNode => (
        <div className="flex flex-col gap-1">
            <div className="flex flex-wrap items-center justify-between gap-2 text-[15px] font-medium text-text">
                <span>{member.lastName} {member.firstName}</span>
                {hasManageAuthority && renderDataIncompleteCell({item: member, column: 'dataIncomplete', value: member.dataIncomplete})}
            </div>
            <span className="num text-[13px] text-text-muted">{member.registrationNumber}</span>
            <div className="text-[13px] text-text-muted [overflow-wrap:anywhere]">
                {renderContactCell({item: member, column: 'displayContact', value: member.displayContact})}
            </div>
            {renderActionsCell({item: member, column: '_actions', value: undefined})}
        </div>
    );

    if (create.isOpen) {
        return <div className="space-y-6">{create.form()}</div>;
    }

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                title={labels.sections.members}
                meta={<p className="hidden text-sm text-text-muted sm:block">{labels.sections.membersList}</p>}
                actions={
                    <>
                        {hasImportFromOris && (
                            <Button
                                variant="ghost"
                                startIcon={<RefreshCw className="w-4 h-4"/>}
                                data-testid="form-template-button-importFromOris"
                                onClick={startOrisSync}
                            >
                                {labels.templates.importFromOris}
                            </Button>
                        )}
                        {create.action && (
                            <HalFormTemplateButton
                                template={create.action.template}
                                templateName={create.action.name}
                                onClick={() => create.open()}
                            />
                        )}
                    </>
                }
            />
                <MembersFilterBar
                    value={filterValue}
                    onChange={setValues}
                    hasManageAuthority={hasManageAuthority}
                />
                <HalEmbeddedTable<MemberSummaryData> tableId="members"
                                                      defaultOrderBy={"lastName"}
                                                      hideEmptyColumns
                                                      extraParams={extraParams}
                                                      emptyMessage={labels.membersFilter.emptyState}
                                                      onRowClick={navigateToResource}
                                                      renderMobileItem={renderMobileItem}>
                    <TableCell sortable column={"registrationNumber"}>{labels.fields.registrationNumber}</TableCell>
                    <TableCell sortable column={"lastName"}>{labels.fields.lastName}</TableCell>
                    <TableCell sortable column={"firstName"}>{labels.fields.firstName}</TableCell>
                    <TableCell column={"displayContact"} dataRender={renderContactCell}>{labels.fields.contact}</TableCell>
                    {hasManageAuthority && (
                        <TableCell column={"dataIncomplete"} dataRender={renderDataIncompleteCell}>{labels.membersFilter.incompleteBadge}</TableCell>
                    )}
                    <TableCell column={"_actions"} dataRender={renderActionsCell}>{labels.tables.actions}</TableCell>
                </HalEmbeddedTable>

            {permissionsDialog && (
                <MemberPermissionsDialog
                    key={permissionsDialog.permissionsUrl}
                    permissionsUrl={permissionsDialog.permissionsUrl}
                    onClose={() => setPermissionsDialog(null)}
                    memberName={formatPersonName(permissionsDialog.member)}
                    memberRegistrationNumber={permissionsDialog.member.registrationNumber ?? undefined}
                />
            )}

            {actionDialog.dialog}
            {suspension.dialog}
            {transactionDialogAccount && (
                <FinanceTransactionDialog
                    key={transactionDialogAccount.href}
                    accountLink={transactionDialogAccount}
                    onClose={() => setTransactionDialogAccount(null)}
                />
            )}
            {isSyncDialogOpen && (
                <OrisSyncDialog
                    title={labels.dialogTitles.importFromOris}
                    sync={orisSync}
                    onClose={() => setIsSyncDialogOpen(false)}
                >
                    {() => <p className="text-text">{labels.bulkSync.membersCompleted}</p>}
                </OrisSyncDialog>
            )}
        </div>
    );
};

export const MembersPage = (): ReactElement => (
    <HalPageGate>
        {(resourceData) => <MembersPageContent resourceData={resourceData}/>}
    </HalPageGate>
);
