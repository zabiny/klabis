package com.klabis.groups.freegroup.domain;

import org.jspecify.annotations.Nullable;
import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.DirectMemberAdditionNotAllowedException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.MemberGroup;
import com.klabis.common.groups.domain.MemberNotInGroupException;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.FreeGroupDeletedEvent;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.FreeGroupInvitationEvent;
import com.klabis.groups.freegroup.FreeGroupMembershipChangedEvent;
import com.klabis.members.MemberId;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.springframework.util.Assert;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.function.Function;

@AggregateRoot
public class FreeGroup extends MemberGroup<FreeGroup, FreeGroupId, MemberId> {

    public static final String TYPE_DISCRIMINATOR = "FREE";

    private static final Set<Authority> DELEGATABLE_AUTHORITIES =
            Collections.unmodifiableSet(EnumSet.of(Authority.MEMBERS_EDIT_PROFILE, Authority.EVENTS_REGISTER_MEMBER,
                    Authority.GROUPS_INVITATIONS));

    @Identity
    private final FreeGroupId id;
    private final Set<Invitation> invitations;
    private final Set<Authority> delegatedAuthorities;

    private FreeGroup(FreeGroupId id, String name, Set<MemberId> owners,
                      Set<GroupMembership<MemberId>> members, Set<Invitation> invitations,
                      Set<Authority> delegatedAuthorities) {
        super(name, owners, members);
        Assert.notNull(id, "FreeGroupId is required");
        Assert.notNull(invitations, "Invitations set is required");
        Assert.notNull(delegatedAuthorities, "Delegated authorities are required");
        // Guards the aggregate itself, so a client bypassing the create form cannot delegate an administrator authority.
        delegatedAuthorities.stream()
                .filter(authority -> !DELEGATABLE_AUTHORITIES.contains(authority))
                .findFirst()
                .ifPresent(authority -> {
                    throw new InvalidDelegatedAuthorityException(authority);
                });
        this.id = id;
        this.invitations = new HashSet<>(invitations);
        this.delegatedAuthorities = delegatedAuthorities.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(delegatedAuthorities));
    }

    /**
     * Authorities a free group founder may choose to delegate. Listed explicitly so that a new member-targeted
     * authority never becomes delegatable by accident.
     */
    public static Set<Authority> delegatableAuthorities() {
        return DELEGATABLE_AUTHORITIES;
    }

    @RecordBuilder
    public record CreateFreeGroup(String name, MemberId creator, Set<Authority> delegatedAuthorities) {
        public CreateFreeGroup {
            Assert.hasText(name, "Group name is required");
            Assert.notNull(creator, "Creator is required");
            Assert.notNull(delegatedAuthorities, "Delegated authorities are required");
            delegatedAuthorities = Set.copyOf(delegatedAuthorities);
        }
    }

    public static FreeGroup create(CreateFreeGroup command) {
        FreeGroupId id = new FreeGroupId(UUID.randomUUID());
        return new FreeGroup(id, command.name(), Set.of(command.creator()), Set.of(), Set.of(),
                command.delegatedAuthorities());
    }

    public static FreeGroup reconstruct(FreeGroupId id, String name, Set<MemberId> owners,
                                        Set<GroupMembership<MemberId>> members, Set<Invitation> invitations,
                                        Set<Authority> delegatedAuthorities, AuditMetadata auditMetadata) {
        FreeGroup group = new FreeGroup(id, name, owners, members, invitations, delegatedAuthorities);
        group.updateAuditMetadata(auditMetadata);
        return group;
    }

    /**
     * Fixed at creation: members agree to what the owners may do with their data when they join, so the set
     * must not widen afterwards.
     */
    @Override
    public Set<Authority> delegatedAuthorities() {
        return Set.copyOf(delegatedAuthorities);
    }

    public boolean delegatesInvitations() {
        return delegatedAuthorities.contains(Authority.GROUPS_INVITATIONS);
    }

    /**
     * Owners manage every pending invitation; anyone else only the ones they sent themselves.
     */
    public boolean cancellableBy(Invitation invitation, MemberId actor) {
        return isOwner(actor) || invitation.getInvitedBy().equals(actor);
    }

    public boolean canRemoveOwner() {
        return getOwners().size() > 1;
    }

    public List<Invitation> pendingInvitationsVisibleTo(MemberId viewer) {
        return getPendingInvitations().stream()
                .filter(invitation -> cancellableBy(invitation, viewer))
                .toList();
    }

    @Override
    public FreeGroupId getId() {
        return id;
    }

    /**
     * Only a current member may be promoted: owners are chosen among the people already in the group.
     * The actor is null when a MEMBERS:MANAGE holder without a member profile promotes.
     */
    public void addOwner(MemberId memberId, @Nullable MemberId actor) {
        Assert.notNull(memberId, "MemberId is required");
        if (!hasMember(memberId)) {
            throw new CannotPromoteNonMemberToOwnerException(memberId, getName());
        }
        super.addOwner(memberId);
        registerEvent(new FreeGroupMembershipChangedEvent.OwnerPromoted(id, getName(), memberId, actor,
                getOwners()));
    }

    /**
     * Stepping back keeps the person in the group as a member; the last owner cannot step back.
     */
    public void returnOwnerToMembers(MemberId owner, @Nullable MemberId actor) {
        Assert.notNull(owner, "Owner is required");
        if (!isOwner(owner)) {
            throw new MemberNotInGroupException(owner, getName());
        }
        removeOwner(owner);
        super.addMember(owner);
        registerEvent(new FreeGroupMembershipChangedEvent.OwnerReturnedToMembers(id, getName(), owner, actor,
                getOwners()));
    }

    public void removeMember(MemberId memberId, @Nullable MemberId actor, @Nullable String reason) {
        super.removeMember(memberId);
        if (memberId.equals(actor)) {
            registerEvent(new FreeGroupMembershipChangedEvent.MemberLeft(id, getName(), memberId, actor,
                    getOwners(), reason));
        } else {
            registerEvent(new FreeGroupMembershipChangedEvent.MemberRemoved(id, getName(), memberId, actor,
                    getOwners(), reason));
        }
    }

    // Direct member addition is not allowed — members must go through the invitation flow
    @Override
    public void addMember(MemberId memberId) {
        throw new DirectMemberAdditionNotAllowedException(getName());
    }

    public void invite(MemberId invitedBy, Set<MemberId> invitees) {
        Assert.notNull(invitedBy, "invitedBy is required");
        Assert.notEmpty(invitees, "invitees are required");
        invitees.forEach(this::assertCanBeInvited);
        invitees.forEach(invitee -> {
            invitations.add(Invitation.createPending(invitedBy, invitee));
            registerEvent(new FreeGroupInvitationEvent.Created(id, getName(), invitee, invitedBy));
        });
    }

    public void acceptInvitation(InvitationId invitationId, MemberId acceptingMember) {
        Assert.notNull(invitationId, "invitationId is required");
        Assert.notNull(acceptingMember, "acceptingMember is required");
        if (!isInvitedMember(acceptingMember, invitationId)) {
            throw new NotInvitedMemberException(acceptingMember, invitationId, getName());
        }
        Invitation invitation = findPendingInvitation(invitationId);
        // Membership first: addMember rejects an owner, and a half-accepted invitation is not a state to persist.
        super.addMember(invitation.getInvitedMember());
        invitation.accept();
        registerEvent(new FreeGroupInvitationEvent.Accepted(id, getName(), invitation.getInvitedMember(), getOwners()));
    }

    public void rejectInvitation(InvitationId invitationId, MemberId rejectingMember, @Nullable String reason) {
        Assert.notNull(invitationId, "invitationId is required");
        Assert.notNull(rejectingMember, "rejectingMember is required");
        if (!isInvitedMember(rejectingMember, invitationId)) {
            throw new NotInvitedMemberException(rejectingMember, invitationId, getName());
        }
        Invitation invitation = findPendingInvitation(invitationId);
        invitation.reject();
        registerEvent(new FreeGroupInvitationEvent.Rejected(id, getName(), invitation.getInvitedMember(),
                invitation.getInvitedBy(), reason, getOwners()));
    }

    /**
     * A {@code null} actor is reserved for system cancellations, such as the suspension listener.
     */
    public void cancelInvitation(InvitationId invitationId, @Nullable MemberId actor, String reason) {
        Assert.notNull(invitationId, "invitationId is required");
        Invitation invitation = invitations.stream()
                .filter(inv -> inv.getId().equals(invitationId))
                .findFirst()
                .orElseThrow(() -> new InvitationNotFoundException(invitationId));
        if (actor != null && !cancellableBy(invitation, actor)) {
            throw new InsufficientAuthorityException("Only owners may cancel invitations sent by someone else");
        }
        invitation.cancel(actor, reason);
        registerEvent(new FreeGroupInvitationEvent.Cancelled(id, getName(), invitation.getInvitedMember(), actor,
                reason, getOwners()));
    }

    /**
     * The aggregate only records the deletion; the repository publishes the event before it removes the group.
     */
    public void markDeleted(@Nullable MemberId actor) {
        Set<MemberId> members = getMembers().stream().map(GroupMembership::memberId).collect(Collectors.toSet());
        Set<MemberId> pendingInvitees = getPendingInvitations().stream().map(Invitation::getInvitedMember)
                .collect(Collectors.toSet());
        registerEvent(new FreeGroupDeletedEvent(id, getName(), actor, getOwners(), members, pendingInvitees));
    }

    public List<Invitation> getPendingInvitations() {
        return invitations.stream()
                .filter(Invitation::isPending)
                .toList();
    }

    public Set<Invitation> getInvitations() {
        return Collections.unmodifiableSet(invitations);
    }

    public boolean isInvitedMember(MemberId memberId) {
        return invitations.stream().anyMatch(inv -> inv.isForMember(memberId));
    }

    public boolean isInvitedMember(MemberId memberId, InvitationId invitationId) {
        return invitations.stream()
                .filter(inv -> inv.getId().equals(invitationId))
                .anyMatch(inv -> inv.isForMember(memberId));
    }

    /**
     * Everyone an invitation to this group would be rejected for: members, owners and the invitees of pending
     * invitations from any inviter.
     */
    public Set<MemberId> nonInvitable() {
        return Stream.of(
                        getOwners().stream(),
                        getMembers().stream().map(GroupMembership::memberId),
                        getPendingInvitations().stream().map(Invitation::getInvitedMember))
                .flatMap(Function.identity())
                .collect(Collectors.toUnmodifiableSet());
    }

    private void assertCanBeInvited(MemberId target) {
        Assert.notNull(target, "invitee is required");
        if (hasMember(target) || isOwner(target)) {
            throw new CannotInviteExistingMemberException(target, getName());
        }
        boolean pendingAlreadyExists = invitations.stream()
                .anyMatch(inv -> inv.isForMember(target) && inv.isPending());
        if (pendingAlreadyExists) {
            throw new DuplicatePendingInvitationException(target, getName());
        }
    }

    private Invitation findPendingInvitation(InvitationId invitationId) {
        return invitations.stream()
                .filter(inv -> inv.getId().equals(invitationId) && inv.isPending())
                .findFirst()
                .orElseThrow(() -> new InvitationNotFoundException(invitationId));
    }
}
