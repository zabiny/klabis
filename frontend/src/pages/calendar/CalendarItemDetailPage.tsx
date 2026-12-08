import type {ReactElement} from 'react';
import {Tags} from 'lucide-react';
import {Button, Card, DetailRow} from '../../components/UI';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {AssignedTagsRow} from '../../components/tags/AssignedTagsRow.tsx';
import {tagsFieldsFactory} from '../../components/tags/tagsFieldsFactory.tsx';
import {halResource} from '../../api/halResource';
import type {GetCalendarItemResource} from '../../api';
import {useHalPageData} from '../../hooks/useHalPageData';
import {formatDate} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';

const CalendarItemDetailContent = ({item}: {item: GetCalendarItemResource}): ReactElement => {
    const {refetch} = useHalPageData<GetCalendarItemResource>();
    const changeTagsDialog = useTemplateDialog({fieldsFactory: tagsFieldsFactory, onSubmitSuccess: () => refetch()});
    const changeTagsAction = halResource(item).template('changeCalendarItemTags');
    const tagsLink = item._links?.tags;

    return (
        <div className="flex flex-col gap-6">
            <div className="flex items-center justify-between gap-4">
                <h1 className="text-3xl font-bold text-text-primary">{item.name}</h1>
                <div className="flex items-center gap-2">
                    {changeTagsAction && (
                        <Button
                            variant="secondary"
                            onClick={() => changeTagsDialog.open(changeTagsAction)}
                            startIcon={<Tags className="w-4 h-4"/>}
                        >
                            {changeTagsAction.label}
                        </Button>
                    )}
                    <HalFormButton name="updateCalendarItem" modal={true} variant="secondary"/>
                    <HalFormButton name="deleteCalendarItem" modal={true} variant="danger"/>
                </div>
            </div>
            <Card>
                <dl>
                    <DetailRow label={labels.fields.eventDate}>
                        {item.startDate === item.endDate
                            ? formatDate(item.startDate)
                            : `${formatDate(item.startDate)} – ${formatDate(item.endDate)}`}
                    </DetailRow>
                    {item.description && (
                        <DetailRow label={labels.fields.description}>{item.description}</DetailRow>
                    )}
                    {tagsLink && <AssignedTagsRow tagsLink={tagsLink}/>}
                </dl>
            </Card>
            {changeTagsDialog.dialog}
        </div>
    );
};

const CalendarItemDetailPage = (): ReactElement => (
    <HalPageGate<GetCalendarItemResource>>
        {(item) => <CalendarItemDetailContent item={item}/>}
    </HalPageGate>
);

export default CalendarItemDetailPage;
