package de.cech12.woodenbucket.gametest.tests;

import de.cech12.woodenbucket.gametest.BucketUtils;
import de.cech12.woodenbucket.gametest.Config;
import de.cech12.woodenbucket.gametest.TestUtils;
import de.cech12.woodenbucket.gametest.WoodenBucketGameTests;
import de.cech12.woodenbucket.init.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

/**
 * Hot contents set the holder of the bucket on fire, cold contents freeze it. Both use up durability.
 */
public final class TemperatureTests {

    private TemperatureTests() {}

    public static void register(WoodenBucketGameTests.TestCollector tests) {
        tests.add("temperature/lava_burns_the_holder", TemperatureTests::lavaBurnsTheHolder);
        tests.add("temperature/powder_snow_freezes_the_holder", TemperatureTests::powderSnowFreezesTheHolder);
        tests.add("temperature/other_contents_do_nothing", TemperatureTests::otherContentsDoNothing);
        tests.add("temperature/burning_temperature", TemperatureTests::burningTemperature);
        tests.add("temperature/freezing_temperature", TemperatureTests::freezingTemperature);
        tests.add("temperature/burning_tags", TemperatureTests::burningTags);
        tests.add("temperature/freezing_tags", TemperatureTests::freezingTags);
        tests.add("temperature/hot_bucket_is_used_up_in_the_inventory", TemperatureTests::hotBucketIsUsedUpInTheInventory);
    }

    private enum Effect { NONE, BURNING, FREEZING }

    private static void tick(GameTestHelper helper, LivingEntity holder, ItemStack stack) {
        stack.getItem().inventoryTick(stack, helper.getLevel(), holder, EquipmentSlot.MAINHAND);
    }

    /** Holds the bucket for one tick and checks what happens to the player and to the bucket. */
    private static void assertEffect(GameTestHelper helper, ItemStack stack, Effect expected, String reason) {
        ServerPlayer player = TestUtils.player(helper, GameType.SURVIVAL, stack);
        tick(helper, player, stack);
        Effect actual = player.getRemainingFireTicks() > 0 ? Effect.BURNING : player.getTicksFrozen() > 0 ? Effect.FREEZING : Effect.NONE;
        TestUtils.assertEquals(helper, actual, expected, "effect of " + TestUtils.describe(stack) + " " + reason);
        // a burning holder damages the bucket every second (also in the first tick), a freezing one when it is fully frozen
        TestUtils.assertEquals(helper, stack.getDamageValue(), expected == Effect.BURNING ? 1 : 0, "damage of " + TestUtils.describe(stack) + " " + reason);
    }

    public static void lavaBurnsTheHolder(GameTestHelper helper) {
        assertEffect(helper, BucketUtils.withFluid(Fluids.LAVA), Effect.BURNING, "with the default config");
        // fire immune entities can hold it
        ItemStack lava = BucketUtils.withFluid(Fluids.LAVA);
        var blaze = helper.spawnWithNoFreeWill(EntityTypes.BLAZE, TestUtils.CENTER);
        tick(helper, blaze, lava);
        helper.assertFalse(blaze.isOnFire(), "the blaze is on fire");
        TestUtils.assertEquals(helper, lava.getDamageValue(), 0, "damage of the bucket of a blaze");
        helper.succeed();
    }

    /** Powder snow freezes the holder, a fully frozen holder is hurt and uses up the bucket. */
    public static void powderSnowFreezesTheHolder(GameTestHelper helper) {
        ItemStack snow = BucketUtils.withBlock(Blocks.POWDER_SNOW);
        assertEffect(helper, snow, Effect.FREEZING, "with the default config");
        var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, TestUtils.CENTER);
        pig.setTicksFrozen(pig.getTicksRequiredToFreeze());
        pig.tickCount = 40;
        float health = pig.getHealth();
        tick(helper, pig, snow);
        helper.assertTrue(pig.getHealth() < health, "the fully frozen holder was not hurt");
        TestUtils.assertEquals(helper, snow.getDamageValue(), 1, "damage of the bucket after hurting the holder");
        helper.succeed();
    }

    public static void otherContentsDoNothing(GameTestHelper helper) {
        for (ItemStack stack : java.util.List.of(BucketUtils.empty(), BucketUtils.withFluid(Fluids.WATER), BucketUtils.withMilk(), BucketUtils.withEntity(Fluids.WATER, EntityTypes.SALMON))) {
            assertEffect(helper, stack, Effect.NONE, "with the default config");
        }
        helper.succeed();
    }

    /** Fluids burn from the configured temperature on (water 300, lava 1300). */
    public static void burningTemperature(GameTestHelper helper) {
        Config.with("BURNING_TEMPERATURE", 300, () -> assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.BURNING, "at a burning temperature of 300"));
        Config.with("BURNING_TEMPERATURE", 301, () -> assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.NONE, "at a burning temperature of 301"));
        Config.with("BURNING_TEMPERATURE", 1301, () -> assertEffect(helper, BucketUtils.withFluid(Fluids.LAVA), Effect.NONE, "at a burning temperature of 1301"));
        helper.succeed();
    }

    /** Fluids freeze up to the configured temperature (water 300). */
    public static void freezingTemperature(GameTestHelper helper) {
        Config.with("FREEZING_TEMPERATURE", 300, () -> {
            assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.FREEZING, "at a freezing temperature of 300");
            assertEffect(helper, BucketUtils.withFluid(Fluids.LAVA), Effect.BURNING, "at a freezing temperature of 300");
        });
        Config.with("FREEZING_TEMPERATURE", 299, () -> assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.NONE, "at a freezing temperature of 299"));
        helper.succeed();
    }

    /** Data packs can add hot fluids and blocks independently of the temperature. */
    public static void burningTags(GameTestHelper helper) {
        TestUtils.withTag(BuiltInRegistries.FLUID, ModTags.Fluids.BURNING, Fluids.WATER, () ->
                assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.BURNING, "with water in the burning tag"));
        TestUtils.withTag(BuiltInRegistries.BLOCK, ModTags.Blocks.BURNING, Blocks.POWDER_SNOW, () ->
                assertEffect(helper, BucketUtils.withBlock(Blocks.POWDER_SNOW), Effect.BURNING, "with powder snow in the burning tag"));
        assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.NONE, "without water in the burning tag");
        helper.succeed();
    }

    /** Data packs can add cold fluids independently of the temperature, powder snow is in the block tag by default. */
    public static void freezingTags(GameTestHelper helper) {
        TestUtils.withTag(BuiltInRegistries.FLUID, ModTags.Fluids.FREEZING, Fluids.WATER, () ->
                assertEffect(helper, BucketUtils.withFluid(Fluids.WATER), Effect.FREEZING, "with water in the freezing tag"));
        helper.assertTrue(Blocks.POWDER_SNOW.defaultBlockState().is(ModTags.Blocks.FREEZING), "powder snow is not in the freezing tag");
        helper.succeed();
    }

    /** A bucket with lava loses one durability point per second until it breaks. */
    public static void hotBucketIsUsedUpInTheInventory(GameTestHelper helper) {
        Config.with("DURABILITY", 3, () -> {
            ItemStack stack = BucketUtils.withFluid(Fluids.LAVA);
            ServerPlayer player = TestUtils.player(helper, GameType.SURVIVAL, stack);
            for (int tick = 1; tick <= 60; tick++) {
                player.tickCount = tick;
                tick(helper, player, stack);
                TestUtils.assertEquals(helper, stack.isEmpty() ? 3 : stack.getDamageValue(), tick / 20, "damage after " + tick + " ticks");
            }
            helper.assertTrue(stack.isEmpty(), "the bucket did not break after 3 seconds");
        });
        helper.succeed();
    }

}
