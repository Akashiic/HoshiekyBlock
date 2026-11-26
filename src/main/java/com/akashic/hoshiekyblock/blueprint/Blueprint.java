package com.akashic.hoshiekyblock.blueprint;

import java.util.List;
import java.util.Optional;

/**
 * An island model, read from {@code modelos/<id>.yml}. Offsets are relative to the island's center column and its
 * surface ({@code dy = 0}).
 *
 * @param id         file name without {@code .yml}
 * @param name       name shown to players
 * @param blocks     every non-air block, sorted bottom to top (the order they are built in)
 * @param home       where players arrive (feet position), when the model marks it with {@code @}
 * @param homeYaw    the direction players face on arrival
 * @param chestItems what goes in the first chest
 * @param reach      largest {@code |dx|} or {@code |dz|}: the model fits a protection radius of at least this
 */
public record Blueprint(String id, String name, List<BlockPlacement> blocks, Optional<Offset> home, float homeYaw,
    List<ItemSpec> chestItems, int reach) {

    public Blueprint {
        blocks = List.copyOf(blocks);
        chestItems = List.copyOf(chestItems);
    }

    /** The first chest of the model, if it has one. */
    public Optional<BlockPlacement> chest() {
        return blocks.stream().filter(b -> b.block().isChest()).findFirst();
    }

    /** A position relative to the island's center column and surface. */
    public record Offset(int dx, int dy, int dz) {}
}
