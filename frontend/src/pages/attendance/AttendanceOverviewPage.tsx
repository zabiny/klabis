import {type ReactElement, useState} from 'react';
import {Download} from 'lucide-react';
import {Button, Card, FilterSelect, ListItem, PageHeader} from '../../components/UI';
import {KlabisTable, TableCell} from '../../components/KlabisTable';
import {HalPageGate} from '../HalPageGate.tsx';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {useNow} from '../../hooks/useNow.ts';
import {useTableSort} from '../../hooks/useTableSort.ts';
import {useCsvDownload} from '../../hooks/useCsvDownload.ts';
import {expandHref, selfHref, toHref} from '../../api/hateoas.ts';
import type {GetAttendanceOverviewResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {labels} from '../../localization';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

type Row = components['schemas']['EntityModelAttendanceOverviewRowDto'];
type Option = {value: string; prompt: string};

const YEARS_BACK = 10;
const ALL = '';

const useOptions = (href: string | undefined): Option[] =>
    useAuthorizedQuery<Option[]>(href, {staleTime: 5 * 60 * 1000}).data ?? [];

const withoutQuery = (href: string): string => href.replace(/[?{].*$/, '');

const AttendanceOverviewContent = ({resourceData}: {resourceData: GetAttendanceOverviewResource}): ReactElement => {
    usePageTitle(labels.nav.attendanceOverview);
    const currentYear = useNow().getFullYear();
    const years = Array.from({length: YEARS_BACK + 1}, (_, i) => currentYear - i);
    const [year, setYear] = useState(String(currentYear));
    const [eventTypeId, setEventTypeId] = useState(ALL);
    const [trainingGroupId, setTrainingGroupId] = useState(ALL);
    const {sort, setSort, reset} = useTableSort('attendance-overview', {by: 'lastName', direction: 'asc'});
    const {download, isDownloading} = useCsvDownload();

    const links = resourceData._links;
    const eventTypeOptions = useOptions(links?.eventTypeOptions && toHref(links.eventTypeOptions));
    const trainingGroupOptions = useOptions(links?.trainingGroupOptions && toHref(links.trainingGroupOptions));

    const url = expandHref(withoutQuery(selfHref(resourceData) ?? ''), {
        year,
        eventTypeId,
        trainingGroupId,
        sort: `${sort.by},${sort.direction}`,
    });
    const {items, error} = useHalCollection<Row>(url);

    return (
        <div className="flex flex-col gap-4">
            <PageHeader
                title={labels.nav.attendanceOverview}
                actions={(
                    <Button
                        variant="secondary"
                        onClick={() => download(url, `prehled-ucasti-${year}.csv`)}
                        disabled={isDownloading}
                        startIcon={<Download className="w-4 h-4"/>}
                    >
                        {labels.buttons.downloadCsv}
                    </Button>
                )}
            />

            <Card className="flex flex-wrap gap-4 p-3">
                <FilterSelect id="attendance-year" label={labels.attendanceOverview.year} value={year} onChange={setYear}>
                    {years.map((y) => <option key={y} value={y}>{y}</option>)}
                </FilterSelect>
                <FilterSelect id="attendance-event-type" label={labels.attendanceOverview.eventType}
                              value={eventTypeId} onChange={setEventTypeId}>
                    <option value={ALL}>{labels.attendanceOverview.allEventTypes}</option>
                    {eventTypeOptions.map((o) => <option key={o.value} value={o.value}>{o.prompt}</option>)}
                </FilterSelect>
                <FilterSelect id="attendance-training-group" label={labels.attendanceOverview.trainingGroup}
                              value={trainingGroupId} onChange={setTrainingGroupId}>
                    <option value={ALL}>{labels.attendanceOverview.allTrainingGroups}</option>
                    {trainingGroupOptions.map((o) => <option key={o.value} value={o.value}>{o.prompt}</option>)}
                </FilterSelect>
            </Card>

            <KlabisTable<Row>
                data={items}
                error={error}
                currentSort={sort}
                onSortChange={(by, direction) => setSort({by, direction})}
                onSortReset={reset}
                renderMobileItem={(row) => (
                    <ListItem
                        title={`${row.lastName} ${row.firstName}`}
                        meta={<>
                            <div className="num">{row.registrationNumber}</div>
                            <div className="num">
                                {labels.attendanceOverview.attended}: {row.attended} · {labels.attendanceOverview.excused}: {row.excused} · {labels.attendanceOverview.absent}: {row.absent}
                            </div>
                        </>}
                    />
                )}
            >
                <TableCell sortable column="lastName">{labels.fields.lastName}</TableCell>
                <TableCell sortable column="firstName">{labels.fields.firstName}</TableCell>
                <TableCell sortable column="registrationNumber">{labels.fields.registrationNumber}</TableCell>
                <TableCell sortable column="attended">{labels.attendanceOverview.attended}</TableCell>
                <TableCell sortable column="excused">{labels.attendanceOverview.excused}</TableCell>
                <TableCell sortable column="absent">{labels.attendanceOverview.absent}</TableCell>
            </KlabisTable>
        </div>
    );
};

export const AttendanceOverviewPage = (): ReactElement => (
    <HalPageGate<GetAttendanceOverviewResource>>
        {(resourceData) => <AttendanceOverviewContent resourceData={resourceData}/>}
    </HalPageGate>
);
