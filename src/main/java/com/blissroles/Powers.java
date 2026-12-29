package com.blissroles;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Gem powers. A gem works while held in either hand. */
public class Powers {
    private static final Identifier HEARTS = Identifier.fromNamespaceAndPath("blissroles", "gold_hearts");
    private static final Map<UUID, Long> COOLDOWNS = new HashMap<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static long now;

    private record Burst(ServerPlayer owner, List<LivingEntity> targets, long at) {}

    private static boolean holds(ServerPlayer p, String id) {
        return Wires.is(p.getMainHandItem(), id) || Wires.is(p.getOffhandItem(), id);
    }

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            ItemStack held = p.getItemInHand(hand);
            boolean gold = Wires.is(held, "gold_gem");
            if (!gold && !Wires.is(held, "eclipsed_gem")) return InteractionResult.PASS;

            long ready = COOLDOWNS.getOrDefault(p.getUUID(), 0L);
            if (now < ready) {
                p.displayClientMessage(Component.literal("Cooldown: " + (ready - now + 19) / 20 + "s"), true);
                return InteractionResult.FAIL;
            }
            COOLDOWNS.put(p.getUUID(), now + 20 * 60);

            ServerLevel world = p.level();
            List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class,
                    p.getBoundingBox().inflate(8), e -> e != p && e.isAlive() && !e.isSpectator());
            var dust = new DustParticleOptions(gold ? 0xFFC400 : 0x4B0082, 2.0f);
            world.sendParticles(dust, p.getX(), p.getY() + 1, p.getZ(), 200, 4, 1, 4, 0);

            if (gold) {
                // Gilded Wrath: pull in now, burst one second later.
                for (LivingEntity e : targets) {
                    push(e, p.position().subtract(e.position()).normalize().scale(1.0));
                }
                BURSTS.add(new Burst(p, targets, now + 20));
            } else {
                // Eclipse: darkness and decay around you, speed for you.
                for (LivingEntity e : targets) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
                }
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 2));
            }
            return InteractionResult.SUCCESS;
        });

        // Ichor: 5% chance a gold gem hit knocks a utility item out of the victim's hotbar.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked || !(victim instanceof ServerPlayer v)
                    || !(source.getEntity() instanceof ServerPlayer a)
                    || source.getDirectEntity() != a
                    || !holds(a, "gold_gem") || a.getRandom().nextFloat() >= 0.05f) return;
            for (int i = 0; i < 9; i++) {
                ItemStack s = v.getInventory().getItem(i);
                if (s.is(Items.ENDER_PEARL) || s.is(Items.GOLDEN_APPLE) || s.is(Items.TOTEM_OF_UNDYING)
                        || s.is(Items.WIND_CHARGE) || s.is(Items.COBWEB) || s.is(Items.WATER_BUCKET)) {
                    v.drop(v.getInventory().removeItemNoUpdate(i), false);
                    return;
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            now++;
            BURSTS.removeIf(b -> {
                if (now < b.at()) return false;
                ServerLevel world = b.owner().level();
                var debuffs = List.of(MobEffects.WEAKNESS, MobEffects.SLOWNESS, MobEffects.WITHER);
                for (LivingEntity e : b.targets()) {
                    if (!e.isAlive() || e.level() != world) continue;
                    e.hurtServer(world, world.damageSources().indirectMagic(b.owner(), b.owner()), 6f);
                    push(e, e.position().subtract(b.owner().position()).normalize().scale(1.5).add(0, 0.5, 0));
                    e.addEffect(new MobEffectInstance(
                            debuffs.get(e.getRandom().nextInt(debuffs.size())), 100, 0));
                }
                return true;
            });

            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                AttributeInstance health = p.getAttribute(Attributes.MAX_HEALTH);
                boolean gold = holds(p, "gold_gem") || holds(p, "eclipsed_gem");
                if (gold && !health.hasModifier(HEARTS)) {
                    health.addTransientModifier(new AttributeModifier(
                            HEARTS, 20, AttributeModifier.Operation.ADD_VALUE));
                } else if (!gold && health.hasModifier(HEARTS)) {
                    health.removeModifier(HEARTS);
                    if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
                }
                if (now % 20 == 0 && holds(p, "eclipsed_gem")) {
                    p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 60, 0, true, false));
                    p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false));
                }
            }
        });
    }

    private static void push(LivingEntity e, Vec3 velocity) {
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
    }
}
