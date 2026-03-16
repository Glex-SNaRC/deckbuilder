package model;

import java.util.List;
import java.util.Map;
import zones.TradingRow;
import zones.Zone;

/**
 * Context passed to {@link model.effect.CardEffect#applyWithContext} so that
 * context-aware effects (class synergies, tribal synergies) can read and modify
 * per-player state beyond the resource pool.
 *
 * <p>{@code vulnerabilityTags} is the current player's live tag map —
 * mutating it (consuming a tag) is intentional.
 *
 * <p>{@code playedThisTurn} is the current player's live lastPlayedCards list,
 * including the card being played right now (added before effects run).
 *
 * <p>{@code tradingRow} is the shared shop trading row, used by UNRELIABLE
 * effects to apply the block/unblock mechanic. May be null for AI players
 * that do not have a shop reference wired in.
 *
 * <p>{@code landHand} is the current player's land hand zone, used by
 * LAND_SYNERGY building effects that consume land cards. May be null.
 */
public record PlayContext(
    ResourcePool          pool,
    Card                  cardBeingPlayed,
    Map<String, Integer>  vulnerabilityTags,
    List<Card>            playedThisTurn,
    TradingRow            tradingRow,
    Zone                  landHand,
    Object                owner
) {}
