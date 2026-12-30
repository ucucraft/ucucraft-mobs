package net.ucucraft.mobs.swarm;

import net.ucucraft.mobs.mob.MobTags;
import net.ucucraft.mobs.reward.RewardService;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.entity.Spider;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;

/** Hands out a band mob's reward table to its killer when it dies, and keeps band spiders on the hunt in daylight. */
public final class SwarmDeathListener implements Listener {

    private final MobTags tags;
    private final RewardService rewards;

    public SwarmDeathListener(MobTags tags, RewardService rewards) {
        this.tags = tags;
        this.rewards = rewards;
    }

    /** Spiders lose interest in bright light. Those of a war band came for these players and stay with them. */
    @EventHandler(ignoreCancelled = true)
    public void onLoseInterest(EntityTargetEvent event) {
        if (event.getTarget() != null || event.getReason() != EntityTargetEvent.TargetReason.FORGOT_TARGET
                || !(event.getEntity() instanceof Spider spider) || tags.origin(spider) != MobTags.Origin.SWARM
                || !(spider.getTarget() instanceof Player prey) || !prey.isOnline() || prey.isDead()
                || prey.getGameMode() != GameMode.SURVIVAL && prey.getGameMode() != GameMode.ADVENTURE
                || prey.getWorld() != spider.getWorld() || prey.getLocation().distanceSquared(spider.getLocation()) > 40 * 40) return;
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        String table = tags.rewardTable(event.getEntity());
        if (table == null) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer != null) rewards.give(table, event.getEntity().getLocation(), killer, tags.difficulty(event.getEntity()));
    }
}
