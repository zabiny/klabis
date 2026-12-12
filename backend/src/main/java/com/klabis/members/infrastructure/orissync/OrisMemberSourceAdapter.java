package com.klabis.members.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.ClubMember;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.common.settings.OrisClubKeyAccessor;
import com.klabis.members.application.ClubKeyNotSetException;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.members.application.sync.MemberProjection;
import com.klabis.members.application.sync.OrisClubMembership;
import com.klabis.members.application.sync.OrisMemberSource;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.util.List;
import java.util.Map;

/**
 * The only implementation of {@link OrisMemberSource}: reads the key
 * from the shared {@link OrisClubKeyAccessor} itself — never taking it as a parameter —
 * so a caller has no way to obtain it and no way to leak it.
 * <p>
 * {@code oris-client}'s club member listing offers no per-id lookup, so {@link #read} picks the entry out of the
 * full list.
 */
@OrisIntegrationComponent
@SecondaryAdapter
class OrisMemberSourceAdapter implements OrisMemberSource {

    private final OrisApiClient orisApiClient;
    private final OrisClubKeyAccessor clubKeyPort;

    OrisMemberSourceAdapter(OrisApiClient orisApiClient, OrisClubKeyAccessor clubKeyPort) {
        this.orisApiClient = orisApiClient;
        this.clubKeyPort = clubKeyPort;
    }

    @Override
    public List<OrisClubMembership> listMemberships() {
        return listClubMembers().values().stream()
                .map(clubMember -> new OrisClubMembership(String.valueOf(clubMember.id()),
                        Boolean.TRUE.equals(clubMember.valid())))
                .toList();
    }

    @Override
    public MemberProjection read(String externalId) {
        ClubMember clubMember = listClubMembers().values().stream()
                .filter(candidate -> externalId.equals(String.valueOf(candidate.id())))
                .findFirst()
                .orElseThrow(() -> new MemberNotFoundException(externalId));
        return MemberProjectionMapper.fromOrisClubMember(clubMember);
    }

    private Map<String, ClubMember> listClubMembers() {
        if (!clubKeyPort.isSet()) {
            throw new ClubKeyNotSetException();
        }
        return orisApiClient.getClubUserList(clubKeyPort.currentKey()).payload().orElseGet(Map::of);
    }
}
