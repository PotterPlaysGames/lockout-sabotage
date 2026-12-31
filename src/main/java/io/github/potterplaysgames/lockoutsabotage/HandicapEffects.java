package io.github.potterplaysgames.lockoutsabotage;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** The handicaps that need more than a line or two. */
final class HandicapEffects {
    private static final int SECOND = 20;

    private HandicapEffects() {
    }

    static Component text(String key, Object... args) {
        return Component.translatable("lockoutsabotage.handicap." + key, args);
    }

    private static void warn(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(text(key, args).copy().withStyle(ChatFormatting.RED));
    }

    /** Sets a bonus or penalty that is never saved, so a crash cannot leave it behind. */
    private static void setModifier(LivingEntity entity, Holder<Attribute> attribute, Identifier id, double amount) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (amount == 0) {
            instance.removeModifier(id);
            return;
        }
        AttributeModifier current = instance.getModifier(id);
        if (current == null || current.amount() != amount) {
            instance.addOrUpdateTransientModifier(
                    new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Chat announces what they craft, eat and kill. */
    static final class LiveCommentary extends HandicapEffect {
        private static final int PAUSE_TICKS = 3 * SECOND;
        private static final int MAX_WAITING = 3;

        private final Deque<Component> waiting = new ArrayDeque<>();
        private Component last;
        private int pause;

        @Override
        void statAwarded(ServerPlayer player, Stat<?> stat) {
            MutableComponent line;
            if (stat.getType() == Stats.ITEM_CRAFTED) {
                line = line(player, "crafted", ((Item) stat.getValue()).getDefaultInstance().getHoverName());
            } else if (ateSomething(player, stat)) {
                line = line(player, "ate", ((Item) stat.getValue()).getDefaultInstance().getHoverName());
            } else if (stat.getType() == Stats.ENTITY_KILLED) {
                line = line(player, "killed", ((EntityType<?>) stat.getValue()).getDescription());
            } else {
                return;
            }
            // Crafting a stack should not fill the chat
            if (waiting.size() < MAX_WAITING && !line.equals(last) && !waiting.contains(line)) {
                waiting.add(line);
            }
        }

        private static MutableComponent line(ServerPlayer player, String action, Component thing) {
            return text("live_commentary." + action, player.getDisplayName(), thing).copy().withStyle(ChatFormatting.AQUA);
        }

        @Override
        void tick(ServerPlayer player) {
            if (--pause <= 0 && !waiting.isEmpty()) {
                pause = PAUSE_TICKS;
                last = waiting.remove();
                player.level().getServer().getPlayerList().broadcastSystemMessage(last, false);
            }
        }
    }

    /** Planting a carrot also counts as using it, so this checks that they are really eating. */
    private static boolean ateSomething(ServerPlayer player, Stat<?> stat) {
        return stat.getType() == Stats.ITEM_USED && player.isUsingItem()
                && player.getUseItem().is((Item) stat.getValue()) && player.getUseItem().has(DataComponents.FOOD);
    }

    /**
     * Whatever they ate last goes on cooldown until they eat something else. Cooldowns are part of Minecraft,
     * so the player sees which food it is, and their game does not start eating it.
     */
    static final class PickyEater extends HandicapEffect {
        private static final int COOLDOWN = 60 * 60 * SECOND;
        private ItemStack lastEaten = ItemStack.EMPTY;

        @Override
        void statAwarded(ServerPlayer player, Stat<?> stat) {
            if (ateSomething(player, stat)) {
                stop(player);
                lastEaten = ((Item) stat.getValue()).getDefaultInstance();
                warn(player, "picky_eater.ate", lastEaten.getHoverName());
            }
        }

        @Override
        void tick(ServerPlayer player) {
            // Also puts it back after they died
            if (!lastEaten.isEmpty() && !player.getCooldowns().isOnCooldown(lastEaten)) {
                player.getCooldowns().addCooldown(lastEaten, COOLDOWN);
            }
        }

        @Override
        void stop(ServerPlayer player) {
            if (player != null && !lastEaten.isEmpty()) {
                player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(lastEaten));
            }
        }
    }

    /** Monsters nearby see twice as far. */
    static final class Delicious extends HandicapEffect {
        private static final Identifier ID = LockoutSabotage.id("delicious");
        private static final double RANGE = 48;
        private final Set<Mob> hungry = new HashSet<>();

        @Override
        void tick(ServerPlayer player) {
            if (player.tickCount % SECOND != 0) {
                return;
            }
            List<Mob> near = player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE),
                    mob -> mob instanceof Enemy);
            hungry.removeIf(mob -> {
                boolean gone = !near.contains(mob);
                if (gone) {
                    setModifier(mob, Attributes.FOLLOW_RANGE, ID, 0);
                }
                return gone;
            });
            for (Mob mob : near) {
                setModifier(mob, Attributes.FOLLOW_RANGE, ID, 1);
                hungry.add(mob);
            }
        }

        @Override
        void stop(ServerPlayer player) {
            hungry.forEach(mob -> setModifier(mob, Attributes.FOLLOW_RANGE, ID, 0));
            hungry.clear();
        }
    }

    /** The fuller their inventory, the slower they walk. */
    static final class Hoarder extends HandicapEffect {
        private static final Identifier ID = LockoutSabotage.id("hoarder");
        private static final double SLOWEST = 0.5;

        @Override
        void tick(ServerPlayer player) {
            if (player.tickCount % 10 != 0) {
                return;
            }
            int full = 0;
            for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
                if (!player.getInventory().getItem(slot).isEmpty()) {
                    full++;
                }
            }
            setModifier(player, Attributes.MOVEMENT_SPEED, ID, -SLOWEST * full / Inventory.INVENTORY_SIZE);
        }

        @Override
        void stop(ServerPlayer player) {
            if (player != null) {
                setModifier(player, Attributes.MOVEMENT_SPEED, ID, 0);
            }
        }
    }

    /** They mine much slower while someone from another team is close. */
    static final class StageFright extends HandicapEffect {
        private static final Identifier ID = LockoutSabotage.id("stage_fright");
        private static final double RANGE = 16;
        private static final double SLOWDOWN = -0.7;
        private boolean scared;

        @Override
        void tick(ServerPlayer player) {
            if (player.tickCount % 10 != 0) {
                return;
            }
            boolean watched = player.level().players().stream().anyMatch(other -> other != player
                    && other.isAlive() && !other.isSpectator()
                    && other.getTeam() != null && !other.isAlliedTo(player)
                    && other.distanceTo(player) <= RANGE);
            if (watched && !scared) {
                warn(player, "stage_fright.watched");
            }
            scared = watched;
            setModifier(player, Attributes.BLOCK_BREAK_SPEED, ID, watched ? SLOWDOWN : 0);
        }

        @Override
        void stop(ServerPlayer player) {
            if (player != null) {
                setModifier(player, Attributes.BLOCK_BREAK_SPEED, ID, 0);
            }
        }
    }

    /** Sunlight burns them unless they wear something on their head. */
    static final class Vampire extends HandicapEffect {
        /** Where the burning stops, unless it may kill: 2 hearts. */
        private static final float SAFE_HEALTH = 4;
        private static final float DAMAGE = 2;
        /** Time to get inside after being sabotaged. */
        private int grace = 5 * SECOND;
        private final BooleanSupplier mayKill;

        Vampire(BooleanSupplier mayKill) {
            this.mayKill = mayKill;
        }

        @Override
        void tick(ServerPlayer player) {
            if (--grace > 0 || player.tickCount % SECOND != 0 || !inSunlight(player)) {
                return;
            }
            warn(player, "vampire.burning");
            float damage = mayKill.getAsBoolean() ? DAMAGE : Math.min(DAMAGE, player.getHealth() - SAFE_HEALTH);
            if (damage > 0) {
                ServerLevel level = player.level();
                level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY(0.6), player.getZ(),
                        12, 0.25, 0.4, 0.25, 0.01);
                player.hurtServer(level, player.damageSources().onFire(), damage);
            }
        }

        private static boolean inSunlight(ServerPlayer player) {
            return player.level().isBrightOutside()
                    && player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                    && !player.isInWaterOrRain()
                    && player.level().canSeeSky(BlockPos.containing(player.getEyePosition()));
        }
    }

    /** Crafting tables and furnaces sometimes break while they use them, along with everything inside. */
    static final class BadWarranty extends HandicapEffect {
        private static final int CHANCE = 4;
        private static final int BREAK_TICKS = 3 * SECOND;

        private BlockPos used;
        private AbstractContainerMenu lastMenu;
        /** What is about to break. They can close it, open another one or even change dimension before it does. */
        private BlockPos breaking;
        private ServerLevel breakingLevel;
        private Block breakingBlock;
        private AbstractContainerMenu breakingMenu;
        private int ticksLeft;

        @Override
        void usedBlock(ServerPlayer player, BlockPos pos) {
            used = pos.immutable();
        }

        @Override
        void tick(ServerPlayer player) {
            AbstractContainerMenu menu = player.containerMenu;
            if (menu != lastMenu) {
                lastMenu = menu;
                if (breaking == null && used != null && isWorkstation(menu) && player.getRandom().nextInt(CHANCE) == 0) {
                    breaking = used;
                    breakingLevel = player.level();
                    breakingBlock = breakingLevel.getBlockState(breaking).getBlock();
                    breakingMenu = menu;
                    ticksLeft = BREAK_TICKS;
                }
                used = null;
            }
            if (breaking != null && --ticksLeft <= 0) {
                breakIt(player);
                breaking = null;
                breakingLevel = null;
                breakingMenu = null;
            }
        }

        private static boolean isWorkstation(AbstractContainerMenu menu) {
            return menu instanceof CraftingMenu || menu instanceof AbstractFurnaceMenu;
        }

        private void breakIt(ServerPlayer player) {
            ServerLevel level = breakingLevel;
            // Someone else could have taken it away or put something else there in the meantime
            if (!level.getBlockState(breaking).is(breakingBlock)) {
                return;
            }
            if (level.getBlockEntity(breaking) instanceof AbstractFurnaceBlockEntity furnace) {
                furnace.clearContent();
            }
            if (player.containerMenu == breakingMenu) {
                // Closing the menu would give back what is in the grid
                if (breakingMenu instanceof CraftingMenu menu) {
                    menu.getInputGridSlots().forEach(slot -> slot.set(ItemStack.EMPTY));
                }
                player.closeContainer();
            }
            level.destroyBlock(breaking, false);
            level.playSound(null, breaking, SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 1, 0.8F);
            warn(player, "bad_warranty.broke");
        }
    }

    /** Every few minutes they swap places with someone. */
    static final class MusicalChairs extends HandicapEffect {
        private static final int FIRST_SWAP = 60 * SECOND;
        private static final int BETWEEN_SWAPS = 5 * 60 * SECOND;
        private static final int WARNING = 10 * SECOND;
        private final SwapReturn returns;
        private int ticksLeft = FIRST_SWAP;
        private ServerPlayer partner;

        MusicalChairs(SwapReturn returns) {
            this.returns = returns;
        }

        @Override
        void tick(ServerPlayer player) {
            if (ticksLeft > WARNING) {
                ticksLeft--;
                return;
            }
            if (partner == null || partner.hasDisconnected() || !partner.isAlive() || partner.isSpectator()
                    || partner.level() != player.level()) {
                // Starts the warning over, so nobody is moved without one
                ticksLeft = WARNING;
                partner = pickPartner(player);
                if (partner != null) {
                    warnBoth(player);
                }
                return;
            }
            if (ticksLeft > 0) {
                ticksLeft--;
            } else if (canMove(player) && canMove(partner)) {
                swap(player, partner);
                returns.swapped(player, BETWEEN_SWAPS);
                partner = null;
                ticksLeft = BETWEEN_SWAPS;
            }
        }

        private static ServerPlayer pickPartner(ServerPlayer player) {
            List<ServerPlayer> others = player.level().players().stream().filter(other -> other != player
                    && other.isAlive() && !other.isSpectator() && other.getTeam() != null).toList();
            return others.isEmpty() ? null : others.get(player.getRandom().nextInt(others.size()));
        }

        private void warnBoth(ServerPlayer player) {
            player.sendSystemMessage(text("musical_chairs.soon", partner.getDisplayName(), WARNING / SECOND)
                    .copy().withStyle(ChatFormatting.LIGHT_PURPLE));
            partner.sendSystemMessage(text("musical_chairs.soon", player.getDisplayName(), WARNING / SECOND)
                    .copy().withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        /** Nobody lands in the middle of someone else's accident. */
        private static boolean canMove(ServerPlayer player) {
            return (player.onGround() || player.isInWater()) && !player.isInLava() && !player.isOnFire()
                    && !player.isPassenger() && !player.isSleeping();
        }

        private static void swap(ServerPlayer first, ServerPlayer second) {
            double x = first.getX();
            double y = first.getY();
            double z = first.getZ();
            float yaw = first.getYRot();
            float pitch = first.getXRot();
            move(first, second.getX(), second.getY(), second.getZ(), second.getYRot(), second.getXRot());
            move(second, x, y, z, yaw, pitch);
        }

        private static void move(ServerPlayer player, double x, double y, double z, float yaw, float pitch) {
            player.closeContainer();
            player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true);
            player.level().playSound(null, x, y, z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
        }
    }
}
