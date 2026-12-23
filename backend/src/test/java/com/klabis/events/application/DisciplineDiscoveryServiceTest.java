package com.klabis.events.application;

import com.klabis.events.application.sync.OrisDisciplineSource;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.ExternalReference;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.domain.SyncedEntityReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DisciplineDiscoveryService")
class DisciplineDiscoveryServiceTest {

    @Mock
    private OrisDisciplineSource orisDisciplineSource;

    @Mock
    private SynchronizationPort synchronizationPort;

    @Mock
    private SyncPairingLookup pairingLookup;

    private DisciplineDiscoveryService service;

    @BeforeEach
    void setUp() {
        service = new DisciplineDiscoveryService(orisDisciplineSource, synchronizationPort, pairingLookup);
    }

    @Test
    @DisplayName("enrols only ORIS disciplines not already paired, leaving already-discovered ones untouched")
    void enrolsOnlyUndiscoveredDisciplines() {
        when(orisDisciplineSource.listDisciplineIds()).thenReturn(List.of("1", "2", "3"));
        when(pairingLookup.findByExternalReferences(
                eq(SyncEntityType.DISCIPLINE), eq(ExternalSystem.ORIS), any()))
                .thenReturn(List.of(new SyncedEntityReference(
                        new SyncTarget(SyncEntityType.DISCIPLINE, "existing-discipline-id"),
                        new ExternalReference(ExternalSystem.ORIS, "2"))));

        service.discoverNewDisciplines();

        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.DISCIPLINE, new ExternalReference(ExternalSystem.ORIS, "1"), null);
        verify(synchronizationPort).pullAndEnroll(
                SyncEntityType.DISCIPLINE, new ExternalReference(ExternalSystem.ORIS, "3"), null);
        verify(synchronizationPort, never()).pullAndEnroll(
                eq(SyncEntityType.DISCIPLINE), eq(new ExternalReference(ExternalSystem.ORIS, "2")), any());
        verify(synchronizationPort, times(2)).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("enrols nothing when every ORIS discipline is already paired")
    void enrolsNothingWhenAllDisciplinesAlreadyPaired() {
        when(orisDisciplineSource.listDisciplineIds()).thenReturn(List.of("1"));
        when(pairingLookup.findByExternalReferences(
                eq(SyncEntityType.DISCIPLINE), eq(ExternalSystem.ORIS), any()))
                .thenReturn(List.of(new SyncedEntityReference(
                        new SyncTarget(SyncEntityType.DISCIPLINE, "existing-discipline-id"),
                        new ExternalReference(ExternalSystem.ORIS, "1"))));

        service.discoverNewDisciplines();

        verify(synchronizationPort, never()).pullAndEnroll(any(), any(), any());
    }

    @Test
    @DisplayName("does nothing when ORIS reports no disciplines")
    void doesNothingWhenOrisReportsNoDisciplines() {
        when(orisDisciplineSource.listDisciplineIds()).thenReturn(List.of());

        service.discoverNewDisciplines();

        verify(pairingLookup, never()).findByExternalReferences(any(), any(), any());
        verify(synchronizationPort, never()).pullAndEnroll(any(), any(), any());
    }
}
