import type {ReactElement} from "react";
import type {ListPresetsItemResource} from "../../api";
import {TableCell} from "../../components/KlabisTable";
import {HalEmbeddedTable} from "../../components/HalNavigator2/HalEmbeddedTable.tsx";
import {HalFormButton} from "../../components/HalNavigator2/HalFormButton.tsx";
import {useTemplateDialog} from "../../components/HalNavigator2/useTemplateDialog.tsx";
import {halResource} from "../../api/halResource";
import {useEventSettingsTabs} from "../../hooks/useRootNavigation.ts";
import ForbiddenPage from "../ForbiddenPage.tsx";
import {labels} from "../../localization";
import {useHalPageData} from "../../hooks/useHalPageData.ts";
import {usePageTitle} from "../../hooks/usePageTitle.ts";
import {Badge, ListItem, RowActionButton, SectionCard} from "../../components/UI";
import {Pencil, Trash2} from "lucide-react";
import type {TableCellRenderProps} from "../../components/KlabisTable/types.ts";

type CategoryPresetListItem = ListPresetsItemResource;

export const CategoryPresetsPage = (): ReactElement | null => {
    const {data: rootItems} = useEventSettingsTabs();

    if (!rootItems) {
        return null;
    }

    if (!rootItems.some(item => item.rel === 'category-presets')) {
        return <ForbiddenPage/>;
    }

    return <CategoryPresetsContent/>;
};

const CategoryPresetsContent = (): ReactElement => {
    const {resourceData} = useHalPageData();
    usePageTitle(resourceData ? labels.nav['category-presets'] : undefined);
    const actionDialog = useTemplateDialog({
        size: 'md',
        title: (template, name) => template.title ?? labels.templates[name as keyof typeof labels.templates],
    });

    const renderActions = (preset: CategoryPresetListItem) => {
        const actions = halResource(preset);
        const editAction = actions.template('updateCategoryPreset');
        const deleteAction = actions.template('deleteCategoryPreset');

        return (
            <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                {editAction && (
                    <RowActionButton
                        icon={Pencil}
                        label={labels.buttons.edit}
                        onClick={() => actionDialog.open(editAction)}
                    />
                )}
                {deleteAction && (
                    <RowActionButton
                        icon={Trash2}
                        label={labels.templates.deleteCategoryPreset}
                        onClick={() => actionDialog.open(deleteAction)}
                    />
                )}
            </div>
        );
    };

    const renderCategories = (categories: string[] | undefined) => {
        if (!categories || categories.length === 0) return null;
        return (
            <div className="flex flex-wrap gap-1">
                {categories.map((category) => (
                    <Badge key={category} variant="info" size="sm">{category}</Badge>
                ))}
            </div>
        );
    };

    return (
        <div className="flex flex-col gap-4">
            <SectionCard
                title={labels.sections.presetsListHeading}
                flush
                actions={<HalFormButton name="createCategoryPreset" modal={true} label={labels.templates.createCategoryPreset} navigateOnSuccess={false}/>}
            >
                <HalEmbeddedTable<CategoryPresetListItem>
                    tableId="category-presets"
                    defaultOrderBy={"name"}
                    renderMobileItem={(preset) => (
                        <ListItem
                            title={preset.name}
                            meta={renderCategories(preset.categories)}
                            trailing={renderActions(preset)}
                        />
                    )}
                >
                    <TableCell sortable column={"name"}>{labels.fields.name}</TableCell>
                    <TableCell column={"categories"}
                               dataRender={({value}) => renderCategories(value as string[] | undefined)}>{labels.fields.categories}</TableCell>
                    <TableCell column={"_actions"} dataRender={({item}: TableCellRenderProps<CategoryPresetListItem>) => renderActions(item)}>{labels.tables.actions}</TableCell>
                </HalEmbeddedTable>
            </SectionCard>

            {actionDialog.dialog}
        </div>
    );
};
