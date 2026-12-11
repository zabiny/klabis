import {type ReactElement, useState} from 'react';
import {Download} from 'lucide-react';
import {Button, FilterSelect} from '../../components/UI';
import {KlabisTable, TableCell} from '../../components/KlabisTable';
import {HalPageGate} from '../HalPageGate.tsx';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {useHalCollection} from '../../hooks/useHalCollection.ts';
import {useTableSort} from '../../hooks/useTableSort.ts';
import {useToast} from '../../contexts/toastContext.ts';
import {downloadCsv} from '../../api/downloadCsv.ts';
import {parseHalHref, serializeHalHref, toHref} from '../../api/hateoas.ts';
import type {GetAttendanceOverviewResource} from '../../api';
import type {components} from '../../api/klabisApi';
import {labels} from '../../localization';
import {describeError} from '../../localization/describeError.ts';

type Row = components['schemas']['EntityModelAttendanceOverviewRowDto'];
type Option = {value: string; prompt: string};

const YEARS_BACK = 10;
const ALL = '';

const useOptions = (href: string | undefined): Option[] =>
    useAuthorizedQuery<Option[]>(href, {staleTime: 5 * 60 * 1000}).data ?? [];

const buildUrl = (baseHref: string, params: Record<string, string>): string => {
    const url = parseHalHref(baseHref);
    url.search = '';
    Object.entries(params).forEach(([key, value]) => {
        if (value) url.searchParams.set(key, value);
    });
    return serializeHalHref(url);
};

const AttendanceOverviewContent = ({resourceData}: {resourceData: GetAttendanceOverviewResource}): ReactElement => {
    const currentYear = new Date().getFullYear();
    const [year, setYear] = useState(String(currentYear));
    const [eventTypeId, setEventTypeId] = useState(ALL);
    const [trainingGroupId, setTrainingGroupId] = useState(ALL);
    const [isDownloading, setIsDownloading] = useState(false);
    const {sort, setSort, reset} = useTableSort('attendance-overview', {by: 'lastName', direction: 'asc'});
    const {addToast} = useToast();

    const selfLink = resourceData._links?.self;
    const baseHref = selfLink ? toHref(selfLink) : '/api/attendance-overview';
    const eventTypeOptions = useOptions(resourceData._links?.eventTypeOptions && toHref(resourceData._links.eventTypeOptions));
    const trainingGroupOptions = useOptions(resourceData._links?.trainingGroupOptions && toHref(resourceData._links.trainingGroupOptions));

    const url = buildUrl(baseHref, {
        year,
        eventTypeId,
        trainingGroupId,
        sort: `${sort.by},${sort.direction}`,
    });
    const {items, error} = useHalCollection<Row>(url);

    const handleDownload = async () => {
        setIsDownloading(true);
        try {
            await downloadCsv(url, `prehled-ucasti-${year}.csv`);
        } catch (e) {
            addToast(describeError(e), 'error');
        } finally {
            setIsDownloading(false);
        }
    };

    const years = Array.from({length: YEARS_BACK + 1}, (_, i) => currentYear - i);

    return (
        <div className="flex flex-col gap-6">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                <h1 className="text-[28px] font-bold text-text-primary">{labels.nav.attendanceOverview}</h1>
                <Button
                    variant="secondary"
                    onClick={handleDownload}
                    disabled={isDownloading}
                    startIcon={<Download className="w-4 h-4"/>}
                >
                    {labels.buttons.downloadCsv}
                </Button>
            </div>

            <div className="flex flex-wrap gap-4">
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
            </div>

            <KlabisTable<Row>
                data={items}
                error={error}
                currentSort={sort}
                defaultOrderBy="lastName"
                defaultOrderDirection="asc"
                onSortChange={(by, direction) => setSort({by, direction})}
                onSortReset={reset}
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
