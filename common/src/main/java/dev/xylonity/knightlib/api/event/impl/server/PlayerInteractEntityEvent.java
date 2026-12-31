package dev.xylonity.knightlib.api.event.impl.server;

import dev.xylonity.knightlib.api.event.KnightLibEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fired on both sides when a player right clicks an entity, before the entity and the held item react. Cancelling it skips
 * both, and must be done on both sides.
 *
 * Armor stands don't fire it, as they handle the click on their own
 */
public class PlayerInteractEntityEvent extends KnightLibEvent {

    private final Player player;
    private final Entity target;
    private final InteractionHand hand;
    private InteractionResult result = InteractionResult.CONSUME;

    private boolean cancelled;

    public PlayerInteractEntityEvent(Player player, Entity target, InteractionHand hand) {
        this.player = player;
        this.target = target;
        this.hand = hand;
    }

    public Player getPlayer() {
        return player;
    }

    public Entity getTarget() {
        return target;
    }

    public InteractionHand getHand() {
        return hand;
    }

    public ItemStack getItem() {
        return player.getItemInHand(hand);
    }

    /**
     * Uses the held item on the entity right away, cancelling the event if the item did something
     */
    public void prioritizeItem() {
        if (!(target instanceof LivingEntity living)) {
            return;
        }

        final ItemStack item = getItem();
        final int count = item.getCount();
        final InteractionResult itemResult = item.interactLivingEntity(player, living, hand);
        if (itemResult.consumesAction()) {
            if (player.getAbilities().instabuild) {
                item.setCount(count);
            }

            result = itemResult;
            cancelled = true;
        }

    }

    public InteractionResult getResult() {
        return result;
    }

    /**
     * What the click returns when cancelled
     * By default it counts as handled without swinging the arm
     */
    public void setResult(InteractionResult result) {
        this.result = result;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

}
