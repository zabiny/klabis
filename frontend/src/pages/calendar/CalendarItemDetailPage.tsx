import type {ReactElement} from 'react';
import {Tags} from 'lucide-react';
import {Link, useNavigate} from 'react-router-dom';
import {Button, Card, DetailRow, PageHeader} from '../../components/UI';
import {HalFormButton} from '../../components/HalNavigator2/HalFormButton.tsx';
import {useTemplateDialog} from '../../components/HalNavigator2/useTemplateDialog.tsx';
import {AssignedTagsRow} from '../../components/tags/AssignedTagsRow.tsx';
import type {GetCalendarItemResource} from '../../api';
import {halResource} from '../../api/halResource';
import {toHref} from '../../api/hateoas.ts';
import {toRoutePath} from '../../api/apiPath.ts';
import {formatDate} from '../../utils/dateUtils.ts';
import {labels} from '../../localization';
import {HalPageGate} from '../HalPageGate.tsx';
import {usePageTitle} from '../../hooks/usePageTitle.ts';

const CalendarItemDetailContent = ({item}: {item: GetCalendarItemResource}): ReactElement => {
    usePageTitle(item.name);
    const navigate = useNavigate();
    const tagsLink = item._links?.tags;
    const eventLink = item._links?.event;
    const deleteAction = halResource(item).template('deleteCalendarItem');
    const deleteDialog = useTemplateDialog({
        onSubmitSuccess: () => navigate(`/calendar-items?referenceDate=${item.startDate}`),
    });

    return (
        <div className="flex flex-col gap-6">
            <PageHeader
                title={item.name}
                actions={
                    <>
                        <HalFormButton name="changeCalendarItemTags" modal={true} variant="secondary" icon={<Tags className="w-4 h-4"/>}/>
                        <HalFormButton name="updateCalendarItem" modal={true} variant="secondary"/>
                        {deleteAction && (
                            <Button variant="danger-ghost" onClick={() => deleteDialog.open(deleteAction)}>
                                {labels.templates.deleteCalendarItem}
                            </Button>
                        )}
                    </>
                }
            />
            <Card className="px-5 py-3">
                <dl className="grid grid-cols-1 gap-x-6 sm:grid-cols-2">
                    <DetailRow label={labels.fields.eventDate}>
                        {item.startDate === item.endDate
                            ? formatDate(item.startDate)
                            : `${formatDate(item.startDate)} – ${formatDate(item.endDate)}`}
                    </DetailRow>
                    {eventLink && (
                        <DetailRow label={labels.links.event}>
                            <Link to={toRoutePath(toHref(eventLink))} className="text-link underline">
                                {labels.links.showEvent}
                            </Link>
                        </DetailRow>
                    )}
                    {tagsLink && <AssignedTagsRow tagsLink={tagsLink}/>}
                    {item.description && (
                        <DetailRow label={labels.fields.description} className="sm:col-span-2">{item.description}</DetailRow>
                    )}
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
