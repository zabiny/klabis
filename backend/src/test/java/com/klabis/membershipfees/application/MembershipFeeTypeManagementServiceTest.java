package com.klabis.membershipfees.application;

import com.klabis.finance.domain.Money;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.EventTypeReference;
import com.klabis.membershipfees.domain.MembershipFeeType;
import com.klabis.membershipfees.domain.MembershipFeeTypeRepository;
import com.klabis.membershipfees.domain.MembershipPaymentRule;
import com.klabis.membershipfees.domain.PaymentRuleValueMissingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MembershipFeeTypeManagementService")
class MembershipFeeTypeManagementServiceTest {

    private static final UUID EVENT_TYPE = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");

    @Mock
    private MembershipFeeTypeRepository repository;

    private MembershipFeeTypeManagementService service;

    @BeforeEach
    void setUp() {
        service = new MembershipFeeTypeManagementService(repository);
    }

    private MembershipFeeType aType() {
        return MembershipFeeType.create("Dospělý", Money.ofCzk(new BigDecimal("1200")));
    }

    private static PaymentRuleInput percentageRule(String ranking, Integer percentage) {
        return new PaymentRuleInput(EVENT_TYPE, ranking, new PaymentRuleValueInput("PERCENTAGE", percentage, null));
    }

    @Test
    @DisplayName("createFeeType defaults the currency to CZK")
    void createDefaultsCurrencyToCzk() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.createFeeType(new MembershipFeeTypeManagementPort.CreateTypeCommand("Závodní",
                new MoneyInput(new BigDecimal("1200"), null)));

        ArgumentCaptor<MembershipFeeType> saved = ArgumentCaptor.forClass(MembershipFeeType.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getYearlyFee()).isEqualTo(Money.ofCzk(new BigDecimal("1200")));
    }

    @Test
    @DisplayName("createFeeType keeps a given currency")
    void createKeepsGivenCurrency() {
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.createFeeType(new MembershipFeeTypeManagementPort.CreateTypeCommand("Závodní",
                new MoneyInput(new BigDecimal("50"), "EUR")));

        ArgumentCaptor<MembershipFeeType> saved = ArgumentCaptor.forClass(MembershipFeeType.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getYearlyFee().currency().getCurrencyCode()).isEqualTo("EUR");
    }

    @Test
    @DisplayName("editFeeType without a yearly fee leaves the fee unchanged")
    void editWithoutFeeLeavesFee() {
        MembershipFeeType type = aType();
        when(repository.findById(type.getId())).thenReturn(Optional.of(type));

        service.editFeeType(type.getId(), new MembershipFeeTypeManagementPort.EditTypeCommand("Nový", null, null));

        assertThat(type.getName()).isEqualTo("Nový");
        assertThat(type.getYearlyFee()).isEqualTo(Money.ofCzk(new BigDecimal("1200")));
        verify(repository).save(type);
    }

    @Test
    @DisplayName("editFeeType defaults the currency of a given fee to CZK")
    void editDefaultsCurrency() {
        MembershipFeeType type = aType();
        when(repository.findById(type.getId())).thenReturn(Optional.of(type));

        service.editFeeType(type.getId(), new MembershipFeeTypeManagementPort.EditTypeCommand(
                null, new MoneyInput(new BigDecimal("900"), null), null));

        assertThat(type.getYearlyFee()).isEqualTo(Money.ofCzk(new BigDecimal("900")));
    }

    @Test
    @DisplayName("editFeeType rejects a rule of the wrong shape before the type is looked up")
    void editValidatesGivenRules() {
        MembershipFeeTypeId id = new MembershipFeeTypeId(UUID.randomUUID());

        assertThatThrownBy(() -> service.editFeeType(id, new MembershipFeeTypeManagementPort.EditTypeCommand(
                null, null, List.of(percentageRule("A", null)))))
                .isInstanceOf(PaymentRuleValueMissingException.class);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("addRule builds the rule with the CZK default and adds it to the type")
    void addRuleBuildsRule() {
        MembershipFeeType type = aType();
        when(repository.findById(type.getId())).thenReturn(Optional.of(type));

        service.addRule(type.getId(), new MembershipFeeTypeManagementPort.AddRuleCommand(
                new PaymentRuleInput(EVENT_TYPE, "B",
                        new PaymentRuleValueInput("FIXED_AMOUNT", null, new MoneyInput(new BigDecimal("300"), null)))));

        assertThat(type.getRules()).containsExactly(MembershipPaymentRule.fixedAmount(
                EventTypeReference.of(EVENT_TYPE), "B", Money.ofCzk(new BigDecimal("300"))));
        verify(repository).save(type);
    }

    @Test
    @DisplayName("addRule rejects a fixed amount rule without an amount before the type is looked up")
    void addRuleValidatesShape() {
        MembershipFeeTypeId id = new MembershipFeeTypeId(UUID.randomUUID());

        assertThatThrownBy(() -> service.addRule(id, new MembershipFeeTypeManagementPort.AddRuleCommand(
                new PaymentRuleInput(EVENT_TYPE, "B", new PaymentRuleValueInput("FIXED_AMOUNT", null, null)))))
                .isInstanceOf(PaymentRuleValueMissingException.class);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("addRule ignores an invalid currency on the unused fixed amount of a PERCENTAGE rule")
    void addPercentageRuleIgnoresUnusedInvalidCurrency() {
        MembershipFeeType type = aType();
        when(repository.findById(type.getId())).thenReturn(Optional.of(type));

        service.addRule(type.getId(), new MembershipFeeTypeManagementPort.AddRuleCommand(
                new PaymentRuleInput(EVENT_TYPE, "A",
                        new PaymentRuleValueInput("PERCENTAGE", 50, new MoneyInput(new BigDecimal("10"), "XXX-INVALID")))));

        assertThat(type.getRule(EventTypeReference.of(EVENT_TYPE), "A").value())
                .isEqualTo(new MembershipPaymentRule.RuleValue.Percentage(50));
    }

    @Test
    @DisplayName("addRule rejects an invalid currency on a FIXED_AMOUNT rule")
    void addFixedRuleRejectsInvalidCurrency() {
        MembershipFeeTypeId id = new MembershipFeeTypeId(UUID.randomUUID());

        assertThatThrownBy(() -> service.addRule(id, new MembershipFeeTypeManagementPort.AddRuleCommand(
                new PaymentRuleInput(EVENT_TYPE, "A",
                        new PaymentRuleValueInput("FIXED_AMOUNT", null, new MoneyInput(new BigDecimal("10"), "XXX-INVALID"))))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("editRule replaces the value of the rule")
    void editRuleReplacesValue() {
        MembershipFeeType type = aType();
        type.addRule(MembershipPaymentRule.percentage(EventTypeReference.of(EVENT_TYPE), "A", 50));
        when(repository.findById(type.getId())).thenReturn(Optional.of(type));

        service.editRule(type.getId(), new MembershipFeeTypeManagementPort.EditRuleCommand(
                EventTypeReference.of(EVENT_TYPE), "A", new PaymentRuleValueInput("PERCENTAGE", 75, null)));

        assertThat(type.getRule(EventTypeReference.of(EVENT_TYPE), "A").value())
                .isEqualTo(new MembershipPaymentRule.RuleValue.Percentage(75));
    }

    @Test
    @DisplayName("editRule rejects an unknown rule type")
    void editRuleRejectsUnknownType() {
        MembershipFeeTypeId id = new MembershipFeeTypeId(UUID.randomUUID());

        assertThatThrownBy(() -> service.editRule(id, new MembershipFeeTypeManagementPort.EditRuleCommand(
                EventTypeReference.of(EVENT_TYPE), "A", new PaymentRuleValueInput("BONUS", 1, null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unknown rule type: BONUS");
    }
}
