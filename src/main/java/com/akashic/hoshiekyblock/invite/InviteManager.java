package com.akashic.hoshiekyblock.invite;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Pending invitations, one per invited player (a newer one replaces the older). Each expires on its own timer and
 * reports the expiry through the callback given to {@link #put}. Server thread only.
 */
public final class InviteManager {

    private final Plugin plugin;
    private final Map<UUID, Pending> byTarget = new HashMap<>();

    private record Pending(Invite invite, BukkitTask timer) {}

    public InviteManager(Plugin plugin) {
        this.plugin = plugin;
    }

    /** Stores the invite, replacing any other for the same target, and arms its expiry. */
    public void put(Invite invite, Consumer<Invite> onExpire) {
        remove(invite.target());
        long ticks = Math.max(1, (invite.expiresAtMillis() - System.currentTimeMillis()) / 50);
        BukkitTask timer = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Pending pending = byTarget.get(invite.target());
            if (pending != null && pending.invite() == invite) {
                byTarget.remove(invite.target());
                onExpire.accept(invite);
            }
        }, ticks);
        byTarget.put(invite.target(), new Pending(invite, timer));
    }

    /** The target's pending invite, if it has not expired. */
    public Invite get(UUID target) {
        Pending pending = byTarget.get(target);
        if (pending == null) {
            return null;
        }
        if (pending.invite().expired(System.currentTimeMillis())) {
            remove(target);
            return null;
        }
        return pending.invite();
    }

    /** Takes the target's invite out (answered or withdrawn). */
    public Invite remove(UUID target) {
        Pending pending = byTarget.remove(target);
        if (pending == null) {
            return null;
        }
        pending.timer().cancel();
        return pending.invite();
    }

    /** Drops every invite sent for an island. */
    public void removeForIsland(UUID islandId) {
        Iterator<Pending> it = byTarget.values().iterator();
        while (it.hasNext()) {
            Pending pending = it.next();
            if (pending.invite().islandId().equals(islandId)) {
                pending.timer().cancel();
                it.remove();
            }
        }
    }

    /** Invites of an island still waiting for an answer. */
    public int pendingFor(UUID islandId) {
        long now = System.currentTimeMillis();
        int count = 0;
        for (Pending pending : byTarget.values()) {
            if (pending.invite().islandId().equals(islandId) && !pending.invite().expired(now)) {
                count++;
            }
        }
        return count;
    }

    public void clear() {
        for (Pending pending : byTarget.values()) {
            pending.timer().cancel();
        }
        byTarget.clear();
    }
}
