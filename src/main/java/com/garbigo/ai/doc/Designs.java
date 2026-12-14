package com.garbigo.ai.doc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The looks a person can pick from, or describe. The first six match the export themes in the Garbigo app. */
public final class Designs {

    /** One look, before any of the person's changes are applied. */
    public record Preset(String id, String name, String description, int accent, String layout, String tableLook,
                         String font, boolean zebra, boolean dark, int ink, int muted, int rule, int paper) {
    }

    private static final int INK = 0x1F2430;
    private static final int MUTED = 0x6B7280;
    private static final int RULE = 0xD9DCE3;
    private static final int WHITE = 0xFFFFFF;

    private static final List<Preset> PRESETS = List.of(
            new Preset("garbigo", "Garbigo", "Green band with the brand colours. The everyday choice.",
                    0x0E5A3A, Design.BAND, Design.FILLED, "sans", true, false, INK, MUTED, RULE, WHITE),
            new Preset("classic", "Classic", "Centred title, serif letters and plain lines. Prints well in black and white.",
                    0x1B2A41, Design.CENTERED, Design.RULED, "serif", false, false, INK, MUTED, RULE, WHITE),
            new Preset("modern", "Modern", "Indigo band, filled header and soft stripes.",
                    0x3F4BC4, Design.BAND, Design.FILLED, "sans", true, false, INK, MUTED, RULE, WHITE),
            new Preset("minimal", "Minimal", "Lots of white, thin grey lines, one quiet accent.",
                    0x475569, Design.PLAIN, Design.RULED, "sans", false, false, INK, MUTED, RULE, WHITE),
            new Preset("ledger", "Ledger", "Accounting style with a full grid and a pale green tint. Good for statements.",
                    0x1E6B4F, Design.PLAIN, Design.GRID, "serif", true, false, INK, MUTED, 0xC9D6CF, WHITE),
            new Preset("bold", "Bold", "Strong orange band and a heavy grid. Hard to miss.",
                    0xC2410C, Design.BAND, Design.GRID, "sans", false, false, INK, MUTED, RULE, WHITE),
            new Preset("ocean", "Ocean", "Deep teal band with calm blue-green stripes.",
                    0x0E7490, Design.BAND, Design.FILLED, "sans", true, false, INK, MUTED, RULE, WHITE),
            new Preset("sunrise", "Sunrise", "Warm amber heading over a clean white page.",
                    0xD97706, Design.PLAIN, Design.FILLED, "sans", true, false, INK, MUTED, RULE, WHITE),
            new Preset("midnight", "Midnight", "A dark page with a bright blue accent. Easy on the eyes on screen.",
                    0x38BDF8, Design.BAND, Design.FILLED, "sans", true, true, 0xE8ECF1, 0x9AA6B2, 0x2B3540, 0x10151C),
            new Preset("terminal", "Terminal", "Monospaced letters, dark page and a green glow. For logs and technical reports.",
                    0x22C55E, Design.PLAIN, Design.RULED, "mono", false, true, 0xD6F5DE, 0x7FA58B, 0x24382B, 0x0B120E));

    private Designs() {
    }

    public static List<Preset> presets() {
        return PRESETS;
    }

    public static Optional<Preset> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        String key = id.strip().toLowerCase(Locale.ROOT);
        return PRESETS.stream().filter(p -> p.id().equals(key)).findFirst();
    }

    /**
     * A design from a preset id and optional changes. An unknown id falls back to Garbigo. Changes are the fields of
     * {@link Design#with}: accent, font, layout, tableLook, zebra, orientation, cover, pageNumbers, footer and brand.
     */
    public static Design resolve(String themeId, Map<String, Object> changes, String defaultBrand, String defaultFooter) {
        Preset p = find(themeId).orElse(PRESETS.get(0));
        Design base = new Design(p.id(), p.name(), p.accent(), p.layout(), p.tableLook(), p.font(), p.zebra(), p.dark(),
                "portrait", false, true, defaultFooter == null ? "" : defaultFooter,
                defaultBrand == null || defaultBrand.isBlank() ? "Garbigo" : defaultBrand,
                p.ink(), p.muted(), p.rule(), p.paper());
        return base.with(changes);
    }

    /** What the model and the app need to offer the choices. */
    public static List<Map<String, Object>> describe() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Preset p : PRESETS) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.id());
            m.put("name", p.name());
            m.put("description", p.description());
            m.put("accent", Design.hex(p.accent()));
            m.put("layout", p.layout());
            m.put("tableLook", p.tableLook());
            m.put("font", p.font());
            m.put("dark", p.dark());
            m.put("paper", Design.hex(p.paper()));
            out.add(m);
        }
        return out;
    }
}
