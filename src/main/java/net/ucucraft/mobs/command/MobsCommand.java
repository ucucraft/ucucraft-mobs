package net.ucucraft.mobs.command;

import java.util.List;
import java.util.stream.Stream;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.tag.resolver.Formatter;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.ucucraft.mobs.companion.Stables;
import net.ucucraft.mobs.difficulty.DifficultyService;
import net.ucucraft.mobs.difficulty.DifficultyTier;
import net.ucucraft.mobs.lang.LangManager;
import net.ucucraft.mobs.lang.Msg;
import net.ucucraft.mobs.pirate.Pirates;
import net.ucucraft.mobs.swarm.SwarmService;
import net.ucucraft.mobs.variant.MobShowcase;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /mobs reload|info|swarm|invasion|test|pirates|mounts}. */
@SuppressWarnings("UnstableApiUsage")
public final class MobsCommand implements BasicCommand {

    private final LangManager lang;
    private final DifficultyService difficulty;
    private final SwarmService swarm;
    private final Runnable reload;
    private final MobShowcase showcase;
    /** Null without BlockShips. */
    private final Pirates pirates;
    private final Stables stables;
    private final net.ucucraft.mobs.swarm.Invasions invasions;

    public MobsCommand(LangManager lang, DifficultyService difficulty, SwarmService swarm, MobShowcase showcase, Pirates pirates, Stables stables,
                       net.ucucraft.mobs.swarm.Invasions invasions, Runnable reload) {
        this.invasions = invasions;
        this.lang = lang;
        this.difficulty = difficulty;
        this.swarm = swarm;
        this.reload = reload;
        this.showcase = showcase;
        this.pirates = pirates;
        this.stables = stables;
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, @NotNull String[] args) {
        CommandSender sender = source.getSender();
        String sub = args.length == 0 ? "help" : args[0].toLowerCase();
        switch (sub) {
            case "help" -> help(sender);
            case "reload" -> reload(sender);
            case "info" -> info(sender);
            case "swarm" -> swarm(sender);
            case "invasion" -> invasion(sender, args);
            case "test" -> {
                if (sender.hasPermission("ucucraft.mobs.admin.test")) showcase.execute(sender, args, lang);
                else lang.send(sender, Msg.NO_PERMISSION);
            }
            case "pirates" -> {
                if (!sender.hasPermission("ucucraft.mobs.admin.test")) lang.send(sender, Msg.NO_PERMISSION);
                else if (pirates == null) lang.send(sender, Msg.PIRATES_OFF);
                else pirates.command(sender, args);
            }
            case "mounts" -> {
                if (sender.hasPermission("ucucraft.mobs.admin.test")) stables.command(sender, args);
                else lang.send(sender, Msg.NO_PERMISSION);
            }
            default -> lang.send(sender, Msg.UNKNOWN_COMMAND);
        }
    }

    @Override
    public @NotNull java.util.Collection<String> suggest(@NotNull CommandSourceStack source, @NotNull String[] args) {
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase();
            return Stream.of("help", "info", "swarm", "invasion", "test", "pirates", "mounts", "reload")
                    .filter(s -> !List.of("test", "pirates", "mounts").contains(s) || source.getSender().hasPermission("ucucraft.mobs.admin.test"))
                    .filter(s -> s.startsWith(prefix)).toList();
        }
        if (args[0].equalsIgnoreCase("test") && source.getSender().hasPermission("ucucraft.mobs.admin.test")) {
            return showcase.suggest(args);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("invasion")) {
            return invasions.themes().stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("pirates") && source.getSender().hasPermission("ucucraft.mobs.admin.test")) {
            return Stream.concat(Pirates.KINDS.stream(), source.getSender().isOp() ? Stream.of("info", "clear", "win") : Stream.of("info", "clear")).filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("mounts") && source.getSender().hasPermission("ucucraft.mobs.admin.test")) {
            return Stream.concat(stables.kinds().stream(), Stables.ORDERS.stream()).filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }

    @Override
    public boolean canUse(@NotNull CommandSender sender) {
        return sender.hasPermission("ucucraft.mobs.admin");
    }

    private void help(CommandSender sender) {
        lang.send(sender, Msg.HELP_HEADER);
        lang.sendRaw(sender, Msg.HELP_INFO);
        lang.sendRaw(sender, Msg.HELP_SWARM);
        lang.sendRaw(sender, Msg.HELP_INVASION);
        if (sender.hasPermission("ucucraft.mobs.admin.test")) {
            lang.sendRaw(sender, Msg.HELP_TEST);
            lang.sendRaw(sender, Msg.HELP_PIRATES);
            lang.sendRaw(sender, Msg.HELP_MOUNTS);
        }
        lang.sendRaw(sender, Msg.HELP_RELOAD);
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission("ucucraft.mobs.admin.reload")) {
            lang.send(sender, Msg.NO_PERMISSION);
            return;
        }
        try {
            reload.run();
            lang.send(sender, Msg.RELOAD_SUCCESS);
        } catch (RuntimeException e) {
            lang.send(sender, Msg.RELOAD_FAILED);
        }
    }

    private void info(CommandSender sender) {
        if (!sender.hasPermission("ucucraft.mobs.admin.info")) {
            lang.send(sender, Msg.NO_PERMISSION);
            return;
        }
        if (!(sender instanceof Player player)) {
            return;
        }
        double local = difficulty.localDifficulty(player.getLocation());
        DifficultyTier tier = difficulty.tierFor(local);
        lang.send(player, Msg.INFO_HEADER);
        lang.sendRaw(player, Msg.INFO_DIFFICULTY, Formatter.number("value", local));
        lang.sendRaw(player, Msg.INFO_TIER, Placeholder.unparsed("tier", tier != null ? tier.id() : "-"));
        lang.sendRaw(player, Msg.INFO_METRIC, Formatter.number("value", difficulty.playerScore(player)));
    }

    private void invasion(CommandSender sender, String[] args) {
        if (!sender.hasPermission("ucucraft.mobs.admin.swarm")) {
            lang.send(sender, Msg.NO_PERMISSION);
            return;
        }
        if (!(sender instanceof Player player)) return;
        String theme = args.length > 1 ? args[1].toLowerCase() : null;
        boolean known = theme == null || invasions.themes().contains(theme);
        lang.send(sender, known && invasions.force(player, theme) ? Msg.INVASION_FORCED : Msg.INVASION_REFUSED);
    }

    private void swarm(CommandSender sender) {
        if (!sender.hasPermission("ucucraft.mobs.admin.swarm")) {
            lang.send(sender, Msg.NO_PERMISSION);
            return;
        }
        if (!(sender instanceof Player player)) {
            return;
        }
        lang.send(sender, swarm.forceAt(player) ? Msg.SWARM_FORCED : Msg.SWARM_NO_CLUSTER);
    }
}
