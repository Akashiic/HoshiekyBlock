package com.akashic.hoshiekyblock.blueprint;

import java.util.Locale;

/** An item of the starting chest: written {@code NAME}, {@code NAME:data}, {@code NAME amount} or {@code NAME:data amount}. */
public record ItemSpec(String material, int data, int amount) {

    public ItemSpec {
        if (material == null || material.isBlank()) {
            throw new IllegalArgumentException("item vazio");
        }
        if (data < 0 || data > Short.MAX_VALUE) {
            throw new IllegalArgumentException("data inválido: " + data);
        }
        if (amount < 1 || amount > 64) {
            throw new IllegalArgumentException("quantidade deve estar entre 1 e 64: " + amount);
        }
        material = material.trim().toUpperCase(Locale.ROOT);
    }

    public static ItemSpec parse(String text) {
        String[] parts = text.trim().split("\\s+");
        if (parts.length == 0 || parts.length > 2 || parts[0].isEmpty()) {
            throw new IllegalArgumentException("item inválido: '" + text + "' (use NOME[:data] [quantidade])");
        }
        int amount = 1;
        if (parts.length == 2) {
            try {
                amount = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("quantidade inválida em '" + text + "'");
            }
        }
        String name = parts[0];
        int data = 0;
        int colon = name.lastIndexOf(':');
        if (colon >= 0) {
            try {
                data = Integer.parseInt(name.substring(colon + 1));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("data inválido em '" + text + "'");
            }
            name = name.substring(0, colon);
        }
        return new ItemSpec(name, data, amount);
    }
}
