package model;

/**
 * The four resource types used in the game economy.
 * Each constant carries a localised display name and a CSS hex colour
 * used by the UI to tint cost badges and resource counters.
 */
public enum ResourceType {

    FOOD    ("Еда",       "#1d6320", true),
    GOLD    ("Золото",   "#DAA520", true),
    ATTACK  ("Атака",    "#C41E3A", true),
    LABOR   ("Труд",     "#753b14", true),
    THEFT   ("Кража",    "#c07c22", false),
    CONTROL ("Контроль", "#7B68EE", false),
    DEFENSE ("Защита",   "#4169E1", false);

    private final String  displayName;
    private final String  color;
    private final boolean canBeTribute;

    ResourceType(String displayName, String color, boolean canBeTribute) {
        this.displayName   = displayName;
        this.color         = color;
        this.canBeTribute  = canBeTribute;
    }

    public String  getDisplayName()   { return displayName; }
    public String  getColor()         { return color; }
    public boolean isCanBeTribute()   { return canBeTribute; }
}
