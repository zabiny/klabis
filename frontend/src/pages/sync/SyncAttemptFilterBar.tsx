import {type ReactElement} from 'react';
import {getEnumLabel, labels} from '../../localization';
import {FilterCheckbox} from '../../components/UI';
import {SelectField} from '../../components/UI/forms/SelectField';
import {TextField} from '../../components/UI/forms/TextField';
import type {SyncAttemptFilters} from './syncAttemptsQuery.ts';

const ENTITY_TYPES = Object.keys(labels.enums.syncEntityType);
const OUTCOMES = Object.keys(labels.enums.syncOutcome);

interface SyncAttemptFilterBarProps {
    value: SyncAttemptFilters;
    onChange: (next: SyncAttemptFilters) => void;
}

export function SyncAttemptFilterBar({value, onChange}: SyncAttemptFilterBarProps): ReactElement {
    const f = labels.syncOverview.filters;

    return (
        <div className="flex flex-wrap items-end gap-3 rounded-lg border border-border bg-surface p-3">
            <div className="w-full sm:w-48">
                <SelectField compact id="sync-filter-entity-type" label={f.entityType} value={value.entityType}
                             onChange={(e) => onChange({...value, entityType: e.target.value})}
                             options={[{value: '', label: f.all},
                                 ...ENTITY_TYPES.map(t => ({value: t, label: getEnumLabel('syncEntityType', t)}))]}/>
            </div>

            <div className="w-full sm:w-40">
                <SelectField compact id="sync-filter-outcome" label={f.outcome} value={value.outcome}
                             onChange={(e) => onChange({...value, outcome: e.target.value})}
                             options={[{value: '', label: f.all},
                                 ...OUTCOMES.map(o => ({value: o, label: getEnumLabel('syncOutcome', o)}))]}/>
            </div>

            <div className="w-full sm:w-40">
                <TextField compact id="sync-filter-date-from" name="dateFrom" label={f.dateFrom} type="date" value={value.dateFrom}
                           onChange={(e) => onChange({...value, dateFrom: e.target.value})}/>
            </div>

            <div className="w-full sm:w-40">
                <TextField compact id="sync-filter-date-to" name="dateTo" label={f.dateTo} type="date" value={value.dateTo}
                           onChange={(e) => onChange({...value, dateTo: e.target.value})}/>
            </div>

            <div className="flex min-h-control-sm items-center">
                <FilterCheckbox label={f.includeUnchanged} checked={value.includeUnchanged}
                                onChange={(includeUnchanged) => onChange({...value, includeUnchanged})}/>
            </div>
        </div>
    );
}
