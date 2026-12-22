package com.klabis.membershipfees.application;

import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.events.application.EventTypeManagementPort;
import org.jmolecules.ddd.annotation.Service;

import java.util.List;

@Service
class MembershipFeeTypeOptionsService implements MembershipFeeTypeOptionsPort {

    private final RankingOptionsPort rankingOptionsPort;
    private final EventTypeManagementPort eventTypeManagementPort;

    MembershipFeeTypeOptionsService(RankingOptionsPort rankingOptionsPort, EventTypeManagementPort eventTypeManagementPort) {
        this.rankingOptionsPort = rankingOptionsPort;
        this.eventTypeManagementPort = eventTypeManagementPort;
    }

    @Override
    public List<HalFormsInlineOption> listRankingOptions() {
        return rankingOptionsPort.listRankingOptions();
    }

    @Override
    public List<HalFormsInlineOption> listEventTypeOptions() {
        return eventTypeManagementPort.listAllSorted().stream()
                .map(eventType -> new HalFormsInlineOption(
                        eventType.getId().value().toString(),
                        eventType.getName()))
                .toList();
    }
}
