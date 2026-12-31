package net.ucucraft.mobs.pirate;

import net.ucucraft.mobs.difficulty.DifficultyService;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import net.ucucraft.mobs.reward.RewardService;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.*;

/** Roll only at the outcome. From then on the shared slots are the entire balance. */
final class Hoard {
    final Set<UUID> party;
    private final RewardService rewards;
    private final DifficultyService difficulty;
    private final boolean bonus;
    private Inventory chest;

    Hoard(Set<UUID> party, RewardService rewards, DifficultyService difficulty, boolean bonus) {
        this.party = party;
        this.rewards = rewards;
        this.difficulty = difficulty;
        this.bonus = bonus;
    }

    void roll(Vessel ship, String kind, LangManager lang, boolean won) {
        Location at = ship.at(ship.plan.coffer);
        List<Player> present = party.stream().map(Bukkit::getPlayer).filter(p -> p != null && p.getWorld() == ship.world)
                .sorted(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(at))).toList();
        Player victor = won && !present.isEmpty() ? present.getFirst() : null;
        double score = present.stream().mapToDouble(difficulty::playerScore).average().orElseGet(() -> difficulty.localDifficulty(at));
        var payouts = new ArrayList<Runnable>();
        var items = rewards.roll("pirate-" + kind, victor, score, payouts);
        if (bonus && won) items.addAll(rewards.roll("pirate-flag", victor, score, payouts));
        Collections.shuffle(items);
        if (!won) {
            int taken = 0;
            for (ItemStack stack : items) {
                // Books come through a sinking whole: they are what people hunt the ships for.
                int keep = stack.getType() == Material.ENCHANTED_BOOK ? stack.getAmount() : salvage(taken, stack.getAmount());
                taken += stack.getAmount();
                if (keep > 0) floatUp(ship, stack.asQuantity(keep));
            }
            return;
        }
        chest = Bukkit.createInventory(null, 27, lang.render(Msg.PIRATES_COFFER));
        for (ItemStack stack : items)
            for (ItemStack extra : chest.addItem(stack).values()) floatUp(ship, extra);
        for (Runnable pay : payouts) {
            try {
                pay.run();
            } catch (RuntimeException bad) {
                Bukkit.getLogger().warning("Pirate reward command failed: " + bad);
            }
        }
    }

    /** Carry odd units between stacks so a pile of singletons also loses half. */
    static int salvage(int previous, int amount) { return (amount + (previous & 1)) / 2; }

    void open(Player player) {
        if (chest == null || player.getOpenInventory().getTopInventory().equals(chest)) return;
        player.openInventory(chest);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 1, .9f);
    }

    void close() {
        if (chest != null) for (var viewer : List.copyOf(chest.getViewers())) viewer.closeInventory();
    }

    void copyTo(Inventory aboard) {
        close();
        for (int i = 0; i < chest.getSize(); i++) {
            ItemStack item = chest.getItem(i);
            if (item != null) aboard.setItem(i, item.clone());
        }
    }

    void transferred() { chest = null; }

    void spill(Vessel ship) {
        if (chest == null) return;
        close();
        for (int i = 0; i < chest.getSize(); i++) {
            ItemStack item = chest.getItem(i);
            if (item == null || item.isEmpty()) continue;
            chest.setItem(i, null);
            floatUp(ship, item);
        }
        chest = null;
    }

    private static void floatUp(Vessel ship, ItemStack item) {
        Location at = ship.toWorld(ship.plan.beam + 1.5, 0, 0).toLocation(ship.world);
        at.setY(ship.world.getSeaLevel() + .35);
        ship.world.dropItem(at, item, drop -> {
            drop.setGlowing(true);
            drop.setVelocity(new Vector(0, .12, 0));
        });
    }
}
