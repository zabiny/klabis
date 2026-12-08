import type {ReactElement} from 'react';
import {Badge, DetailRow} from '../UI';
import {useAuthorizedQuery} from '../../hooks/useAuthorizedFetch.ts';
import {asLinkArray, toHref} from '../../api/hateoas.ts';
import type {components} from '../../api/klabisApi';
import type {Link} from '../../api';
import {labels} from '../../localization';

type AssignedTag = components['schemas']['AssignedTagResponse'];

interface AssignedTagsRowProps {
    tagsLink: Link | Link[];
}

export const AssignedTagsRow = ({tagsLink}: AssignedTagsRowProps): ReactElement | null => {
    const href = toHref(asLinkArray(tagsLink)[0]);
    const {data: tags} = useAuthorizedQuery<AssignedTag[]>(href);

    if (!tags || tags.length === 0) return null;

    return (
        <DetailRow label={labels.fields.tags}>
            <div className="flex flex-wrap gap-1.5">
                {tags.map(tag => (
                    <Badge key={tag.id} variant="info" size="sm">{tag.name}</Badge>
                ))}
            </div>
        </DetailRow>
    );
};
