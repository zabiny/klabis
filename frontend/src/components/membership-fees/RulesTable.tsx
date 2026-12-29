import type {ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {embeddedItems} from '../../hooks/useHalCollection.ts';
import {useTemplateDialog} from '../HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import type {HalFormsTemplate, ListGroupRulesResource, ListRulesItemResource, ListRulesResource, OptionItem} from '../../api';
import {labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import {Pencil, Plus, X} from 'lucide-react';
import {useEventTypes} from '../../hooks/useEventTypes.ts';
import {Button, ListItem, RowActionButton, SectionCard} from '../UI';
import {KlabisTable, TableCell} from '../KlabisTable';
import {CoParticipationRuleTypeBadge} from './CoParticipationRuleTypeBadge.tsx';

type PaymentRuleItem = NonNullable<NonNullable<RulesCollection['_embedded']>['paymentRuleResponseList']>[number] | ListRulesItemResource;

type RulesCollection = ListRulesResource | ListGroupRulesResource;

const buildRankingLabelLookup = (addRuleTemplate: HalFormsTemplate | null): Map<string, string> => {
    const rankingProperty = addRuleTemplate?.properties.find(p => p.name === 'rankingShortName');
    const options = rankingProperty?.options?.inline ?? [];
    return new Map(
        (options as OptionItem[])
            .filter((o): o is OptionItem & {prompt: string} => typeof o === 'object' && o.prompt !== undefined)
            .map(o => [String(o.value), o.prompt])
    );
};

export const RulesTable = (): ReactElement => {
    const {resourceData} = useHalPageData<RulesCollection>();
    const {getById: getEventTypeById} = useEventTypes();

    const rules = embeddedItems<PaymentRuleItem>(resourceData ?? undefined);
    const addRuleAction = halResource(resourceData).template('addRule');
    const addRuleTemplate = (addRuleAction?.template ?? null) as HalFormsTemplate | null;
    const rankingLabelLookup = buildRankingLabelLookup(addRuleTemplate);
    const getRankingLabel = (code: string): string => rankingLabelLookup.get(code) ?? code;
    const addRuleDialog = useTemplateDialog({navigateOnSuccess: false});
    const editRuleDialog = useTemplateDialog({navigateOnSuccess: false});
    const removeRuleDialog = useTemplateDialog({navigateOnSuccess: false});

    const rows = rules.map((rule) => ({...rule, id: `${rule.eventTypeId}-${rule.rankingShortName}`}));
    const hasRowActions = rules.some((rule) => {
        const actions = halResource(rule);
        return actions.template('editRule') || actions.template('removeRule');
    });

    const eventTypeName = (rule: PaymentRuleItem) => getEventTypeById(rule.eventTypeId)?.name ?? rule.eventTypeId;

    const renderValue = (rule: PaymentRuleItem): ReactElement => (
        <span className="num whitespace-nowrap">
            {rule.ruleType === 'PERCENTAGE' ? `${rule.percentage} %` : formatMoney(rule.fixedAmount)}
        </span>
    );

    const renderActions = (rule: PaymentRuleItem): ReactElement => {
        const actions = halResource(rule);
        const editAction = actions.template('editRule');
        const removeAction = actions.template('removeRule');
        return (
            <div className="flex items-center justify-end gap-1">
                {editAction && (
                    <RowActionButton
                        icon={Pencil}
                        label={labels.templates.editRule}
                        onClick={() => editRuleDialog.open(editAction)}
                    />
                )}
                {removeAction && (
                    <RowActionButton
                        icon={X}
                        label={labels.templates.removeRule}
                        className="text-danger hover:text-danger"
                        onClick={() => removeRuleDialog.open(removeAction)}
                    />
                )}
            </div>
        );
    };

    return (
        <SectionCard caption flush title={labels.sections.coParticipationRules}>
            <p className="px-5 pb-3 pt-1 text-[13px] text-text-muted">{labels.membershipFees.rulesSubtitle}</p>

            <KlabisTable<PaymentRuleItem>
                data={rows}
                emptyMessage={labels.membershipFees.noRules}
                renderMobileItem={(rule) => (
                    <ListItem
                        title={`${eventTypeName(rule)} · ${getRankingLabel(rule.rankingShortName ?? '')}`}
                        meta={rule.ruleType && <CoParticipationRuleTypeBadge ruleType={rule.ruleType}/>}
                        trailing={<>{renderValue(rule)}{hasRowActions && renderActions(rule)}</>}
                    />
                )}
            >
                <TableCell<PaymentRuleItem> column="eventTypeId" dataRender={({item}) => eventTypeName(item)}>
                    {labels.fields.raceTypeId}
                </TableCell>
                <TableCell<PaymentRuleItem>
                    column="rankingShortName"
                    dataRender={({item}) => getRankingLabel(item.rankingShortName ?? '')}
                >
                    {labels.fields.ranking}
                </TableCell>
                <TableCell<PaymentRuleItem>
                    column="ruleType"
                    dataRender={({item}) => item.ruleType && <CoParticipationRuleTypeBadge ruleType={item.ruleType}/>}
                >
                    {labels.fields.ruleType}
                </TableCell>
                <TableCell<PaymentRuleItem> column="value" dataRender={({item}) => renderValue(item)}>
                    {labels.tables.value}
                </TableCell>
                {hasRowActions && (
                    <TableCell<PaymentRuleItem> column="_actions" dataRender={({item}) => renderActions(item)}>
                        {''}
                    </TableCell>
                )}
            </KlabisTable>

            {addRuleAction && (
                <div className="border-t border-border p-2">
                    <Button
                        variant="ghost"
                        fullWidth
                        onClick={() => addRuleDialog.open(addRuleAction, {
                            title: (template) => template.title ?? labels.templates.addRule,
                        })}
                        startIcon={<Plus className="w-4 h-4"/>}
                    >
                        {labels.membershipFees.addRuleMore}
                    </Button>
                </div>
            )}
            {addRuleDialog.dialog}
            {editRuleDialog.dialog}
            {removeRuleDialog.dialog}
        </SectionCard>
    );
};
