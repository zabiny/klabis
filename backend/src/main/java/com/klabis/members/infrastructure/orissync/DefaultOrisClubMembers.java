package com.klabis.members.infrastructure.orissync;

import com.klabis.members.application.ClubKeyNotSetException;
import com.klabis.members.application.OrisClubMembers;
import com.klabis.members.application.OrisClubMembership;
import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.ClubMember;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.common.settings.OrisClubKeyAccessor;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.util.List;
import java.util.Map;

/**
 * The only implementation of {@link OrisClubMembers}: reads the key
 * from the shared {@link OrisClubKeyAccessor} itself — never taking it as a parameter —
 * so a caller has no way to obtain it and no way to leak it.
 */
@OrisIntegrationComponent
@SecondaryAdapter
class DefaultOrisClubMembers implements OrisClubMembers {

    private final OrisApiClient orisApiClient;
    private final OrisClubKeyAccessor clubKeyPort;

    DefaultOrisClubMembers(OrisApiClient orisApiClient, OrisClubKeyAccessor clubKeyPort) {
        this.orisApiClient = orisApiClient;
        this.clubKeyPort = clubKeyPort;
    }

    @Override
    public Map<String, ClubMember> listClubMembers() {
        if (!clubKeyPort.isSet()) {
            throw new ClubKeyNotSetException();
        }
        return orisApiClient.getClubUserList(clubKeyPort.currentKey()).payload().orElseGet(Map::of);
    }

    @Override
    public List<OrisClubMembership> listMemberships() {
        return listClubMembers().values().stream()
                .map(clubMember -> new OrisClubMembership(String.valueOf(clubMember.id()),
                        Boolean.TRUE.equals(clubMember.valid())))
                .toList();
    }
}
