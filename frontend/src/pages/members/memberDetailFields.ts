import type {ReactNode} from 'react';
import type {GetMemberHal, GetMemberResource} from '../../api';

export type MemberDetail = GetMemberResource;

/** Renders an input when the field is being edited and is editable, otherwise the given read-only value. */
export type FieldRenderer = (name: string, readOnlyValue: ReactNode) => ReactNode;

// Rel names are checked against the generated interface, not retyped as string literals —
// a renamed rel in the OpenAPI spec then fails the build here instead of breaking silently
// at runtime. `memberRel` is a typed identity: its argument must be a real key of `_links`.
export type MemberLinks = NonNullable<GetMemberHal['_links']>;
export const memberRel = <K extends keyof MemberLinks>(rel: K): K => rel;

export const val = (value: ReactNode): ReactNode => value || '\u2014';
