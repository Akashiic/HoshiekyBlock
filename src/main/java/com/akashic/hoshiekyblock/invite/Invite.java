package com.akashic.hoshiekyblock.invite;

import java.util.UUID;

/**
 * An invitation waiting for the target's answer: to help on an island ({@code /ilha adicionar}) or, with
 * {@code team}, to join its team ({@code /ilha time add}).
 */
public record Invite(UUID islandId, UUID inviter, String inviterName, UUID target, String targetName,
    long expiresAtMillis, boolean team) {

    public boolean expired(long nowMillis) {
        return nowMillis >= expiresAtMillis;
    }
}
