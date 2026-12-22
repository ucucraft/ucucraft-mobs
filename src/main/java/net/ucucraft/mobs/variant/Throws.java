package net.ucucraft.mobs.variant;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Clumps of sand, ice or embers. A hit deals the thrower's attack damage, so difficulty scaling applies. */
final class Throws implements Listener {
    private static final String TAG = "ucm_throw";
    /** Extra tags: a web, and a hit that counts for a percentage of the thrower's damage. */
    static final String WEB = "ucm_web", SHARE = "ucm_share_";
    /** Thrown from the water at a person. It never counts against a hull. */
    static final String SEA = "ucm_sea";
    /** For looks only. Whoever threw it settles the hit. */
    static final String SHOW = "ucm_show";

    static Snowball launch(LivingEntity shooter, Location from, Vector velocity, ItemStack look) {
        return from.getWorld().spawn(from, Snowball.class, ball -> {
            ball.setShooter(shooter);
            ball.setItem(look);
            ball.setVelocity(velocity);
            ball.setPersistent(false);
            ball.addScoreboardTag(TAG);
        });
    }

    static Material matter(String slug) {
        return switch (slug) {
            case "dune_zephyr" -> Material.SAND;
            case "simoom" -> Material.SANDSTONE;
            case "gale_sprite" -> Material.WIND_CHARGE;
            case "petal_zephyr" -> Material.PINK_PETALS;
            case "rime_sprite" -> Material.PACKED_ICE;
            case "cinder_wraith" -> Material.MAGMA_BLOCK;
            case "mirage_flame" -> Material.FIRE_CHARGE;
            case "spindrift" -> Material.PRISMARINE_SHARD;
            case "aurora_veil" -> Material.AMETHYST_SHARD;
            default -> Material.SNOWBALL;
        };
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball ball) || !ball.getScoreboardTags().contains(TAG)) return;
        // Even a harmless snowball shoves whom it hits, and a ship's colliders would stop a shot from the water.
        if (event.getHitEntity() != null && (ball.getScoreboardTags().contains(SHOW)
                || ball.getScoreboardTags().contains(SEA) && !(event.getHitEntity() instanceof Player))) {
            event.setCancelled(true);
            return;
        }
        ball.getWorld().spawnParticle(Particle.ITEM, ball.getLocation(), 14, .15, .15, .15, .08, ball.getItem());
        if (event.getHitEntity() instanceof LivingEntity victim && ball.getShooter() instanceof LivingEntity shooter && victim != shooter) {
            // A serpent's deck shot may miss into a ship collider. Only its announced slam hurts a hull.
            if (shooter instanceof org.bukkit.entity.Dolphin && !(victim instanceof Player)) return;
            var power = shooter.getAttribute(Attribute.ATTACK_DAMAGE);
            double share = ball.getScoreboardTags().stream().filter(t -> t.startsWith(SHARE)).findFirst().map(t -> Integer.parseInt(t.substring(SHARE.length())) / 100.0).orElse(1.0);
            victim.damage((power == null ? 3 : power.getValue()) * share, shooter);
            if (ball.getScoreboardTags().contains(WEB) && !(victim instanceof Player player && player.isBlocking())) {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 4));
                victim.getWorld().spawnParticle(Particle.ITEM_COBWEB, victim.getLocation().add(0, .8, 0), 40, .4, .6, .4, .02);
            }
        }
    }
}
