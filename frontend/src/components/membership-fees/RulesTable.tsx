import type {ReactElement} from 'react';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {embeddedItems} from '../../hooks/useHalCollection.ts';
import {useTemplateDialog} from '../HalNavigator2/useTemplateDialog.tsx';
import {halResource} from '../../api/halResource';
import type {HalFormsTemplate, ListGroupRulesResource, ListRulesItemResource, ListRulesResource, OptionItem} from '../../api';
import {labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import {Pencil, Plus, X} from 'lucide-react';
import {useEventTypes, type EventTypeCatalogItem} from '../../hooks/useEventTypes.ts';
import {CoParticipationRuleTypeBadge} from './CoParticipationRuleTypeBadge.tsx';

type PaymentRuleItem = NonNullable<NonNullable<RulesCollection['_embedded']>['paymentRuleResponseList']>[number] | ListRulesItemResource;

type RulesCollection = ListRulesResource | ListGroupRulesResource;

const RuleRow = ({rule, getRankingLabel, getEventTypeById, onEdit, onRemove}: {
    rule: PaymentRuleItem;
    getRankingLabel: (code: string) => string;
    getEventTypeById: (id: string | null | undefined) => EventTypeCatalogItem | undefined;
    onEdit?: () => void;
    onRemove?: () => void;
}): ReactElement => {
    return (
        <tr className="border-t border-border-subtle" style={{height: '52px'}}>
            <td className="px-5 text-text-primary">{getEventTypeById(rule.eventTypeId)?.name ?? rule.eventTypeId}</td>
            <td className="px-5 text-text-primary">{getRankingLabel(rule.rankingShortName ?? '')}</td>
            <td className="px-5">
                {rule.ruleType && <CoParticipationRuleTypeBadge ruleType={rule.ruleType}/>}
            </td>
            <td className="px-5 text-text-primary">
                {rule.ruleType === 'PERCENTAGE'
                    ? `${rule.percentage} %`
                    : <span className="whitespace-nowrap">{formatMoney(rule.fixedAmount)}</span>}
            </td>
            <td className="px-3">
                <div className="flex items-center gap-1">
                    {onEdit && (
                        <button
                            type="button"
                            aria-label={labels.templates.editRule}
                            onClick={onEdit}
                            className="w-8 h-8 flex items-center justify-center rounded-md text-text-secondary bg-bg-subtle hover:bg-primary-subtle transition-colors"
                        >
                            <Pencil className="w-4 h-4"/>
                        </button>
                    )}
                    {onRemove && (
                        <button
                            type="button"
                            aria-label={labels.templates.removeRule}
                            onClick={onRemove}
                            className="w-8 h-8 flex items-center justify-center rounded-md text-error bg-error-bg hover:bg-error-bg-hover hover:ring-1 hover:ring-error transition-colors"
                        >
                            <X className="w-4 h-4"/>
                        </button>
                    )}
                </div>
            </td>
        </tr>
    );
};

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

    return (
        <div className="bg-surface rounded-xl border border-border-subtle overflow-hidden">
            <div className="px-6 py-4">
                <h2 className="text-base font-bold text-text-primary">{labels.sections.coParticipationRules}</h2>
                <p className="text-[13px] text-text-secondary mt-0.5">{labels.membershipFees.rulesSubtitle}</p>
            </div>
            <hr className="border-border-subtle"/>

            <table className="w-full text-sm">
                <thead>
                    <tr className="bg-bg-subtle" style={{height: '44px'}}>
                        <th className="px-5 text-left font-semibold text-text-secondary text-xs">{labels.fields.raceTypeId}</th>
                        <th className="px-5 text-left font-semibold text-text-secondary text-xs w-[100px]">{labels.fields.ranking}</th>
                        <th className="px-5 text-left font-semibold text-text-secondary text-xs w-[160px]">{labels.fields.ruleType}</th>
                        <th className="px-5 text-left font-semibold text-text-secondary text-xs w-[100px]">{labels.tables.value}</th>
                        <th className="px-5 w-[40px]"/>
                    </tr>
                </thead>
                <tbody>
                    {rules.length === 0 ? (
                        <tr>
                            <td colSpan={5} className="px-5 py-8 text-center text-sm text-text-secondary">
                                {labels.membershipFees.noRules}
                            </td>
                        </tr>
                    ) : (
                        rules.map((rule) => {
                            const ruleActions = halResource(rule);
                            const editAction = ruleActions.template('editRule');
                            const removeAction = ruleActions.template('removeRule');
                            return (
                                <RuleRow
                                    key={`${rule.eventTypeId}-${rule.rankingShortName}`}
                                    rule={rule}
                                    getRankingLabel={getRankingLabel}
                                    getEventTypeById={getEventTypeById}
                                    onEdit={editAction ? () => editRuleDialog.open(editAction) : undefined}
                                    onRemove={removeAction ? () => removeRuleDialog.open(removeAction) : undefined}
                                />
                            );
                        })
                    )}
                </tbody>
            </table>

            {addRuleAction && (
                <>
                    <div className="border-t border-border-subtle"/>
                    <button
                        type="button"
                        onClick={() => addRuleDialog.open(addRuleAction, {
                            title: (template) => template.title ?? labels.templates.addRule,
                        })}
                        className="w-full flex items-center gap-2 px-5 bg-bg-subtle hover:bg-primary-subtle hover:text-primary-hover transition-colors text-primary font-bold text-sm"
                        style={{height: '48px'}}
                    >
                        <Plus className="w-4 h-4 text-primary"/>
                        {labels.membershipFees.addRuleMore}
                    </button>
                </>
            )}
            {addRuleDialog.dialog}
            {editRuleDialog.dialog}
            {removeRuleDialog.dialog}
        </div>
    );
};
