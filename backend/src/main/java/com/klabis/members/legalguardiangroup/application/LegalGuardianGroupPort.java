package com.klabis.members.legalguardiangroup.application;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.legalguardian.application.GuardianContact;
import com.klabis.members.legalguardian.application.LegalGuardianPort.GuardianInput;
import com.klabis.members.legalguardiangroup.LegalGuardianGroupId;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@PrimaryPort
public interface LegalGuardianGroupPort {

    List<LegalGuardianGroup> listGroups();

    LegalGuardianGroup getGroup(LegalGuardianGroupId id);

    /**
     * Guardians of the whole group change at once; the group is edited in place, or merged into the
     * group that already has exactly these guardians.
     */
    void changeGroupGuardians(LegalGuardianGroupId id, Set<UserId> guardians);

    /**
     * Guardians of a single minor change; siblings keep theirs. The minor moves to the group with exactly
     * these guardians, which is created when there is none.
     */
    void setGuardiansOf(MemberId minor, Set<UserId> guardians);

    /**
     * Like {@link #changeGroupGuardians(LegalGuardianGroupId, Set)}, for guardians as entered in a form: new
     * guardians are created in the same transaction.
     */
    void changeGroupGuardians(LegalGuardianGroupId id, List<GuardianInput> guardians);

    /**
     * Like {@link #setGuardiansOf(MemberId, Set)}, for guardians as entered in a form: new guardians are
     * created in the same transaction.
     */
    void setGuardiansOf(MemberId minor, List<GuardianInput> guardians);

    Set<UserId> guardiansOf(MemberId minor);

    Set<MemberId> wardsOf(UserId guardian);

    Optional<LegalGuardianGroup> findGroupOf(MemberId minor);

    /**
     * The minor leaves the group they are in; a group left without minors is removed. Nothing happens when the
     * member is in no group.
     */
    void removeMinor(MemberId minor);

    /**
     * The user stops being a guardian of every group that keeps at least one other guardian; groups in which
     * they are the sole guardian are left alone. Groups are renamed or merged as by
     * {@link #changeGroupGuardians(LegalGuardianGroupId, Set)}.
     */
    void removeGuardianFromGroupsWithOtherGuardians(UserId guardian);

    /**
     * Contacts of the group's guardians, whether they are members or non-member guardians.
     */
    List<GuardianContact> listGuardians(LegalGuardianGroupId id);

    /**
     * Like {@link #listGuardians(LegalGuardianGroupId)} for the acting user; throws
     * {@link org.springframework.security.access.AccessDeniedException} unless they may see the guardians of the group
     * (see {@link #mayListGuardians(LegalGuardianGroup)}).
     */
    List<GuardianContact> listGuardiansForViewer(LegalGuardianGroupId id);

    /**
     * A minor's guardians are part of the data a holder of profile viewing or editing sees; every minor of the group
     * has the same guardians, so holding it over any one of them is enough, as is {@code MEMBERS:MANAGE}.
     */
    boolean mayListGuardians(LegalGuardianGroup group);

    /**
     * Like {@link #listGuardians(LegalGuardianGroupId)} for an already loaded group.
     */
    List<GuardianContact> listGuardians(LegalGuardianGroup group);

    /**
     * Like {@link #listGuardians(LegalGuardianGroupId)} for already loaded groups; contacts of all groups
     * are resolved at once.
     */
    Map<LegalGuardianGroupId, List<GuardianContact>> listGuardiansOf(Collection<LegalGuardianGroup> groups);
}
