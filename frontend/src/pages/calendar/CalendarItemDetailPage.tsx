import type {ReactElement} from 'react';
import {Tags} from 'lucide-react';
import {useNavigate} from 'react-router-dom';
import {Button, Card, DetailRow} from '../../components/UI';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {AssignedTagsRow} from '../../components/tags/AssignedTagsRow.tsx';
import type {GetCalendarItemResource} from '../../api';
import {halResource} from '../../api/halResource';
import {formatDate} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

const CalendarItemDetailContent = ({item}: {item: GetCalendarItemResource}): ReactElement => {
    usePageTitle(item.name);
    const navigate = useNavigate();
    const tagsLink = item._links?.tags;
    const deleteAction = halResource(item).template('deleteCalendarItem');
    const deleteDialog = useTemplateDialog({
        onSubmitSuccess: () => navigate(`/calendar-items?referenceDate=${item.startDate}`),
    });

    return (
        <div className="flex flex-col gap-6">
            <div className="flex items-center justify-between gap-4">
                <h1 className="text-3xl font-bold text-text-primary">{item.name}</h1>
                <div className="flex items-center gap-2">
                    <HalFormButton name="changeCalendarItemTags" modal={true} variant="secondary" icon={<Tags className="w-4 h-4"/>}/>
                    <HalFormButton name="updateCalendarItem" modal={true} variant="secondary"/>
                    {deleteAction && (
                        <Button variant="danger" onClick={() => deleteDialog.open(deleteAction)}>
                            {labels.templates.deleteCalendarItem}
                        </Button>
                    )}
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
            {deleteDialog.dialog}
        </div>
    );
};

const CalendarItemDetailPage = (): ReactElement => (
    <HalPageGate<GetCalendarItemResource>>
        {(item) => <CalendarItemDetailContent item={item}/>}
    </HalPageGate>
);

export default CalendarItemDetailPage;
