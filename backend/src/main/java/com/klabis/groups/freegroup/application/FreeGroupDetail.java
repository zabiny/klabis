package com.klabis.groups.freegroup.application;

import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.Invitation;

import java.util.List;

/**
 * @param viewerIsOwner      the viewer holds {@code GROUPS:OWNER} over the group
 * @param pendingInvitations the pending invitations the viewer may see; empty unless they may invite into the group
 */
public record FreeGroupDetail(FreeGroup group, boolean viewerIsOwner, List<Invitation> pendingInvitations) {
}
