package com.veloster.dashboard.theme;

import java.util.LinkedHashMap;
import java.util.Map;

/** Exercises independent inheritance without inspecting the displayed string. */
public final class TextStyleInheritanceTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        ThemeSpec theme = ThemeSpec.original();
        theme.commonTextStyle(new ThemeSpec.TextStyle("base", 400, 100));
        Map<String, ThemeSpec.TextStyle> styles = new LinkedHashMap<String, ThemeSpec.TextStyle>();
        styles.put("@scope:page", new ThemeSpec.TextStyle(null, 500, null));
        styles.put("@scope:card", new ThemeSpec.TextStyle(null, null, 120));
        styles.put("card.title", new ThemeSpec.TextStyle("title", null, null));
        theme.textStyles(styles);
        ThemeSpec.TextStyle title = theme.effectiveTextStyle("card.title", "page", "card");
        check("title".equals(title.fontId), "element font overrides common");
        check(title.weight == 500, "page weight remains inherited");
        check(title.sizeScale == 120, "card scale overrides common");
        ThemeSpec.TextStyle withoutCard = theme.effectiveTextStyle("card.title", "page");
        check(withoutCard.sizeScale == 100, "only explicitly supplied scopes apply");
        ThemeSpec.TextStyle other = theme.effectiveTextStyle("card.value", "page", "card");
        check("base".equals(other.fontId) && other.weight == 500 && other.sizeScale == 120,
                "another element inherits each property independently");
    }
}
