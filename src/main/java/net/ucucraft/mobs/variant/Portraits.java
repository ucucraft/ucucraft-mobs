package net.ucucraft.mobs.variant;

import java.math.BigDecimal;
import java.math.MathContext;

/** The text of the bestiary's pack files and numbers. Needs no server. */
final class Portraits {
    private Portraits() {}

    static String model(String texture, boolean big) {
        String scale = big ? "3.2" : "1";
        return "{\"gui_light\":\"front\",\"textures\":{\"particle\":\"" + texture + "\",\"face\":\"" + texture + "\"},"
                + "\"elements\":[{\"from\":[0,0,8],\"to\":[16,16,8],\"shade\":false,\"faces\":{\"south\":{\"uv\":[0,0,16,16],\"texture\":\"#face\",\"tintindex\":0}}}],"
                + "\"display\":{\"gui\":{\"scale\":[" + scale + "," + scale + "," + scale + "]}}}";
    }

    static String item(String model, boolean big) {
        return "{\"oversized_in_gui\":" + big + ",\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model
                + "\",\"tints\":[{\"type\":\"minecraft:custom_model_data\",\"index\":0,\"default\":16777215}]}}";
    }

    static String percent(double chance) {
        double shown = chance * 100;
        return (shown >= 10 ? String.valueOf(Math.round(shown)) : BigDecimal.valueOf(shown)
                .round(new MathContext(2)).stripTrailingZeros().toPlainString()) + "%";
    }
}
