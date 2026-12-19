package net.ucucraft.mobs.lang;

public enum Msg {

    PREFIX("prefix"),

    RELOAD_SUCCESS("command.reload.success"),
    RELOAD_FAILED("command.reload.failed"),
    NO_PERMISSION("command.no-permission"),
    TEST_CHECK("command.test-check"),
    UNKNOWN_COMMAND("command.unknown"),
    HELP_HEADER("command.help.header"),
    HELP_INFO("command.help.info"),
    HELP_SWARM("command.help.swarm"),
    HELP_TEST("command.help.test"),
    HELP_PIRATES("command.help.pirates"),
    HELP_MOUNTS("command.help.mounts"),
    HELP_RELOAD("command.help.reload"),

    INFO_HEADER("command.info.header"),
    INFO_DIFFICULTY("command.info.difficulty"),
    INFO_TIER("command.info.tier"),
    INFO_METRIC("command.info.metric"),

    SWARM_FORCED("command.swarm.forced"),
    SWARM_NO_CLUSTER("command.swarm.no-cluster"),

    PIRATES_SLOOP("event.pirates.sloop"),
    PIRATES_BRIG("event.pirates.brig"),
    PIRATES_CUTTER("event.pirates.cutter"),
    PIRATES_LUGGER("event.pirates.lugger"),
    PIRATES_KETCH("event.pirates.ketch"),
    PIRATES_XEBEC("event.pirates.xebec"),
    PIRATES_WRAITH("event.pirates.wraith"),
    PIRATES_GALLEON("event.pirates.galleon"),
    PIRATES_RAM("event.pirates.ram"),
    PIRATES_CLEARED("event.pirates.cleared"),
    PIRATES_EMPTY("event.pirates.empty"),
    PIRATES_INFO("event.pirates.info"),
    PIRATES_USAGE("event.pirates.usage"),
    PIRATES_CLAIM("event.pirates.claim"),
    PIRATES_DISABLED("event.pirates.disabled"),
    PIRATES_PARTY("event.pirates.party"),
    PIRATES_COOLDOWN("event.pirates.cooldown"),
    PIRATES_CONFIRM("event.pirates.confirm"),
    PIRATES_MISSING("event.pirates.missing"),
    PIRATES_BLOCKED("event.pirates.blocked"),
    PIRATES_PROTECTED("event.pirates.protected"),
    PIRATES_WHEEL_LOCKED("event.pirates.wheel-locked"),
    PIRATES_STRUCTURE("event.pirates.structure"),
    PIRATES_FAILED("event.pirates.failed"),
    PIRATES_CAPTURED("event.pirates.captured"),
    PIRATES_MOORED("event.pirates.moored"),
    PIRATES_COFFER("event.pirates.coffer"),
    PIRATES_BAR("event.pirates.bar"),
    PIRATES_BAR_PLUNDER("event.pirates.bar-plunder"),
    PIRATES_SIGHTED("event.pirates.sighted"),
    PIRATES_BOARDING("event.pirates.boarding"),
    PIRATES_SNAPPED("event.pirates.snapped"),
    PIRATES_TAUNT("event.pirates.taunt"),
    PIRATES_BEATEN("event.pirates.beaten"),
    PIRATES_SUNK("event.pirates.sunk"),
    PIRATES_GONE("event.pirates.gone"),
    PIRATES_FLEES("event.pirates.flees"),
    PIRATES_MENDS("event.pirates.mends"),
    PIRATES_CORNERED("event.pirates.cornered"),
    PIRATES_LOCKED("event.pirates.locked"),
    PIRATES_NEED_SHIP("event.pirates.need-ship"),
    PIRATES_NO_ROOM("event.pirates.no-room"),
    PIRATES_OFF("event.pirates.off"),
    DROP_ARTIFACT_NAME("drops.artifact.name"),
    DROP_BOW_NAME("drops.artifact.bow"),
    DROP_ORIGIN("drops.artifact.origin"),
    DROP_STORIED("drops.artifact.storied"),
    DROP_PERK_SWORD("drops.perk.sword"),
    DROP_PERK_AXE("drops.perk.axe"),
    DROP_PERK_PICKAXE("drops.perk.pickaxe"),
    DROP_PERK_SHOVEL("drops.perk.shovel"),
    DROP_PERK_HOE("drops.perk.hoe"),
    DROP_PERK_SPEAR("drops.perk.spear"),
    DROP_PERK_BOW("drops.perk.bow"),
    DROP_PERK_SHIELD("drops.perk.shield"),
    DROP_SALVAGED("drops.salvaged"),
    DROP_PROSPECT("drops.prospect"),
    DROP_PROSPECT_NONE("drops.prospect-none"),
    MOUNT_NO_WATER("mount.no-water"),
    MOUNT_NO_ROOM("mount.no-room");

    private final String path;

    Msg(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }
}
