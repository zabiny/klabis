package com.klabis.members.application.sync;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.members.MemberId;
import com.klabis.members.application.ManagementPort;
import com.klabis.members.application.RegistrationPort;
import com.klabis.members.domain.Address;
import com.klabis.members.domain.BirthNumber;
import com.klabis.members.domain.Country;
import com.klabis.members.domain.EmailAddress;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberSyncFromOrisBuilder;
import com.klabis.members.domain.Nationality;
import com.klabis.members.domain.PersonalInformation;
import com.klabis.members.domain.PhoneNumber;
import com.klabis.members.domain.RegistrationNumber;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.ExternalVersionToken;
import com.klabis.sync.domain.SyncCapabilities;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncProjection;
import com.klabis.sync.domain.SynchronizationAdapter;
import org.jmolecules.architecture.hexagonal.Application;

import java.util.Optional;
import java.util.UUID;

/**
 * The ORIS member {@link SynchronizationAdapter}:
 * pull-only, creating the local side but never writing outward — a Klabis member's
 * membership-fee type, roles, licences and guardian are Klabis-owned and stay
 * invisible to synchronisation because {@link MemberProjection} omits them by
 * construction, not because this adapter special-cases them.
 * <p>
 * Reaches {@code members} through {@link ManagementPort} (read/write the local side)
 * and {@link RegistrationPort} (create the local side from an ORIS import), and
 * reaches ORIS through {@link OrisMemberSource}, whose reader loads the whole club list and finds by id —
 * {@code oris-client}'s club member listing offers no per-id lookup.
 * <p>
 * Declares {@code containsSensitiveData = true}: a birth number and a
 * name are personal data, unlike the public event/discipline data the other
 * adapters synchronise.
 * <p>
 * Classified as {@link Application}: this class holds both a driven role (implementing
 * {@code sync}'s {@link SynchronizationAdapter}) and a driving role (calling {@code members}'
 * primary ports), which jMolecules cannot express with a single hexagonal stereotype.
 */
@OrisIntegrationComponent
@Application
class MemberSynchronization implements SynchronizationAdapter {

    /**
     * {@code pullOnlyCreating()}'s six flags with {@code containsSensitiveData} flipped to
     * {@code true} — no factory overload exists for that combination, so this
     * is spelled out positionally: readsLocal, readsExternal, writesLocal, writesExternal,
     * createsLocal, createsExternal, containsSensitiveData.
     */
    private static final SyncCapabilities CAPABILITIES =
            new SyncCapabilities(true, true, true, false, true, false, true);

    private final ManagementPort managementPort;
    private final RegistrationPort registrationPort;
    private final OrisMemberSource orisMemberSource;

    MemberSynchronization(ManagementPort managementPort, RegistrationPort registrationPort,
                          OrisMemberSource orisMemberSource) {
        this.managementPort = managementPort;
        this.registrationPort = registrationPort;
        this.orisMemberSource = orisMemberSource;
    }

    @Override
    public SyncEntityType entityType() {
        return SyncEntityType.MEMBER;
    }

    @Override
    public ExternalSystem system() {
        return ExternalSystem.ORIS;
    }

    @Override
    public SyncCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public Class<? extends SyncProjection> projectionType() {
        return MemberProjection.class;
    }

    @Override
    public SyncProjection readLocal(String entityId) {
        Member member = managementPort.getMember(toMemberId(entityId));
        return projectionOf(member);
    }

    @Override
    public SyncProjection readExternal(String externalId) {
        return orisMemberSource.read(externalId);
    }

    /**
     * Always empty: {@code oris-client}'s club member listing carries no per-record or
     * per-list version signal, mirroring {@code DisciplineSynchronization} and
     * {@code EventSynchronization}. The engine falls back to a full read on every pass.
     */
    @Override
    public Optional<ExternalVersionToken> externalVersion(String externalId) {
        return Optional.empty();
    }

    /**
     * No {@code @Transactional} here: the transaction boundary lives one layer down, in
     * {@code ManagementService.syncMemberFromOris}.
     */
    @Override
    public void applyToLocal(String entityId, SyncProjection projection) {
        MemberId memberId = toMemberId(entityId);
        MemberProjection memberProjection = (MemberProjection) projection;

        managementPort.syncMemberFromOris(memberId, buildSyncFromOris(memberProjection));
    }

    /**
     * No {@code @Transactional} here: the transaction boundary lives one layer down, in
     * {@code RegistrationService}'s port implementation.
     */
    @Override
    public String createLocal(SyncProjection projection) {
        MemberProjection memberProjection = (MemberProjection) projection;

        Member imported = registrationPort.importMember(buildImportMember(memberProjection));
        return imported.getId().value().toString();
    }

    @Override
    public void applyToExternal(String externalId, SyncProjection projection) {
        throw new UnsupportedOperationException(
                "The ORIS member adapter declares no outward write capability");
    }

    /**
     * Blank strings are normalised to {@code null} so that "absent" has one representation on both sides of the hash.
     */
    private static MemberProjection projectionOf(Member member) {
        Address address = member.getAddress();
        return new MemberProjection(
                member.getRegistrationNumber() != null ? member.getRegistrationNumber().getValue() : null,
                blankToNull(member.getFirstName()),
                blankToNull(member.getLastName()),
                member.getDateOfBirth(),
                member.getGender(),
                Nationality.codeOf(member.getNationality()),
                member.getBirthNumber() != null ? member.getBirthNumber().value() : null,
                member.getEmail() != null ? member.getEmail().value() : null,
                member.getPhone() != null ? member.getPhone().value() : null,
                address != null ? blankToNull(address.street()) : null,
                address != null ? blankToNull(address.city()) : null,
                address != null ? blankToNull(address.postalCode()) : null,
                address != null ? Country.codeOf(address.country()) : null,
                blankToNull(member.getChipNumber())
        );
    }

    private static Member.SyncFromOris buildSyncFromOris(MemberProjection projection) {
        return MemberSyncFromOrisBuilder.builder()
                .registrationNumber(new RegistrationNumber(projection.registrationNumber()))
                .firstName(projection.firstName())
                .lastName(projection.lastName())
                .dateOfBirth(projection.dateOfBirth())
                .gender(projection.gender())
                .nationality(Nationality.ofNullable(projection.nationality()))
                .birthNumber(projection.birthNumber() != null ? BirthNumber.of(projection.birthNumber()) : null)
                .email(projection.email() != null ? EmailAddress.of(projection.email()) : null)
                .phone(projection.phone() != null ? PhoneNumber.of(projection.phone()) : null)
                .address(addressOf(projection))
                .chipNumber(projection.chipNumber())
                .build();
    }

    /**
     * {@code projection.chipNumber()} is not carried here: {@link RegistrationPort.RegisterNewMember}
     * has no chip-number component at all — {@code Member.register} always starts a member with none,
     * ORIS import or not — so there is nothing to map on the create path.
     */
    private static RegistrationPort.ImportMember buildImportMember(MemberProjection projection) {
        RegistrationPort.RegisterNewMember details = new RegistrationPort.RegisterNewMember(
                PersonalInformation.of(
                        projection.firstName(),
                        projection.lastName(),
                        projection.dateOfBirth(),
                        Nationality.of(projection.nationality()),
                        projection.gender()),
                addressOf(projection),
                projection.email() != null ? EmailAddress.of(projection.email()) : null,
                projection.phone() != null ? PhoneNumber.of(projection.phone()) : null,
                projection.birthNumber() != null ? BirthNumber.of(projection.birthNumber()) : null,
                null,
                null
        );
        return new RegistrationPort.ImportMember(details, new RegistrationNumber(projection.registrationNumber()));
    }

    /**
     * The ORIS reader already normalises a partial ORIS address to fully absent, so a {@code
     * null} street here means all four components are null —
     * never a partial set that would blow up {@link Address}'s all-or-nothing constructor.
     */
    private static Address addressOf(MemberProjection projection) {
        if (projection.street() == null) {
            return null;
        }
        return new Address(projection.street(), projection.city(), projection.postalCode(),
                Country.of(projection.country()));
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private static MemberId toMemberId(String entityId) {
        return new MemberId(UUID.fromString(entityId));
    }
}
