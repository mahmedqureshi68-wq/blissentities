package com.blissroles;

import com.blissroles.Data.Member;
import com.blissroles.Data.Role;
import com.blissroles.mixin.SourceAccessor;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class BlissRoles implements ModInitializer {
    private static Data data = new Data();
    private static int ticks;

    public static boolean isRoleName(String name) {
        return data.members.values().stream().anyMatch(m -> m.name.equals(name));
    }

    private static Member member(ServerPlayer p) {
        return data.members.get(p.getUUID());
    }

    private static boolean has(CommandSourceStack src, Role role) {
        ServerPlayer p = src.getPlayer();
        return p != null && member(p) != null && member(p).role == role;
    }

    private static boolean isConsole(CommandSourceStack src) {
        return ((SourceAccessor) src).blissroles$source() == src.getServer();
    }

    @Override
    public void onInitialize() {
        data = Data.load();
        Wires.register();
        Powers.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> {
            dispatcher.register(literal("role").requires(BlissRoles::isConsole)
                    .then(literal("set").then(argument("player", EntityArgument.player())
                            .then(literal("manifestation").executes(c -> setRole(c.getSource(),
                                    EntityArgument.getPlayer(c, "player"), Role.MANIFESTATION)))
                            .then(literal("prophet").executes(c -> setRole(c.getSource(),
                                    EntityArgument.getPlayer(c, "player"), Role.PROPHET)))))
                    .then(literal("remove").then(argument("player", EntityArgument.player())
                            .executes(c -> removeRole(c.getSource(), EntityArgument.getPlayer(c, "player"))))));

            LiteralArgumentBuilder<CommandSourceStack> mani = literal("manifestation")
                    .requires(s -> has(s, Role.MANIFESTATION));
            mani.then(literal("msg").then(argument("player", EntityArgument.player())
                    .then(argument("text", StringArgumentType.greedyString()).executes(c -> {
                        ServerPlayer target = EntityArgument.getPlayer(c, "player");
                        target.displayClientMessage(Component.literal(
                                "§d" + StringArgumentType.getString(c, "text")), true);
                        return 1;
                    }))));
            mani.then(literal("select").then(argument("player", EntityArgument.player())
                    .executes(c -> select(c.getSource(), EntityArgument.getPlayer(c, "player"), true))));
            mani.then(literal("unselect").then(argument("player", EntityArgument.player())
                    .executes(c -> select(c.getSource(), EntityArgument.getPlayer(c, "player"), false))));
            addShared(mani, true);
            dispatcher.register(mani);

            LiteralArgumentBuilder<CommandSourceStack> prophet = literal("prophet")
                    .requires(s -> has(s, Role.PROPHET));
            prophet.then(literal("announcement").then(argument("text", StringArgumentType.greedyString())
                    .executes(c -> {
                        c.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                                "§f§l[Prophet] §r§f" + StringArgumentType.getString(c, "text")), false);
                        return 1;
                    })));
            addShared(prophet, false);
            dispatcher.register(prophet);
        });

        // Normal chat would reveal them, and breaks once they are off the tab list.
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) -> {
            if (member(sender) == null) return true;
            sender.displayClientMessage(Component.literal("Use your role commands to speak."), true);
            return false;
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            Member m = member(handler.getPlayer());
            if (m != null) server.getCommands().sendCommands(handler.getPlayer());
            server.execute(() -> hideFromTab(server));
        });

        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    /** form and give, which both roles have. */
    private static void addShared(LiteralArgumentBuilder<CommandSourceStack> root, boolean cursed) {
        root.then(literal("form").executes(c -> {
            Member m = member(c.getSource().getPlayerOrException());
            m.entityForm = !m.entityForm;
            data.save();
            boolean entity = m.entityForm;
            c.getSource().sendSuccess(() -> Component.literal(entity ? "Entity form" : "No ID"), false);
            return 1;
        }));
        root.then(literal("give").then(argument("player", EntityArgument.player())
                .then(argument("amount", IntegerArgumentType.integer(1, 64)).executes(c -> {
                    ServerPlayer target = EntityArgument.getPlayer(c, "player");
                    var stack = Wires.fragment(cursed, IntegerArgumentType.getInteger(c, "amount"));
                    if (!target.getInventory().add(stack)) target.drop(stack, false);
                    return 1;
                }))));
    }

    private static int select(CommandSourceStack src, ServerPlayer target, boolean add)
            throws CommandSyntaxException {
        Member m = member(src.getPlayerOrException());
        if (add) m.selected.add(target.getUUID());
        else m.selected.remove(target.getUUID());
        data.save();
        String name = target.getGameProfile().name();
        src.sendSuccess(() -> Component.literal((add ? "Selected " : "Unselected ") + name), false);
        return 1;
    }

    private static int setRole(CommandSourceStack src, ServerPlayer p, Role role) {
        Member m = new Member();
        m.role = role;
        m.name = p.getGameProfile().name();
        data.members.put(p.getUUID(), m);
        data.save();

        MinecraftServer server = src.getServer();
        server.getPlayerList().op(p.nameAndId());
        p.setGameMode(GameType.SPECTATOR);
        server.getCommands().sendCommands(p);
        hideFromTab(server);
        src.sendSuccess(() -> Component.literal(m.name + " is now " + role.name().toLowerCase()), false);
        return 1;
    }

    private static int removeRole(CommandSourceStack src, ServerPlayer p) {
        if (data.members.remove(p.getUUID()) == null) {
            src.sendFailure(Component.literal("That player has no role."));
            return 0;
        }
        data.save();
        MinecraftServer server = src.getServer();
        server.getPlayerList().deop(p.nameAndId());
        p.setGameMode(GameType.SURVIVAL);
        server.getCommands().sendCommands(p);
        src.sendSuccess(() -> Component.literal("Role removed. They should rejoin to reappear."), false);
        return 1;
    }

    private static void hideFromTab(MinecraftServer server) {
        List<java.util.UUID> hidden = server.getPlayerList().getPlayers().stream()
                .map(ServerPlayer::getUUID).filter(data.members::containsKey).toList();
        if (!hidden.isEmpty()) {
            server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(hidden));
        }
    }

    private void tick(MinecraftServer server) {
        ticks++;
        if (ticks % 20 == 0) hideFromTab(server);
        if (ticks % 2 != 0) return;

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Member m = member(p);
            if (m == null) continue;
            if (p.gameMode.getGameModeForPlayer() != GameType.SPECTATOR) p.setGameMode(GameType.SPECTATOR);
            if (!m.entityForm) continue;

            boolean prophet = m.role == Role.PROPHET;
            var dust = new DustParticleOptions(prophet ? 0xFFFFFF : 0xA020F0, 1.2f);
            ServerLevel level = p.level();
            for (ServerPlayer viewer : level.players()) {
                if (viewer == p || (!prophet && !m.selected.contains(viewer.getUUID()))) continue;
                // Three strands spiralling around a two-block-tall body.
                for (int strand = 0; strand < 3; strand++) {
                    for (double h = 0; h <= 2.0; h += 0.2) {
                        double angle = ticks * 0.2 + h * 3 + strand * Math.PI * 2 / 3;
                        double radius = 0.25 + 0.35 * Math.sin(h / 2.0 * Math.PI);
                        level.sendParticles(viewer, dust, false, false,
                                p.getX() + Math.cos(angle) * radius, p.getY() + h,
                                p.getZ() + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
                    }
                }
            }
        }
    }
}
