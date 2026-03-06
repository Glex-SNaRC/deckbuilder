package model.effect;

import model.Card;
import model.PlayContext;
import model.ResourcePool;
import zones.TradingRow;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Ненадёжный эффект преступных карт.
 *
 * При применении выбирается случайная карта в торговом ряду:
 * <ul>
 *   <li>Если карта <b>не заблокирована</b> — внутренний эффект срабатывает,
 *       карта блокируется (показывается рубашкой вверх и недоступна для покупки).</li>
 *   <li>Если карта <b>заблокирована</b> — эффект не срабатывает,
 *       карта разблокируется.</li>
 * </ul>
 *
 * Если торговый ряд пуст или не передан — эффект не срабатывает.
 *
 * JSON format:
 * <pre>
 * {"type": "UNRELIABLE", "chance": 75, "effect": { ...inner effect... }}
 * </pre>
 * Поле {@code chance} сохранено для обратной совместимости с JSON, но не используется.
 */
public class UnreliableEffect implements CardEffect {

    private final CardEffect inner;

    public UnreliableEffect(CardEffect inner, double chance) {
        this.inner = inner;
    }

    @Override
    public void apply(ResourcePool pool) {
        // No-op without context: trading row not available
    }

    @Override
    public void applyWithContext(PlayContext ctx) {
        TradingRow row = ctx.tradingRow();
        if (row == null) return;

        List<Card> cards = new ArrayList<>(row.getCards());
        if (cards.isEmpty()) return;

        Card target = cards.get(new Random().nextInt(cards.size()));

        if (target.isBlocked()) {
            // Заблокирована → разблокировать, эффект не срабатывает
            target.setBlocked(false);
        } else {
            // Не заблокирована → эффект срабатывает, затем блокируем
            inner.applyWithContext(ctx);
            target.setBlocked(true);
        }

        row.notifyCardStateChanged();
    }

    @Override
    public String describe() {
        return inner.describe() + ", Ненадёжный (блокирует карту в магазине)";
    }
}
