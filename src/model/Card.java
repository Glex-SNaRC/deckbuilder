package model;

import model.effect.CardEffect;
import zones.Zone;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Represents a single card instance in play.
 *
 * Stores immutable data (name, costs, effects, colour) plus two mutable
 * state fields: the current zone back-reference and face-up flag.
 */
public class Card {

    private final String id;
    private final String name;
    private final Cost   buyCost;    // cost to purchase from the market
    private final String type;
    private final String description;
    private final String imagePath;
    private final String color;
    private final List<CardEffect> effects;
    private final int    rank;
    private final String cardClass;
    private final String subclass;
    private final String clan;

    /** Land type requirements for building purchase (e.g. {"Plain": 1}). Null = none. */
    private final Map<String, Integer> landBuyCost;

    private final boolean traveler;
    private final boolean mercenary;
    private final boolean growth;

    private Zone    zone;
    private boolean faceUp;
    private boolean blocked        = false;
    private boolean activated      = false;
    private boolean weaponUpgraded = false;
    private Cost    playCost;   // mutable for Growth keyword
    private int     supply;     // mutable supply counter for Travelers

    public Card(String id, String name, Cost buyCost, Cost playCost,
                String type, String description, String imagePath, String color,
                List<CardEffect> effects, int rank, String cardClass, String subclass,
                String clan) {
        this(id, name, buyCost, playCost, type, description, imagePath, color,
             effects, rank, cardClass, subclass, clan, null, false, false, false, 0);
    }

    public Card(String id, String name, Cost buyCost, Cost playCost,
                String type, String description, String imagePath, String color,
                List<CardEffect> effects, int rank, String cardClass, String subclass,
                String clan, Map<String, Integer> landBuyCost) {
        this(id, name, buyCost, playCost, type, description, imagePath, color,
             effects, rank, cardClass, subclass, clan, landBuyCost, false, false, false, 0);
    }

    public Card(String id, String name, Cost buyCost, Cost playCost,
                String type, String description, String imagePath, String color,
                List<CardEffect> effects, int rank, String cardClass, String subclass,
                String clan, Map<String, Integer> landBuyCost,
                boolean traveler, boolean mercenary, boolean growth) {
        this(id, name, buyCost, playCost, type, description, imagePath, color,
             effects, rank, cardClass, subclass, clan, landBuyCost,
             traveler, mercenary, growth, 0);
    }

    public Card(String id, String name, Cost buyCost, Cost playCost,
                String type, String description, String imagePath, String color,
                List<CardEffect> effects, int rank, String cardClass, String subclass,
                String clan, Map<String, Integer> landBuyCost,
                boolean traveler, boolean mercenary, boolean growth, int supply) {
        this.id          = id;
        this.name        = name;
        this.buyCost     = buyCost  != null ? buyCost  : Cost.free();
        this.playCost    = playCost != null ? playCost : Cost.free();
        this.type        = type;
        this.description = description;
        this.imagePath   = imagePath;
        this.color       = color;
        this.effects     = effects != null
                ? Collections.unmodifiableList(effects)
                : Collections.emptyList();
        this.rank        = rank;
        this.cardClass   = cardClass;
        this.subclass    = subclass;
        this.clan        = clan;
        this.landBuyCost = landBuyCost;
        this.traveler    = traveler;
        this.mercenary   = mercenary;
        this.growth      = growth;
        this.supply      = supply;
        this.faceUp = false;
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String           getId()          { return id; }
    public String           getName()        { return name; }
    public Cost             getBuyCost()     { return buyCost; }
    public Cost             getPlayCost()    { return playCost; }
    public String           getType()        { return type; }
    public String           getDescription() { return description; }
    public String           getImagePath()   { return imagePath; }
    public String           getColor()       { return color; }
    public List<CardEffect> getEffects()     { return effects; }
    public int              getRank()        { return rank; }
    public String           getCardClass()   { return cardClass; }
    public String           getSubclass()    { return subclass; }
    public String           getClan()        { return clan; }
    public Map<String, Integer> getLandBuyCost() { return landBuyCost; }
    public boolean          isTraveler()     { return traveler; }
    public boolean          isMercenary()    { return mercenary; }
    public boolean          isGrowth()       { return growth; }
    public int              getSupply()      { return supply; }
    public void             setSupply(int s) { this.supply = s; }
    public boolean          isWeaponUpgraded()        { return weaponUpgraded; }
    public void             setWeaponUpgraded(boolean v) { this.weaponUpgraded = v; }
    public void             setPlayCost(Cost c) { this.playCost = c; }

    public Zone    getZone()             { return zone; }
    public void    setZone(Zone zone)    { this.zone = zone; }
    public boolean isFaceUp()            { return faceUp; }
    public void    setFaceUp(boolean v)  { this.faceUp = v; }
    public boolean isBlocked()           { return blocked; }
    public void    setBlocked(boolean v) { this.blocked = v; }
    public boolean isActivated()           { return activated; }
    public void    setActivated(boolean v) { this.activated = v; }

    @Override
    public String toString() {
        return name + " [" + type + ", buy=" + buyCost + ", play=" + playCost + "]";
    }
}
