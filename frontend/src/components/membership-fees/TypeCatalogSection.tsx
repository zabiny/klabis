import {type ReactElement} from 'react';
import {ArrowRight, Plus} from 'lucide-react';
import {Link} from 'react-router-dom';
import {toRoutePath} from '../../api/apiPath';
import {toHref} from '../../api/hateoas.ts';
import type {HalResponse} from '../../api';
import {useHalPageData} from '../../hooks/useHalPageData.ts';
import {HalEmbeddedTable} from '../HalNavigator2/HalEmbeddedTable.tsx';
import {HalFormButton} from '../HalNavigator2/HalFormButton.tsx';
import {TableCell} from '../KlabisTable';
import type {components} from '../../api/klabisApi';
import {labels} from '../../localization';
import {formatMoney} from '../../utils/money.ts';
import {ListItem, SectionCard} from '../UI';

type FeeTypeSummary = components['schemas']['EntityModelMembershipFeeTypeSummaryResponse'] & {_links?: HalResponse['_links']};

export const TypeCatalogSection = (): ReactElement => {
    const {navigateToResource} = useHalPageData();

    return (
        <SectionCard
            flush
            title={labels.sections.membershipFeeTypesList}
            actions={<HalFormButton name="createFeeType" modal={true} icon={<Plus size={16}/>}/>}
        >
            <HalEmbeddedTable<FeeTypeSummary>
                tableId="membership-fee-types"
                defaultOrderBy="name"
                onRowClick={navigateToResource}
                emptyMessage={labels.membershipFees.noFeeTypes}
                renderMobileItem={(feeType) => (
                    <ListItem
                        title={feeType.name}
                        meta={<span className="num">{labels.fields.yearlyFee} {formatMoney(feeType.yearlyFee)}</span>}
                        chevron
                    />
                )}
            >
                <TableCell<FeeTypeSummary>
                    sortable
                    column="name"
                    dataRender={({item}) => <span className="font-medium text-text">{item.name}</span>}
                >
                    {labels.fields.name}
                </TableCell>
                <TableCell<FeeTypeSummary>
                    sortable
                    column="yearlyFee"
                    dataRender={({item}) => <span className="num whitespace-nowrap">{formatMoney(item.yearlyFee)}</span>}
                >
                    {labels.fields.yearlyFee}
                </TableCell>
                <TableCell<FeeTypeSummary>
                    column="_links"
                    dataRender={({item}) => item._links?.self && (
                        <Link
                            to={toRoutePath(toHref(item._links.self))}
                            onClick={(e) => e.stopPropagation()}
                            className="ml-auto flex h-control-sm w-control-sm items-center justify-center rounded-md text-text-muted hover:bg-surface-hover hover:text-text"
                            aria-label={labels.membershipFees.openDetail}
                        >
                            <ArrowRight size={16}/>
                        </Link>
                    )}
                >
                    {''}
                </TableCell>
            </HalEmbeddedTable>
        </SectionCard>
    );
};
