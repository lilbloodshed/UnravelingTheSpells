package org.holy.unraveling_spells.item;

import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import org.holy.unraveling_spells.block.MagicLecternBlock;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternTile;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.registries.utsBlockRegistry;
import org.holy.unraveling_spells.registries.utsItemRegistry;

import java.util.Optional;
import java.util.List;

public class RevealingBookItem extends Item {
    public static final String INVENTORY_TAG = "RevealingBookInventory";

    public static int getMaxItems() {
        return Configuration.getRevealingBookMaxStoredItems();
    }

    public RevealingBookItem(Properties properties) {
        super(properties);
    }

    public static boolean isAllowed(ItemStack stack) {
        return stack.is(utsItemRegistry.SPELL_SCROLL.get()) || (Configuration.isEldritchSchoolLearningEnabled() && stack.is(ItemRegistry.ELDRITCH_PAGE.get()));
    }

    public static ItemStack getStoredStack(ItemStack book) {
        ListTag items = getItemsTag(book);
        if (items == null || items.isEmpty()) return ItemStack.EMPTY;
        CompoundTag stored = items.getCompound(0);
        ResourceLocation itemId = ResourceLocation.tryParse(stored.getString("id"));
        if (itemId == null) return ItemStack.EMPTY;
        var item = BuiltInRegistries.ITEM.get(itemId);
        int count = stored.getInt("count");
        if (count <= 0 || item == Items.AIR) return ItemStack.EMPTY;

        return new ItemStack(item, count);
    }

    public static int consumeStoredItems(ItemStack book, int amount, Player owner) {
        if (amount <= 0) return 0;
        ItemStack stored = getStoredStack(book);
        if (stored.isEmpty()) return 0;
        int removed = Math.min(amount, stored.getCount());
        stored.shrink(removed);

        if (stored.isEmpty()) {
            CompoundTag tag = book.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            tag.remove(INVENTORY_TAG);
            if (tag.isEmpty()) book.remove(DataComponents.CUSTOM_DATA);
            else book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        } else {
            writeStoredStack(book, stored);
        }

        if (owner != null) owner.getInventory().setChanged();

        return removed;
    }

    private static ListTag getItemsTag(ItemStack book) {
        CompoundTag tag = book.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(INVENTORY_TAG, CompoundTag.TAG_LIST) ? tag.getList(INVENTORY_TAG, CompoundTag.TAG_COMPOUND) : null;
    }

    private static void writeStoredStack(ItemStack book, ItemStack stored) {
        CompoundTag itemTag = new CompoundTag();
        itemTag.putString("id", BuiltInRegistries.ITEM.getKey(stored.getItem()).toString());
        itemTag.putInt("count", stored.getCount());
        ListTag items = new ListTag();
        items.add(itemTag);
        CompoundTag tag = book.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.put(INVENTORY_TAG, items);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack book, Slot slot, ClickAction action, Player player) {
        if (book.getCount() != 1 || action != ClickAction.SECONDARY) return false;
        ItemStack clicked = slot.getItem();
        ItemStack stored = getStoredStack(book);

        if (clicked.isEmpty()) {
            if (!stored.isEmpty()) {
                ItemStack remainder = slot.safeInsert(stored.copy());
                playRemoveOneSound(player);
                consumeStoredItems(book, stored.getCount() - remainder.getCount(), player);
            }
            return true;
        }

        if (!isAllowed(clicked) || (!stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, clicked))) return true;
        int inserted = add(book, slot.safeTake(clicked.getCount(), getMaxItems() - stored.getCount(), player));
        if (inserted > 0) playInsertSound(player);
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack book, ItemStack clicked, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (book.getCount() != 1 || action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (clicked.isEmpty()) {
            ItemStack stored = getStoredStack(book);
            if (!stored.isEmpty()) {
                access.set(stored);
                playRemoveOneSound(player);
                consumeStoredItems(book, stored.getCount(), player);
            }
        } else {
            int inserted = add(book, clicked);
            playInsertSound(player);
            clicked.shrink(inserted);
        }

        return true;
    }

    private static int add(ItemStack book, ItemStack incoming) {
        if (incoming.isEmpty() || !isAllowed(incoming)) return 0;
        ItemStack stored = getStoredStack(book);
        if (!stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, incoming)) return 0;
        int inserted = Math.min(incoming.getCount(), Math.max(0, getMaxItems() - stored.getCount()));
        if (inserted <= 0) return 0;
        if (stored.isEmpty()) stored = incoming.copyWithCount(inserted);
        else stored.grow(inserted);
        writeStoredStack(book, stored);

        return inserted;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (hand == InteractionHand.OFF_HAND) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            MenuProvider provider = new SimpleMenuProvider((containerId, inventory, menuPlayer) -> new MagicLecternMenu(containerId, inventory, hand, stack), Component.empty());
            serverPlayer.openMenu(provider, buffer -> {
                buffer.writeBoolean(true);
                buffer.writeVarInt(hand.ordinal());
            });
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.LECTERN)) return InteractionResult.PASS;
        Direction facing = state.getValue(LecternBlock.FACING);

        if (!level.setBlockAndUpdate(pos, utsBlockRegistry.MAGIC_LECTERN_BLOCK.get().defaultBlockState().setValue(MagicLecternBlock.FACING, facing))) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            ItemStack book = context.getItemInHand();
            if (level.getBlockEntity(pos) instanceof MagicLecternTile lectern) {
                transferStoredItems(book, lectern, context.getPlayer());
                if (getStoredStack(book).isEmpty()) {
                    book.shrink(1);
                    if (context.getPlayer() != null && book.isEmpty()) context.getPlayer().setItemInHand(context.getHand(), ItemStack.EMPTY);
                }
                if (context.getPlayer() != null) context.getPlayer().getInventory().setChanged();
            }
        }

        level.playSound(context.getPlayer(), pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    private static void transferStoredItems(ItemStack book, MagicLecternTile lectern, Player player) {
        ItemStack stored = getStoredStack(book);
        int transferred = stored.is(utsItemRegistry.SPELL_SCROLL.get()) ? lectern.insertSpellScrolls(stored) : Configuration.isEldritchSchoolLearningEnabled() && stored.is(ItemRegistry.ELDRITCH_PAGE.get()) ? lectern.insertEldritchManuscripts(stored) : 0;
        if (transferred > 0) consumeStoredItems(book, transferred, player);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        ItemStack stored = getStoredStack(stack);
        return Optional.of(new BookContentsTooltip(stored, Component.translatable("item.unraveling_spells.revealing_book.description"), Component.translatable("item.unraveling_spells.revealing_book.fullness", stored.getCount(), getMaxItems())));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return !getStoredStack(stack).isEmpty(); }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.min(13, 1 + 12 * getStoredStack(stack).getCount() / getMaxItems());
    }

    @Override
    public int getBarColor(ItemStack stack) { return Mth.color(0.4F, 0.4F, 1.0F); }

    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemStack stored = getStoredStack(entity.getItem());
        ItemUtils.onContainerDestroyed(entity, stored.isEmpty() ? List.of() : List.of(stored));
    }

    private void playRemoveOneSound(Entity entity) {
        entity.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F,
                0.8F + entity.level().getRandom().nextFloat() * 0.4F);
    }

    private void playInsertSound(Entity entity) {
        entity.playSound(SoundEvents.BUNDLE_INSERT, 0.8F,
                0.8F + entity.level().getRandom().nextFloat() * 0.4F);
    }
}
