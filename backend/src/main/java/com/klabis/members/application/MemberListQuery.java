package com.klabis.members.application;

import com.klabis.members.domain.MemberFilter;
import org.jspecify.annotations.Nullable;

/**
 * What the caller asked for in the member list; the service narrows it to what the viewer may see.
 *
 * @param status         requested status, {@code null} means active members
 * @param text           fulltext query
 * @param incomplete     only members with incomplete data (honoured for members managers only)
 * @param includeContact resolve the effective contact of every listed member
 */
public record MemberListQuery(MemberFilter.@Nullable StatusFilter status, @Nullable String text, boolean incomplete,
                              boolean includeContact) {
}
