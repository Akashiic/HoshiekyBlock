package com.akashic.hoshiekyblock.invite;

import java.util.UUID;

/** An invitation to join an island's team, waiting for the target's answer. */
public record Invite(UUID islandId, UUID inviter, String inviterName, UUID target, String targetName,
    long expiresAtMillis) {

    public boolean expired(long nowMillis) {
        return nowMillis >= expiresAtMillis;
    }
}
