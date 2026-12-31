package io.github.potterplaysgames.lockoutsabotage;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/** Counts {@link Chore}s with Minecraft's own statistics, so this needs no events. */
final class ChoreCounter {
    /** Looked up once, because some of these go through every item. */
    private final Map<Chore, List<Stat<?>>> stats = new EnumMap<>(Chore.class);

    /** @return the total so far, in {@link Chore#steps} */
    int total(ServerPlayer player, Chore chore) {
        return stats.computeIfAbsent(chore, key -> List.copyOf(statsOf(key).toList())).stream()
                .mapToInt(stat -> player.getStats().getValue(stat)).sum();
    }

    /** Tags can change with data packs. */
    void clear() {
        stats.clear();
    }

    private static Stream<? extends Stat<?>> statsOf(Chore chore) {
        return switch (chore) {
            case BLIND -> used(Items.TORCH);
            case MUTE -> used(ItemTags.SIGNS);
            case CANCER -> used(Items.APPLE);
            case AMPUTATED_OFFHAND -> crafted(Items.SHIELD);
            case SHORT -> used(Items.BONE_MEAL);
            case ASTHMA -> custom(Stats.SWIM_ONE_CM, Stats.WALK_ON_WATER_ONE_CM, Stats.WALK_UNDER_WATER_ONE_CM);
            case NARCOLEPSY -> crafted(Items.REDSTONE_TORCH);
            case POLLEN_ALLERGY -> mined(BlockTags.FLOWERS);
            case INSOMNIA -> custom(Stats.ANIMALS_BRED);
            case ARTHRITIS -> custom(Stats.INTERACT_WITH_CAMPFIRE);
            case BRITTLE_BONES -> used(Items.MILK_BUCKET);
            case DEMENTIA -> used(Items.MAP);
            case TOURETTES -> custom(Stats.CROUCH_TIME);
            case AMPUTATED_LEG -> custom(Stats.BOAT_ONE_CM);
            case KLEPTOMANIA -> crafted(Items.IRON_BARS);
            case LACTOSE_INTOLERANCE -> killed(EntityTypes.COW, EntityTypes.MOOSHROOM);
            case DIABETES -> used(Items.COOKED_COD, Items.COOKED_SALMON);
            case SEIZURES -> crafted(ItemTags.HEAD_ARMOR);
            case OCD -> crafted(Items.FLOWER_POT);
            case CEREBRAL_PALSY -> crafted(Items.PAINTING);
            case PARKINSONS -> used(Items.BOW);
            case ADHD -> crafted(Items.BOOK);
            case VERTIGO -> custom(Stats.CLIMB_ONE_CM);
            case SCHIZOPHRENIA -> used(Items.LANTERN);
            case ANOSOGNOSIA -> used(Items.GLASS);
            case DEAF -> used(Items.REDSTONE);
            case SCOLIOSIS -> crafted(Items.ARMOR_STAND);
            case COLOR_BLIND -> crafted(ItemTags.DYES);
            case DYSLEXIA -> crafted(Items.CHISELED_BOOKSHELF);
            case PARAPLEGIA -> custom(Stats.MINECART_ONE_CM);
            case REDUCED_MOBILITY -> custom(Stats.WALK_ONE_CM);
            case CELIAC -> used(Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_MUTTON, Items.COOKED_CHICKEN, Items.COOKED_RABBIT);
            case TINNITUS -> used(ItemTags.WOOL);
            case MUSCLE_WEAKNESS -> mined(BlockTags.LOGS);
            case RESPIRATORY_FAILURE -> mined(Blocks.KELP, Blocks.KELP_PLANT, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS);
            case HYPOTENSION -> custom(Stats.JUMP);
            case POOR_CIRCULATION -> custom(Stats.SPRINT_ONE_CM);
            case CLUMSINESS -> used(Items.WATER_BUCKET);
            case FISH_ALLERGY -> custom(Stats.FISH_CAUGHT);
            case CLAUSTROPHOBIA -> mined(Blocks.DEEPSLATE);
            case SLOW_REFLEXES -> killed(EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED);
            case MONSTER_PHOBIA -> killed(MobCategory.MONSTER);
            case PARTIAL_DEAFNESS -> killed(EntityTypes.CREEPER);
            case INVERTED_VISION -> custom(Stats.FALL_ONE_CM);
            case HICCUPS -> used(Items.POTION);
            case SNEEZING -> crafted(Items.PAPER);
            case JUMP_CURSE -> used(ItemTags.WOOL_CARPETS);
            case MAGNET_FEET -> mined(BlockTags.IRON_ORES);
            case SLEEPWALKING -> crafted(ItemTags.BEDS);
            case STICKY_HAND -> mined(Blocks.SUGAR_CANE);
            case MYOPIA -> crafted(Items.GLASS_PANE);
            case HYPEROPIA -> mined(Blocks.GRAVEL);
            case TUNNEL_VISION -> mined(Blocks.STONE);
            case PHANTOM_LIGHT -> mined(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
            case SPATIAL_DISORIENTATION -> crafted(Items.COMPASS);
            case ARMOR_INTOLERANCE -> crafted(ItemTags.CHEST_ARMOR);
            case DRUNK -> used(Items.BREAD);
            case SLEEP_APNEA -> mined(BlockTags.LEAVES);
            case HAND_TREMORS -> used(Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS);
            case VISUAL_AGNOSIA -> crafted(ItemTags.BANNERS);
            case MIGRAINE -> used(Items.MUSHROOM_STEW, Items.BEETROOT_SOUP, Items.RABBIT_STEW, Items.SUSPICIOUS_STEW);
            case BROKEN_ARM -> used(ItemTags.EGGS);
            case PROSOPAGNOSIA -> crafted(Items.ITEM_FRAME);
            case DEREALIZATION -> mined(Blocks.SHORT_GRASS, Blocks.TALL_GRASS);
            case FLATULENCE -> used(Items.FLINT_AND_STEEL);
            case STIFF_NECK -> killed(EntityTypes.CHICKEN);
            case DOUBLE_VISION -> crafted(ItemTags.WOODEN_DOORS);
            case MAIN_CHARACTER -> used(Items.LADDER);
            case SQUEAKY_SHOES -> crafted(ItemTags.FOOT_ARMOR);
            case OVERSHARER -> crafted(Items.WRITABLE_BOOK);
            case LIVE_COMMENTARY -> custom(Stats.MOB_KILLS);
            case PICKY_EATER -> foods();
            case DELICIOUS -> killed(EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.HUSK, EntityTypes.DROWNED);
            case CHEAP_TOOLS -> crafted(ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES);
            case HOARDER -> crafted(Items.CHEST);
            case STAGE_FRIGHT -> crafted(Items.NOTE_BLOCK);
            case BAD_WARRANTY -> crafted(Items.FURNACE);
            case MUSICAL_CHAIRS -> used(ItemTags.WOODEN_STAIRS);
            case VAMPIRE -> killed(MobCategory.CREATURE);
            case ANYTHING_ELSE -> custom(Stats.CROUCH_TIME);
        };
    }

    private static Stream<Stat<?>> custom(Identifier... ids) {
        return Arrays.stream(ids).map(Stats.CUSTOM::get);
    }

    private static Stream<Stat<?>> crafted(Item... items) {
        return Arrays.stream(items).map(Stats.ITEM_CRAFTED::get);
    }

    @SafeVarargs
    private static Stream<Stat<?>> crafted(TagKey<Item>... tags) {
        return Arrays.stream(tags).flatMap(tag -> tagged(Stats.ITEM_CRAFTED, tag));
    }

    /** Includes eating, drinking, placing and throwing. */
    private static Stream<Stat<?>> used(Item... items) {
        return Arrays.stream(items).map(Stats.ITEM_USED::get);
    }

    private static Stream<Stat<?>> used(TagKey<Item> tag) {
        return tagged(Stats.ITEM_USED, tag);
    }

    private static Stream<Stat<?>> foods() {
        return BuiltInRegistries.ITEM.stream().filter(item -> item.components().has(DataComponents.FOOD))
                .map(Stats.ITEM_USED::get);
    }

    private static Stream<Stat<?>> mined(Block... blocks) {
        return Arrays.stream(blocks).map(Stats.BLOCK_MINED::get);
    }

    private static Stream<Stat<?>> mined(TagKey<Block> tag) {
        return tagged(Stats.BLOCK_MINED, tag);
    }

    private static Stream<Stat<?>> killed(EntityType<?>... types) {
        return Arrays.stream(types).map(Stats.ENTITY_KILLED::get);
    }

    private static Stream<Stat<?>> killed(MobCategory category) {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(type -> type.getCategory() == category)
                .map(Stats.ENTITY_KILLED::get);
    }

    private static <T> Stream<Stat<?>> tagged(StatType<T> type, TagKey<T> tag) {
        return StreamSupport.stream(type.getRegistry().getTagOrEmpty(tag).spliterator(), false)
                .map(Holder::value).map(type::get);
    }
}
