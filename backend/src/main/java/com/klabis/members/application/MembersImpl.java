package com.klabis.members.application;

import com.klabis.common.text.CzechCollation;
import com.klabis.members.MemberAccommodationDto;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.domain.PersonalInformation;
import com.klabis.members.domain.RegistrationNumber;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
class MembersImpl implements Members {

    private final MemberRepository memberRepository;

    private final Clock clock;

    private final MemberContactPort memberContactPort;

    MembersImpl(MemberRepository memberRepository, Clock clock, MemberContactPort memberContactPort) {
        this.memberRepository = memberRepository;
        this.clock = clock;
        this.memberContactPort = memberContactPort;
    }

    @Override
    public Optional<MemberDto> findById(MemberId memberId) {
        return memberRepository.findById(memberId).map(this::fromMember);
    }

    @Override
    public boolean exists(MemberId memberId) {
        return memberRepository.findDateOfBirth(memberId).isPresent();
    }

    @Override
    public boolean isMinor(MemberId memberId) {
        LocalDate today = LocalDate.now(clock);
        return memberRepository.findDateOfBirth(memberId)
                .map(dateOfBirth -> PersonalInformation.isMinor(dateOfBirth, today))
                .orElse(false);
    }

    @Override
    public Map<MemberId, MemberDto> findByIds(Collection<MemberId> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return memberRepository.findAllByIds(memberIds).stream()
                .collect(Collectors.toMap(
                        member -> new MemberId(member.getId().uuid()),
                        this::fromMember));
    }

    @Override
    public Map<MemberId, MemberDto> findAllActive() {
        return toDtoIndex(memberRepository.findAll(MemberFilter.activeOnly()));
    }

    @Override
    public Set<MemberId> findAllIds() {
        return memberRepository.findAll().stream()
                .map(Member::getId)
                .collect(Collectors.toSet());
    }

    @Override
    public Map<MemberId, MemberDto> findActiveBetween(LocalDate from, LocalDate to) {
        return toDtoIndex(memberRepository.findAll(MemberFilter.all()).stream()
                .filter(member -> isActiveBetween(member, from, to))
                .toList());
    }

    private boolean isActiveBetween(Member member, LocalDate from, LocalDate to) {
        Instant createdAt = member.getCreatedAt();
        boolean registeredInTime = createdAt == null || !toDate(createdAt).isAfter(to);
        boolean stillMember = member.isActive() || member.getSuspendedAt() == null
                || !toDate(member.getSuspendedAt()).isBefore(from);
        return registeredInTime && stillMember;
    }

    private LocalDate toDate(Instant instant) {
        return instant.atZone(clock.getZone()).toLocalDate();
    }

    @Override
    public Map<MemberId, MemberDto> findActiveByIds(Collection<MemberId> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return toDtoIndex(memberRepository.findAllByIds(memberIds).stream().filter(Member::isActive).toList());
    }

    private Map<MemberId, MemberDto> toDtoIndex(Collection<Member> members) {
        return members.stream().collect(Collectors.toMap(
                member -> new MemberId(member.getId().uuid()),
                this::fromMember));
    }

    @Override
    public Map<MemberId, LocalDate> birthDatesOf(Collection<MemberId> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return memberRepository.findAllByIds(memberIds).stream()
                .filter(member -> member.getDateOfBirth() != null)
                .collect(Collectors.toMap(
                        member -> new MemberId(member.getId().uuid()),
                        Member::getDateOfBirth));
    }

    @Override
    public Map<MemberId, MemberAccommodationDto> findAccommodationDataByIds(Collection<MemberId> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return memberRepository.findAllByIds(memberIds).stream()
                .collect(Collectors.toMap(
                        member -> new MemberId(member.getId().uuid()),
                        this::fromMemberToAccommodationDto));
    }

    @Override
    public Map<MemberId, String> findEffectiveTelephonesByIds(Collection<MemberId> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        Map<MemberId, String> telephones = new HashMap<>();
        memberRepository.findAllByIds(memberIds).forEach(member -> {
            String phone = memberContactPort.effectiveContactOf(member).phone().value();
            if (StringUtils.hasText(phone)) {
                telephones.put(member.getId(), phone);
            }
        });
        return telephones;
    }

    @Override
    public Optional<MemberDto> findByRegistrationNumber(String registrationNumber) {
        if (RegistrationNumber.isRegistrationNumber(registrationNumber)) {
            return memberRepository.findByRegistrationNumber(RegistrationNumber.of(registrationNumber))
                    .map(this::fromMember);
        } else {
            return Optional.empty();
        }
    }

    @Override
    public List<MemberOption> activeMemberOptionsExcluding(Collection<MemberId> excluded) {
        Set<MemberId> excludedIds = Set.copyOf(excluded);
        return memberRepository.findAll(MemberFilter.activeOnly()).stream()
                .filter(member -> !excludedIds.contains(member.getId()))
                .map(member -> new MemberOption(member.getId(), MemberOptionPrompt.of(
                        member.getFirstName(), member.getLastName(), member.getRegistrationNumber().getValue())))
                .sorted(Comparator.comparing(MemberOption::prompt, CzechCollation.comparator()))
                .toList();
    }

    private MemberDto fromMember(Member member) {
        return new MemberDto(member.getId().uuid(),
                member.getFirstName(),
                member.getLastName(),
                member.getEmail() != null ? member.getEmail().value() : null,
                member.getRegistrationNumber() != null ? member.getRegistrationNumber().getValue() : null,
                LocalDateTime.ofInstant(member.getLastModifiedAt(), ZoneId.of("Europe/Prague")),
                member.getChipNumber());
    }

    private MemberAccommodationDto fromMemberToAccommodationDto(Member member) {
        String identityCardNumber = member.getIdentityCard() != null ? member.getIdentityCard().cardNumber() : null;
        java.time.LocalDate identityCardValidityDate = member.getIdentityCard() != null ? member.getIdentityCard().validityDate() : null;
        String addressStreet = member.getAddress() != null ? member.getAddress().street() : null;
        String addressCity = member.getAddress() != null ? member.getAddress().city() : null;
        String addressPostalCode = member.getAddress() != null ? member.getAddress().postalCode() : null;
        String addressCountry = member.getAddress() != null ? member.getAddress().country().code() : null;
        return new MemberAccommodationDto(
                member.getFirstName(),
                member.getLastName(),
                identityCardNumber,
                identityCardValidityDate,
                member.getDateOfBirth(),
                addressStreet,
                addressCity,
                addressPostalCode,
                addressCountry
        );
    }
}
