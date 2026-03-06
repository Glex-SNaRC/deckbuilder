package model;

/**
 * The four resource types used in the game economy.
 * Each constant carries a localised display name and a CSS hex colour
 * used by the UI to tint cost badges and resource counters.
 */
public enum ResourceType {

    FOOD    ("Еда",       "#1d6320"),
    GOLD    ("Золото",   "#DAA520"),
    ATTACK  ("Атака",    "#C41E3A"),
    LABOR   ("Труд",     "#753b14"),
    THEFT   ("Кража",    "#c07c22"),
    CONTROL ("Контроль", "#7B68EE"),
    DEFENSE ("Защита",   "#4169E1");

    private final String displayName;
    private final String color;

    ResourceType(String displayName, String color) {
        this.displayName = displayName;
        this.color = color;
    }

    public String getDisplayName() { return displayName; }
    public String getColor()       { return color; }
}
