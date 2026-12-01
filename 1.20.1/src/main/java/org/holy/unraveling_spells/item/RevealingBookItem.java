package org.holy.unraveling_spells.item;

import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkHooks;
import org.holy.unraveling_spells.block.MagicLecternBlock;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternMenu;
import org.holy.unraveling_spells.block.magic_lectern.MagicLecternTile;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.registries.utsBlockRegistry;
import org.holy.unraveling_spells.registries.utsItemRegistry;

import java.util.Optional;
import java.util.stream.Stream;

public class RevealingBookItem extends Item {
    public static final String INVENTORY_TAG = "RevealingBookInventory";
    private static final int BAR_COLOR = Mth.color(0.4F, 0.4F, 1.0F);

    public static int getMaxItems() {
        return Configuration.REVEALING_BOOK_MAX_STORED_ITEMS.get();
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
        return ItemStack.of(items.getCompound(0));
    }

    public static int consumeStoredItems(ItemStack book, int amount, Player owner) {
        if (amount <= 0) return 0;
        ItemStack stored = getStoredStack(book);
        if (stored.isEmpty()) return 0;
        int removed = Math.min(amount, stored.getCount());
        stored.shrink(removed);

        if (stored.isEmpty()) {
            book.removeTagKey(INVENTORY_TAG);
        } else {
            ListTag updatedItems = new ListTag();
            CompoundTag updatedItem = new CompoundTag();
            stored.save(updatedItem);
            updatedItems.add(updatedItem);
            book.getOrCreateTag().put(INVENTORY_TAG, updatedItems);
        }

        if (owner != null) owner.getInventory().setChanged();
        return removed;
    }

    public boolean overrideStackedOnOther(ItemStack book, Slot slot, ClickAction clickAction, Player player) {
        if (book.getCount() != 1 || clickAction != ClickAction.SECONDARY) return false;

        ItemStack clicked = slot.getItem();
        if (clicked.isEmpty()) {
            ItemStack stored = getStoredStack(book);

            if (stored.isEmpty()) return true;
            playRemoveOneSound(player);
            ItemStack remainder = slot.safeInsert(stored.copy());
            consumeStoredItems(book, stored.getCount() - remainder.getCount(), player);
        } else if (isAllowed(clicked)) {
            ItemStack stored = getStoredStack(book);

            if (!stored.isEmpty() && !ItemStack.isSameItemSameTags(stored, clicked)) return true;
            int room = getMaxItems() - stored.getCount();
            if (room <= 0) return true;
            int inserted = add(book, slot.safeTake(clicked.getCount(), room, player));
            if (inserted > 0) playInsertSound(player);
        }

        return true;
    }

    public boolean overrideOtherStackedOnMe(ItemStack book, ItemStack clicked, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (book.getCount() != 1) return false;
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;

        if (clicked.isEmpty()) {
            ItemStack stored = getStoredStack(book);
            if (!stored.isEmpty()) {
                access.set(stored);
                playRemoveOneSound(player);
                consumeStoredItems(book, stored.getCount(), player);
            }
        } else {
            int inserted = add(book, clicked);
            if (inserted > 0) {
                playInsertSound(player);
                clicked.shrink(inserted);
            }
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);
        if (hand == InteractionHand.OFF_HAND) return InteractionResultHolder.pass(itemStack);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            MenuProvider provider = new SimpleMenuProvider((containerId, inventory, menuPlayer) -> new MagicLecternMenu(containerId, inventory, hand, itemStack), Component.empty());
            NetworkHooks.openScreen(serverPlayer, provider, buffer -> {
                buffer.writeBoolean(true);
                buffer.writeEnum(hand);
            });
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResultHolder.sidedSuccess(itemStack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();

        if (state.is(Blocks.LECTERN)) {
            Direction facing = state.getValue(LecternBlock.FACING);

            boolean replaced = level.setBlockAndUpdate(pos, utsBlockRegistry.MAGIC_LECTERN_BLOCK.get().defaultBlockState().setValue(MagicLecternBlock.FACING, facing));
            if (!replaced) return InteractionResult.FAIL;

            if (!level.isClientSide) {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof MagicLecternTile lectern) {
                    ItemStack contentsBeforeTransfer = getStoredStack(stack);
                    transferStoredItemsToLectern(stack, lectern, player);

                    if (contentsBeforeTransfer.isEmpty() || getStoredStack(stack).isEmpty()) {
                        stack.shrink(1);
                        if (player != null && stack.isEmpty()) {
                            player.setItemInHand(context.getHand(), ItemStack.EMPTY);
                        }
                    }

                    if (player != null) {
                        player.getInventory().setChanged();
                        if (player instanceof ServerPlayer serverPlayer) {
                            serverPlayer.containerMenu.broadcastChanges();
                        }
                    }
                }
            }

            level.playSound(player, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        } else {
            return InteractionResult.PASS;
        }
    }

    private static int transferStoredItemsToLectern(ItemStack book, MagicLecternTile lectern, Player player) {
        ItemStack stored = getStoredStack(book);
        if (stored.isEmpty()) return 0;

        int transferred;
        if (stored.is(utsItemRegistry.SPELL_SCROLL.get())) {
            transferred = lectern.insertSpellScrolls(stored);
        } else if (Configuration.isEldritchSchoolLearningEnabled()
                && stored.is(ItemRegistry.ELDRITCH_PAGE.get())) {
            transferred = lectern.insertEldritchManuscripts(stored);
        } else {
            return 0;
        }

        if (transferred > 0) {
            consumeStoredItems(book, transferred, player);
        }
        return transferred;
    }

    private static int add(ItemStack book, ItemStack incoming) {
        if (incoming.isEmpty() || !isAllowed(incoming)) return 0;

        ItemStack stored = getStoredStack(book);
        if (!stored.isEmpty() && !ItemStack.isSameItemSameTags(stored, incoming)) return 0;

        int currentCount = stored.getCount();
        int inserted = Math.min(incoming.getCount(), getMaxItems() - currentCount);

        if (inserted <= 0) return 0;
        if (stored.isEmpty()) stored = incoming.copyWithCount(inserted);
        else stored.grow(inserted);

        ListTag items = new ListTag();
        CompoundTag itemTag = new CompoundTag();
        stored.save(itemTag);
        items.add(itemTag);
        book.getOrCreateTag().put(INVENTORY_TAG, items);

        return inserted;
    }

    private static ListTag getItemsTag(ItemStack book) {
        CompoundTag tag = book.getTag();
        if (tag == null || !tag.contains(INVENTORY_TAG, 9)) return null;

        return tag.getList(INVENTORY_TAG, 10);
    }

    public boolean isBarVisible(ItemStack stack) {
        return getStoredStack(stack).getCount() > 0;
    }

    public int getBarWidth(ItemStack stack) {
        return Math.min(1 + 12 * getStoredStack(stack).getCount() / getMaxItems(), 13);
    }

    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        ItemStack stored = getStoredStack(stack);
        Component count = Component.translatable("item.unraveling_spells.revealing_book.fullness",
                stored.getCount(), getMaxItems());
        Component description = Component.translatable("item.unraveling_spells.revealing_book.description");

        return Optional.of(new BookContentsTooltip(stored, description, count));
    }

    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemUtils.onContainerDestroyed(entity, getStoredContents(entity.getItem()));
    }

    private static Stream<ItemStack> getStoredContents(ItemStack book) {
        ItemStack stored = getStoredStack(book);

        return stored.isEmpty() ? Stream.empty() : Stream.of(stored);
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
