package com.klabis.members.application;

import com.klabis.members.domain.Member;
import org.jspecify.annotations.Nullable;

/**
 * @param effectiveContact only when the query asked for it
 */
public record MemberListItem(Member member, @Nullable EffectiveContact effectiveContact) {
}
