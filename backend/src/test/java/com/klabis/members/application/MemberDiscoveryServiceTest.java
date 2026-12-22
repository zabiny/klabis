package com.klabis.members.application;

import com.klabis.members.application.sync.OrisClubMembership;
import com.klabis.members.application.sync.OrisMemberSource;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberDiscoveryService")
class MemberDiscoveryServiceTest {

    @Mock
    private OrisMemberSource orisMemberSource;

    @Mock
    private SynchronizationPort synchronizationPort;

    @Mock
    private SyncPairingLookup pairingLookup;

    private MemberDiscoveryService service;

    @BeforeEach
    void setUp() {
        service = new MemberDiscoveryService(orisMemberSource, synchronizationPort, pairingLookup);
    }

    @Test
    @DisplayName("enrols only ORIS members not already paired, leaving already-discovered ones untouched")
    void enrolsOnlyUndiscoveredMembers() {
        stubOrisMembers(membership(1, true), membership(2, true), membership(3, true));
        when(pairingLookup.findByExternalReferences(
                eq(SyncEntityType.MEMBER), eq(ExternalSystem.ORIS), any()))
                .thenReturn(List.of(new SyncedEntityReference(
                        new SyncTarget(SyncEntityType.MEMBER, "existing-member-id"),
                        new ExternalReference(ExternalSystem.ORIS, "2"))));

        service.discoverNewMembers();

        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.MEMBER, new ExternalReference(ExternalSystem.ORIS, "1"), null);
        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.MEMBER, new ExternalReference(ExternalSystem.ORIS, "3"), null);
        verify(synchronizationPort, never()).pullAndEnroll(
                eq(SyncEntityType.MEMBER), eq(new ExternalReference(ExternalSystem.ORIS, "2")), any());
        verify(synchronizationPort, times(2)).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("enrols nothing when every ORIS member is already paired")
    void enrolsNothingWhenAllMembersAlreadyPaired() {
        stubOrisMembers(membership(1, true));
        when(pairingLookup.findByExternalReferences(
                eq(SyncEntityType.MEMBER), eq(ExternalSystem.ORIS), any()))
                .thenReturn(List.of(new SyncedEntityReference(
                        new SyncTarget(SyncEntityType.MEMBER, "existing-member-id"),
                        new ExternalReference(ExternalSystem.ORIS, "1"))));

        service.discoverNewMembers();

        verify(synchronizationPort, never()).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("does nothing when ORIS reports no club members")
    void doesNothingWhenOrisReportsNoMembers() {
        stubOrisMembers();

        service.discoverNewMembers();

        verify(pairingLookup, never()).findByExternalReferences(any(), any(), any());
        verify(synchronizationPort, never()).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("never enrols a new member whose ORIS club membership has lapsed")
    void skipsNewMemberWithLapsedMembership() {
        stubOrisMembers(membership(1, false), membership(2, true));
        when(pairingLookup.findByExternalReferences(
                eq(SyncEntityType.MEMBER), eq(ExternalSystem.ORIS), any()))
                .thenReturn(List.of());

        service.discoverNewMembers();

        verify(synchronizationPort, never()).pullAndEnroll(
                eq(SyncEntityType.MEMBER), eq(new ExternalReference(ExternalSystem.ORIS, "1")), any());
        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.MEMBER, new ExternalReference(ExternalSystem.ORIS, "2"), null);
    }

    @Test
    @DisplayName("never checks pairing for a lapsed member — the validity filter runs before pairing is even considered")
    void neverChecksPairingForALapsedMember() {
        stubOrisMembers(membership(1, false));

        service.discoverNewMembers();

        verify(pairingLookup, never()).findByExternalReferences(any(), any(), any());
        verify(synchronizationPort, never()).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("does nothing and makes no ORIS call when no club key is held")
    void doesNothingWhenNoClubKeyHeld() {
        when(orisMemberSource.listMemberships()).thenThrow(new ClubKeyNotSetException());

        service.discoverNewMembers();

        verify(pairingLookup, never()).findByExternalReferences(any(), any(), any());
        verify(synchronizationPort, never()).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("one member's enrolment failure does not stop the rest of the run")
    void oneMemberFailureDoesNotStopTheRest() {
        stubOrisMembers(membership(1, true), membership(2, true));
        when(pairingLookup.findByExternalReferences(
                eq(SyncEntityType.MEMBER), eq(ExternalSystem.ORIS), any()))
                .thenReturn(List.of());
        when(synchronizationPort.pullAndEnroll(
                eq(SyncEntityType.MEMBER), eq(new ExternalReference(ExternalSystem.ORIS, "1")), any()))
                .thenThrow(new RuntimeException("boom"));

        service.discoverNewMembers();

        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.MEMBER, new ExternalReference(ExternalSystem.ORIS, "1"), null);
        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.MEMBER, new ExternalReference(ExternalSystem.ORIS, "2"), null);
    }

    private static OrisClubMembership membership(int id, boolean valid) {
        return new OrisClubMembership(String.valueOf(id), valid);
    }

    private void stubOrisMembers(OrisClubMembership... memberships) {
        when(orisMemberSource.listMemberships()).thenReturn(List.of(memberships));
    }
}
