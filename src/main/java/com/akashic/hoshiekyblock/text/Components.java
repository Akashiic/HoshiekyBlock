package com.akashic.hoshiekyblock.text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;

/** Chat components (clickable, with hover text) built from legacy-colored strings; 1.7.10 clients show both. */
public final class Components {

    private Components() {}

    public static BaseComponent[] legacy(String text) {
        return TextComponent.fromLegacyText(text);
    }

    /** Text that runs ({@code run = true}) or suggests a command when clicked, with a tooltip. */
    public static BaseComponent[] button(String text, String hover, String command, boolean run) {
        BaseComponent[] parts = TextComponent.fromLegacyText(text);
        ClickEvent click = new ClickEvent(run ? ClickEvent.Action.RUN_COMMAND : ClickEvent.Action.SUGGEST_COMMAND,
            command);
        HoverEvent tip = hover == null || hover.isEmpty() ? null
            : new HoverEvent(HoverEvent.Action.SHOW_TEXT, TextComponent.fromLegacyText(hover));
        for (BaseComponent part : parts) {
            part.setClickEvent(click);
            if (tip != null) {
                part.setHoverEvent(tip);
            }
        }
        return parts;
    }

    public static BaseComponent[] join(BaseComponent[]... pieces) {
        List<BaseComponent> all = new ArrayList<>();
        for (BaseComponent[] piece : pieces) {
            Collections.addAll(all, piece);
        }
        return all.toArray(new BaseComponent[0]);
    }
}
