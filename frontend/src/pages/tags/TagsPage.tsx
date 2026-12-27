import type {ReactElement} from 'react';
import type {components} from '../../api/klabisApi';
import {TableCell} from '../../components/KlabisTable';
import type {TableCellRenderProps} from '../../components/KlabisTable/types.ts';
import {HalEmbeddedTable} from '../../components/HalNavigator2/HalEmbeddedTable.tsx';
import {getEnumLabel, labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type TagItem = components['schemas']['TagResponse'];

const renderSourceCell = ({item}: TableCellRenderProps<TagItem>) =>
    getEnumLabel('tagSourceKind', item.sourceKind);

const renderObjectTypesCell = ({item}: TableCellRenderProps<TagItem>) =>
    item.objectTypes.map(type => getEnumLabel('tagObjectType', type)).join(', ');

const TagsContent = (): ReactElement => {
    usePageTitle(labels.nav.tags);

    return (
        <div className="flex flex-col gap-8">
            <h1 className="text-3xl font-bold text-text-primary">{labels.nav.tags}</h1>
            <HalEmbeddedTable<TagItem> tableId="tags" defaultOrderBy="name">
                <TableCell sortable column="name">{labels.fields.name}</TableCell>
                <TableCell column="sourceKind" dataRender={renderSourceCell}>{labels.fields.tagSource}</TableCell>
                <TableCell column="objectTypes" dataRender={renderObjectTypesCell}>{labels.fields.tagObjectTypes}</TableCell>
            </HalEmbeddedTable>
        </div>
    );
};

export const TagsPage = (): ReactElement => (
    <HalPageGate>
        {() => <TagsContent/>}
    </HalPageGate>
);
