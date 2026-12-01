package org.holy.unraveling_spells.block.magic_lectern;

import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.block.MagicLecternBlock;
import org.holy.unraveling_spells.item.RevealingBookItem;
import org.holy.unraveling_spells.network.ModMessages;
import org.holy.unraveling_spells.network.packet.LearnSpellPacket;
import org.holy.unraveling_spells.registries.utsItemRegistry;
import org.holy.unraveling_spells.registries.utsMenuRegistry;

import java.util.List;

import static org.holy.unraveling_spells.registries.utsBlockRegistry.MAGIC_LECTERN_BLOCK;

public class MagicLecternMenu extends AbstractContainerMenu {
    public static final int BUTTON_TAKE_BOOK = 0;

    public final MagicLecternTile blockEntity;
    private final Player owner;
    final Level level;
    final Slot tableSlot;
    private final InteractionHand bookHand;
    private final ItemStack bookStack;

    public MagicLecternMenu(int containerId, Inventory inv, FriendlyByteBuf extraData) {
        this(containerId, inv, readContext(inv, extraData));
    }

    public MagicLecternMenu(int containerId, Inventory inv, BlockEntity entity) {
        this(containerId, inv, new MenuContext((MagicLecternTile) entity, null, ItemStack.EMPTY));
    }

    public MagicLecternMenu(int containerId, Inventory inv, InteractionHand hand, ItemStack book) {
        this(containerId, inv, new MenuContext(null, hand, book));
    }

    private MagicLecternMenu(int containerId, Inventory inv, MenuContext context) {
        super(utsMenuRegistry.MAGIC_TABLE_MENU.get(), containerId);

        this.level = inv.player.level();
        this.owner = inv.player;
        this.blockEntity = context.blockEntity;
        this.bookHand = context.bookHand;
        this.bookStack = context.bookStack;

        if (isBookMenu()) {
            this.tableSlot = null;
        } else {
            IItemHandler handler = blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElseThrow();
            this.tableSlot = new SlotItemHandler(handler, 0, 15, 142) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return handler.isItemValid(0, stack);
                }

                @Override
                public boolean isActive() {
                    return false;
                }
            };
            addSlot(tableSlot);
        }
    }

    private static MenuContext readContext(Inventory inventory, FriendlyByteBuf data) {
        if (data.readBoolean()) {
            InteractionHand hand = data.readEnum(InteractionHand.class);
            return new MenuContext(null, hand, inventory.player.getItemInHand(hand));
        }
        BlockPos position = data.readBlockPos();
        return new MenuContext((MagicLecternTile) inventory.player.level().getBlockEntity(position), null, ItemStack.EMPTY);
    }

    public boolean isBookMenu() {
        return bookHand != null;
    }

    public InteractionHand getBookHand() {
        return bookHand;
    }

    public boolean isBookHand(InteractionHand hand) {
        return isBookMenu() && bookHand == hand && owner.getItemInHand(hand).is(utsItemRegistry.REVEALING_BOOK.get());
    }

    public int getStoredScrollCount() {
        if (isBookMenu()) {
            ItemStack stack = RevealingBookItem.getStoredStack(bookStack);
            return stack.is(utsItemRegistry.SPELL_SCROLL.get()) ? stack.getCount() : 0;
        }
        return blockEntity.getStoredScrollCount();
    }

    public int getStoredEldritchManuscriptCount() {
        if (isBookMenu()) {
            ItemStack stack = RevealingBookItem.getStoredStack(bookStack);
            return stack.is(ItemRegistry.ELDRITCH_PAGE.get()) ? stack.getCount() : 0;
        }
        return blockEntity.getStoredEldritchManuscriptCount();
    }

    public ItemStack getFirstStoredScroll() {
        if (isBookMenu()) {
            ItemStack stack = RevealingBookItem.getStoredStack(bookStack);
            return stack.is(utsItemRegistry.SPELL_SCROLL.get()) ? stack : ItemStack.EMPTY;
        }
        return blockEntity.getFirstStoredScroll();
    }

    public boolean consumeResources(boolean eldritch, int amount) {
        int required = Math.max(1, amount);
        if (isBookMenu()) {
            if (eldritch && !Configuration.isEldritchSchoolLearningEnabled()) {
                return false;
            }
            ItemStack stack = RevealingBookItem.getStoredStack(bookStack);
            boolean validItem = eldritch ? stack.is(ItemRegistry.ELDRITCH_PAGE.get()) : stack.is(utsItemRegistry.SPELL_SCROLL.get());
            if (!validItem || stack.getCount() < required) return false;
            return RevealingBookItem.consumeStoredItems(bookStack, required, owner) == required;
        }
        return eldritch ? blockEntity.consumeEldritchManuscripts(required) : blockEntity.consumeSpellScrolls(required);
    }

    public void tableSlotChange(ResourceLocation spellId, boolean eldritch, int amount) {
        if (isBookMenu()) {
            ModMessages.sendToServer(new LearnSpellPacket(bookHand, spellId));
        } else {
            ModMessages.sendToServer(new LearnSpellPacket(blockEntity.getBlockPos(), spellId));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (isBookMenu() || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot sourceSlot = slots.get(index);
        if (!sourceSlot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = sourceSlot.getItem();
        ItemStack original = source.copy();

        if (index == 0) {
            if (!moveItemStackTo(source, 1, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!moveItemStackTo(source, 0, 1, false)) return ItemStack.EMPTY;
        }

        if (source.isEmpty()) sourceSlot.set(ItemStack.EMPTY);
        else sourceSlot.setChanged();
        sourceSlot.onTake(player, source);

        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        if (isBookMenu()) {
            return player.getItemInHand(bookHand).is(utsItemRegistry.REVEALING_BOOK.get());
        }
        return stillValid(ContainerLevelAccess.create(level, blockEntity.getBlockPos()), player, MAGIC_LECTERN_BLOCK.get());
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId != BUTTON_TAKE_BOOK || isBookMenu() || level.isClientSide
                || player != owner || player.containerMenu != this || blockEntity == null
                || !stillValid(player)) {
            return false;
        }

        BlockPos pos = blockEntity.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(MAGIC_LECTERN_BLOCK.get()) || level.getBlockEntity(pos) != blockEntity) {
            return false;
        }

        Direction facing = state.getValue(MagicLecternBlock.FACING);

        List<ItemStack> storedItems = blockEntity.takeStoredItems();
        if (!level.setBlock(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing), Block.UPDATE_ALL)) {
            blockEntity.restoreStoredItems(storedItems);
            return false;
        }

        player.addItem(new ItemStack(utsItemRegistry.REVEALING_BOOK.get()));
        for (ItemStack stored : storedItems) {
            if (!stored.isEmpty()) {
                player.addItem(stored);
            }
        }

        player.closeContainer();
        return true;
    }

    private record MenuContext(MagicLecternTile blockEntity, InteractionHand bookHand, ItemStack bookStack) { }
}
