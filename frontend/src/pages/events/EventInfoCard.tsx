import type {ReactElement} from 'react';
import {Badge, Card, DetailRow} from '../../components/UI';
import {AssignedTagsRow} from '../../components/tags/AssignedTagsRow.tsx';
import {MemberDisplay} from '../../components/members/MemberDisplay.tsx';
import type {GetEventResource} from '../../api';
import {asLinkArray, toHref} from '../../api/hateoas.ts';
import {formatDate} from '../../utils/dateUtils.ts';
import {formatMoney} from '../../utils/money.ts';
import {labels} from '../../localization';

export const EventInfoCard = ({event}: {event: GetEventResource}): ReactElement => {
    const tagsLink = event._links?.tags;

    return (
        <Card className="p-6">
            <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.eventInfo}</h3>
            <dl>
                <DetailRow label={labels.fields.eventDate}>{formatDate(event.eventDate)}</DetailRow>
                {event.location && (
                    <DetailRow label={labels.fields.location}>{event.location}</DetailRow>
                )}
                {event.organizer && (
                    <DetailRow label={labels.fields.organizer}>{event.organizer}</DetailRow>
                )}
                {event.websiteUrl && (
                    <DetailRow label={labels.fields.websiteUrl}>
                        <a
                            href={event.websiteUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="text-primary hover:text-primary-light underline"
                        >
                            {event.websiteUrl}
                        </a>
                    </DetailRow>
                )}
                {event.ranking && (
                    <DetailRow label={labels.fields.ranking}>
                        <span className="inline-flex items-center gap-2">
                            <Badge variant="default" size="sm">{event.ranking.shortName}</Badge>
                            <span>{event.ranking.name}</span>
                        </span>
                    </DetailRow>
                )}
                {event.baseEntryFee && (
                    <DetailRow label={labels.fields.baseEntryFee}>
                        {formatMoney(event.baseEntryFee)}
                    </DetailRow>
                )}
                {event.categories && event.categories.length > 0 && (
                    <DetailRow label={labels.fields.categories}>
                        <div className="flex flex-wrap gap-1.5">
                            {event.categories.map(category => (
                                <Badge key={category.id} variant="info" size="sm">{category.name}</Badge>
                            ))}
                        </div>
                    </DetailRow>
                )}
                {tagsLink && <AssignedTagsRow tagsLink={tagsLink}/>}
                {event._links?.coordinator && (
                    <DetailRow label={labels.fields.coordinators}>
                        <div className="flex flex-col gap-1">
                            {asLinkArray(event._links.coordinator).map((link) => (
                                <span key={toHref(link)}>
                                    <MemberDisplay link={link} linkToDetail/>
                                </span>
                            ))}
                        </div>
                    </DetailRow>
                )}
            </dl>
        </Card>
    );
};

export const EventMemberInfoCard = ({memberInfo}: {memberInfo: string}): ReactElement => (
    <Card className="p-6">
        <h3 className="text-xs uppercase font-semibold text-text-secondary mb-4">{labels.sections.memberInfo}</h3>
        <p className="whitespace-pre-line text-text-primary">{memberInfo}</p>
    </Card>
);
