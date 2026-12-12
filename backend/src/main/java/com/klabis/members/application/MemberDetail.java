package com.klabis.members.application;

import com.klabis.members.domain.Member;
import com.klabis.members.domain.MissingDataItem;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * @param guardianGroup  legal guardian group the member belongs to as a minor, if any
 * @param missingData    computed live, taking the current guardians and their contacts into account
 * @param effectiveContact own contact of the member completed by the guardians' contacts
 */
public record MemberDetail(Member member, @Nullable LegalGuardianGroup guardianGroup, Set<MissingDataItem> missingData,
                           EffectiveContact effectiveContact) {
}
