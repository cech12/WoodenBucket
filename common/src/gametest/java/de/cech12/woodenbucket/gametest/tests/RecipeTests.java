package de.cech12.woodenbucket.gametest.tests;

import de.cech12.woodenbucket.Constants;
import de.cech12.woodenbucket.gametest.BucketUtils;
import de.cech12.woodenbucket.gametest.TestUtils;
import de.cech12.woodenbucket.gametest.WoodenBucketGameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;

import java.util.List;

/**
 * Recipe of the wooden bucket, its recipe advancement and the bucket as ingredient.
 */
public final class RecipeTests {

    private RecipeTests() {}

    public static void register(WoodenBucketGameTests.TestCollector tests) {
        tests.add("recipe/crafted_from_logs", RecipeTests::craftedFromLogs);
        tests.add("recipe/unlocked_by_having_a_log", RecipeTests::unlockedByHavingALog);
        tests.add("recipe/crafting_remainder", RecipeTests::craftingRemainder);
        tests.add("recipe/damaged_buckets_can_be_combined", RecipeTests::damagedBucketsCanBeCombined);
    }

    private static CraftingInput pattern(Item left, Item right, Item bottom) {
        return CraftingInput.of(3, 2, List.of(new ItemStack(left), ItemStack.EMPTY, new ItemStack(right), ItemStack.EMPTY, new ItemStack(bottom), ItemStack.EMPTY));
    }

    /** Three logs of any (also mixed) kind in the pattern of the vanilla bucket, not planks. */
    public static void craftedFromLogs(GameTestHelper helper) {
        var logs = BuiltInRegistries.ITEM.getOrThrow(ItemTags.LOGS);
        helper.assertTrue(logs.size() > 0, "test setup broken: no logs");
        logs.forEach(log -> BucketUtils.assertEmptyBucket(helper, TestUtils.craft(helper, pattern(log.value(), log.value(), log.value())), 0));
        BucketUtils.assertEmptyBucket(helper, TestUtils.craft(helper, pattern(Items.OAK_LOG, Items.STRIPPED_BIRCH_LOG, Items.CRIMSON_STEM)), 0);
        helper.assertTrue(TestUtils.craft(helper, pattern(Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT)).is(Items.BUCKET), "the vanilla bucket cannot be crafted");
        helper.assertFalse(TestUtils.craft(helper, pattern(Items.OAK_LOG, Items.OAK_LOG, Items.IRON_INGOT)).is(BucketUtils.item()), "two logs and iron craft a wooden bucket");
        helper.assertFalse(TestUtils.craft(helper, pattern(Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS)).is(BucketUtils.item()), "planks craft a wooden bucket");
        helper.succeed();
    }

    public static void unlockedByHavingALog(GameTestHelper helper) {
        TestUtils.assertUnlockedBy(helper, Constants.id("recipes/misc/" + Constants.WOODEN_BUCKET_NAME), Constants.id(Constants.WOODEN_BUCKET_NAME),
                new ItemStack(Items.SPRUCE_LOG), new ItemStack(Items.OAK_PLANKS));
        helper.succeed();
    }

    /** Milk buckets can be used in recipes and leave the empty (damaged) bucket, a bucket with lava breaks. */
    public static void craftingRemainder(GameTestHelper helper) {
        ItemStack milk = BucketUtils.withMilk();
        ItemStack sugar = new ItemStack(Items.SUGAR);
        ItemStack wheat = new ItemStack(Items.WHEAT);
        CraftingInput cake = CraftingInput.of(3, 3, List.of(milk, milk, milk, sugar, new ItemStack(Items.EGG), sugar, wheat, wheat, wheat));
        helper.assertTrue(TestUtils.craft(helper, cake).is(Items.CAKE), "a cake cannot be crafted with the milk buckets");
        var recipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, cake, helper.getLevel()).orElseThrow();
        for (int slot = 0; slot < 3; slot++) {
            BucketUtils.assertEmptyBucket(helper, recipe.value().getRemainingItems(cake).get(slot), BucketUtils.damageAfterOneUse());
        }
        helper.assertTrue(CraftingRecipe.defaultCraftingReminder(CraftingInput.of(1, 1, List.of(BucketUtils.withFluid(Fluids.LAVA)))).getFirst().isEmpty(),
                "a bucket with lava leaves a crafting remainder");
        helper.succeed();
    }

    /** Like tools, two damaged buckets can be combined (remaining durability + 5%). */
    public static void damagedBucketsCanBeCombined(GameTestHelper helper) {
        ItemStack bucket = BucketUtils.empty();
        bucket.setDamageValue(20);
        // 5 + 5 + 25 * 5% = 11 remaining uses
        BucketUtils.assertEmptyBucket(helper, TestUtils.craft(helper, CraftingInput.of(2, 1, List.of(bucket, bucket.copy()))), BucketUtils.DEFAULT_DURABILITY - 11);
        helper.succeed();
    }

}
