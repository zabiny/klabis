package com.klabis.membershipfees.application.bootstrap;

import com.klabis.common.bootstrap.BootstrapDataInitializer;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.events.domain.EventType;
import com.klabis.events.application.bootstrap.EventTypeDataBootstrap;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.application.MembershipFeeTypeManagementPort;
import com.klabis.membershipfees.application.MoneyInput;
import com.klabis.membershipfees.application.PaymentRuleInput;
import com.klabis.membershipfees.application.PaymentRuleValueInput;
import com.klabis.membershipfees.domain.EventTypeReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@Profile("example-data & !oris")
@Order(5)
public class MembershipFeeTypesDataBootstrap implements BootstrapDataInitializer {

    private static final Logger LOG = LoggerFactory.getLogger(MembershipFeeTypesDataBootstrap.class);

    private final MembershipFeeTypeManagementPort typeManagement;
    private final EventTypeManagementPort eventTypeManagement;

    MembershipFeeTypesDataBootstrap(MembershipFeeTypeManagementPort typeManagement,
                                    EventTypeManagementPort eventTypeManagement) {
        this.typeManagement = typeManagement;
        this.eventTypeManagement = eventTypeManagement;
    }

    @Override
    public boolean requiresBootstrap() {
        return typeManagement.listFeeTypes().isEmpty();
    }

    @Override
    public void bootstrapData() {
        List<EventType> allTypes = eventTypeManagement.listAllSorted();
        EventTypeReference raceType = findEventTypeByName(allTypes, EventTypeDataBootstrap.RACE_TYPE_NAME);
        EventTypeReference trainingType = findEventTypeByName(allTypes, EventTypeDataBootstrap.TRAINING_TYPE_NAME);

        if (raceType == null || trainingType == null) {
            LOG.warn("Bootstrap event types not found — skipping membership fee types bootstrap");
            return;
        }

        MembershipFeeTypeId zakladId = typeManagement.createFeeType(
                new MembershipFeeTypeManagementPort.CreateTypeCommand("Základ", czk(1000)));
        typeManagement.addRule(zakladId, new MembershipFeeTypeManagementPort.AddRuleCommand(
                new PaymentRuleInput(trainingType.value(), "Others",
                        new PaymentRuleValueInput("FIXED_AMOUNT", null, czk(100)))));

        MembershipFeeTypeId jenOblzId = typeManagement.createFeeType(
                new MembershipFeeTypeManagementPort.CreateTypeCommand("Jen Oblz", czk(3500)));
        typeManagement.addRule(jenOblzId, new MembershipFeeTypeManagementPort.AddRuleCommand(
                percentageRule(raceType, "Oblastni zebricek", 0)));

        MembershipFeeTypeId allInclusiveId = typeManagement.createFeeType(
                new MembershipFeeTypeManagementPort.CreateTypeCommand("All inclusive", czk(5500)));
        typeManagement.addRule(allInclusiveId, new MembershipFeeTypeManagementPort.AddRuleCommand(
                percentageRule(raceType, "Oblastni zebricek", 0)));
        typeManagement.addRule(allInclusiveId, new MembershipFeeTypeManagementPort.AddRuleCommand(
                percentageRule(raceType, "Zebricek B", 0)));
        typeManagement.addRule(allInclusiveId, new MembershipFeeTypeManagementPort.AddRuleCommand(
                percentageRule(raceType, "Zebricek A", 0)));

        LOG.info("Created 3 bootstrap membership fee types (Základ, Jen Oblz, All inclusive)");
    }

    private static MoneyInput czk(long amount) {
        return new MoneyInput(BigDecimal.valueOf(amount), null);
    }

    private static PaymentRuleInput percentageRule(EventTypeReference eventType, String ranking, int percentage) {
        return new PaymentRuleInput(eventType.value(), ranking,
                new PaymentRuleValueInput("PERCENTAGE", percentage, null));
    }

    private static EventTypeReference findEventTypeByName(List<EventType> types, String name) {
        return types.stream()
                .filter(t -> name.equalsIgnoreCase(t.getName()))
                .findFirst()
                .map(t -> EventTypeReference.of(t.getId().value()))
                .orElse(null);
    }
}
