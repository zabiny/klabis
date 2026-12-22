package com.klabis.membershipfees.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.finance.domain.Money;
import com.klabis.membershipfees.FeeSelectionCampaignId;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.*;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FeeSelectionCampaign JDBC Persistence Tests")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
class FeeSelectionCampaignPersistenceTest {

    private static final EventTypeReference EVENT_TYPE = EventTypeReference.of(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final Money YEARLY_FEE = Money.ofCzk(new BigDecimal("1200.00"));
    private static final LocalDate DEADLINE = LocalDate.of(2026, 3, 31);

    @Autowired
    private FeeSelectionCampaignRepository publicationRepository;

    @Autowired
    private MembershipFeeGroupRepository groupRepository;

    @Autowired
    private MembershipFeeTypeRepository levelRepository;

    private MembershipFeeType savedLevel(String name) {
        return levelRepository.save(MembershipFeeType.create(name, YEARLY_FEE));
    }

    private FeeSelectionCampaign publishAndSaveGroups(int year, List<MembershipFeeType> levels) {
        return publishAndSaveGroups(year, DEADLINE, levels);
    }

    private FeeSelectionCampaign publishAndSaveGroups(int year, LocalDate deadline, List<MembershipFeeType> levels) {
        var result = FeeSelectionCampaign.publish(year, deadline, levels);
        for (MembershipFeeGroup group : result.groups()) {
            groupRepository.save(group);
        }
        return result.publication();
    }

    static Stream<MembershipPaymentRule.RuleValue> ruleValues() {
        return Stream.of(
                new MembershipPaymentRule.RuleValue.Percentage(50),
                new MembershipPaymentRule.RuleValue.FixedAmount(Money.ofCzk(new BigDecimal("200.00"))));
    }

    @Nested
    @DisplayName("FeeSelectionCampaign save() and findById() — round-trip")
    class SaveAndFindById {

        @Test
        @DisplayName("should save and retrieve publication with year and deadline")
        void shouldSaveAndRetrieveBasicFields() {
            MembershipFeeType level = savedLevel("Dospělý");
            FeeSelectionCampaign publication = publishAndSaveGroups(2026, List.of(level));

            FeeSelectionCampaign saved = publicationRepository.save(publication);
            Optional<FeeSelectionCampaign> found = publicationRepository.findById(saved.getId());

            assertThat(found).isPresent();
            FeeSelectionCampaign retrieved = found.get();
            assertThat(retrieved.getId()).isEqualTo(saved.getId());
            assertThat(retrieved.getYear()).isEqualTo(2026);
            assertThat(retrieved.getVotingDeadline()).isEqualTo(DEADLINE);
            assertThat(retrieved.getDeadlineProcessedAt()).isNull();
        }

        @Test
        @DisplayName("should persist publishedGroupIds correctly")
        void shouldPersistGroupIds() {
            MembershipFeeType level1 = savedLevel("Dospělý");
            MembershipFeeType level2 = savedLevel("Mládež");
            FeeSelectionCampaign publication = publishAndSaveGroups(2026, List.of(level1, level2));

            FeeSelectionCampaign saved = publicationRepository.save(publication);
            FeeSelectionCampaign found = publicationRepository.findById(saved.getId()).orElseThrow();

            assertThat(found.getPublishedGroupIds()).hasSize(2);
        }

        @Test
        @DisplayName("should persist deadlineProcessedAt after markProcessed()")
        void shouldPersistDeadlineProcessedAt() {
            MembershipFeeType level = savedLevel("Dospělý");
            FeeSelectionCampaign publication = publishAndSaveGroups(2026, List.of(level));
            FeeSelectionCampaign saved = publicationRepository.save(publication);
            Instant processedAt = Instant.parse("2026-04-01T10:00:00Z");
            saved.markProcessed(processedAt);

            publicationRepository.save(saved);
            FeeSelectionCampaign found = publicationRepository.findById(saved.getId()).orElseThrow();

            assertThat(found.getDeadlineProcessedAt()).isNotNull();
        }

        @Test
        @DisplayName("should return empty when publication not found")
        void shouldReturnEmptyWhenNotFound() {
            Optional<FeeSelectionCampaign> found =
                    publicationRepository.findById(new FeeSelectionCampaignId(UUID.randomUUID()));

            assertThat(found).isEmpty();
        }
    }

    @Nested
    @DisplayName("findByYear()")
    class FindByYear {

        @Test
        @DisplayName("should find publication by year")
        void shouldFindByYear() {
            MembershipFeeType level = savedLevel("Dospělý");
            FeeSelectionCampaign publication = publishAndSaveGroups(2027, List.of(level));
            publicationRepository.save(publication);

            Optional<FeeSelectionCampaign> found = publicationRepository.findByYear(2027);

            assertThat(found).isPresent();
            assertThat(found.get().getYear()).isEqualTo(2027);
        }

        @Test
        @DisplayName("should return empty when no publication for year")
        void shouldReturnEmptyForMissingYear() {
            assertThat(publicationRepository.findByYear(9999)).isEmpty();
        }
    }

    @Nested
    @DisplayName("MembershipFeeGroup save() and findById() — round-trip")
    class GroupSaveAndFindById {

        @Test
        @DisplayName("should save and retrieve group with snapshot fields")
        void shouldSaveAndRetrieveGroupSnapshot() {
            MembershipFeeType level = savedLevel("Závodník");
            MembershipFeeTypeId sourceTypeId = level.getId();
            MembershipPaymentRule rule = new MembershipPaymentRule(
                    EVENT_TYPE, "A", new MembershipPaymentRule.RuleValue.Percentage(50));
            MembershipFeeGroup group = MembershipFeeGroup.createSnapshot(
                    sourceTypeId, "Závodník", 2026, YEARLY_FEE, List.of(rule));

            MembershipFeeGroup saved = groupRepository.save(group);
            Optional<MembershipFeeGroup> found = groupRepository.findById(saved.getId());

            assertThat(found).isPresent();
            MembershipFeeGroup retrieved = found.get();
            assertThat(retrieved.getId()).isEqualTo(saved.getId());
            assertThat(retrieved.getSourceTypeId()).isEqualTo(sourceTypeId);
            assertThat(retrieved.getName()).isEqualTo("Závodník");
            assertThat(retrieved.getYear()).isEqualTo(2026);
            assertThat(retrieved.getYearlyFeeSnapshot()).isEqualTo(YEARLY_FEE);
            assertThat(retrieved.getStatus()).isEqualTo(PublishedLevelStatus.EDITABLE);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("com.klabis.membershipfees.infrastructure.jdbc.FeeSelectionCampaignPersistenceTest#ruleValues")
        @DisplayName("should persist rule snapshot correctly")
        void shouldPersistRuleSnapshot(MembershipPaymentRule.RuleValue value) {
            MembershipFeeType level = savedLevel("Závodník2");
            MembershipPaymentRule rule = new MembershipPaymentRule(EVENT_TYPE, "LOB", value);
            MembershipFeeGroup group = MembershipFeeGroup.createSnapshot(
                    level.getId(), "Závodník2", 2026, YEARLY_FEE, List.of(rule));

            MembershipFeeGroup saved = groupRepository.save(group);
            MembershipFeeGroup found = groupRepository.findById(saved.getId()).orElseThrow();

            assertThat(found.getRulesSnapshot()).containsExactly(rule);
        }

        @Test
        @DisplayName("should persist FROZEN status after freeze()")
        void shouldPersistFrozenStatus() {
            MembershipFeeType level = savedLevel("DospělýFreeze");
            MembershipFeeGroup group = MembershipFeeGroup.createSnapshot(
                    level.getId(), "DospělýFreeze", 2026, YEARLY_FEE, List.of());
            MembershipFeeGroup saved = groupRepository.save(group);
            saved.freeze();

            groupRepository.save(saved);
            MembershipFeeGroup found = groupRepository.findById(saved.getId()).orElseThrow();

            assertThat(found.getStatus()).isEqualTo(PublishedLevelStatus.FROZEN);
        }

        @Test
        @DisplayName("should find groups by year")
        void shouldFindGroupsByYear() {
            MembershipFeeType level1 = savedLevel("Dospělý2026A");
            MembershipFeeType level2 = savedLevel("Mládež2026A");
            MembershipFeeType level3 = savedLevel("JinýRok2025A");
            groupRepository.save(MembershipFeeGroup.createSnapshot(level1.getId(), "Dospělý", 2026, YEARLY_FEE, List.of()));
            groupRepository.save(MembershipFeeGroup.createSnapshot(level2.getId(), "Mládež", 2026, YEARLY_FEE, List.of()));
            groupRepository.save(MembershipFeeGroup.createSnapshot(level3.getId(), "Jiný rok", 2025, YEARLY_FEE, List.of()));

            List<MembershipFeeGroup> groups = groupRepository.findByYear(2026);

            assertThat(groups).hasSize(2);
        }
    }
}
