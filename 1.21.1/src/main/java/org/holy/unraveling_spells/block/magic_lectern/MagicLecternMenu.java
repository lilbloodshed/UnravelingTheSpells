package org.holy.unraveling_spells.block.magic_lectern;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.holy.unraveling_spells.registries.utsItemRegistry;
import org.holy.unraveling_spells.registries.utsMenuRegistry;
import org.holy.unraveling_spells.network.ModMessages;
import org.holy.unraveling_spells.network.packet.LearnSpellPacket;
import org.holy.unraveling_spells.item.RevealingBookItem;
import org.holy.unraveling_spells.config.Configuration;
import org.holy.unraveling_spells.block.MagicLecternBlock;

import java.util.ArrayList;
import java.util.List;

import static org.holy.unraveling_spells.registries.utsBlockRegistry.MAGIC_LECTERN_BLOCK;

public class MagicLecternMenu extends AbstractContainerMenu {
    public static final int BUTTON_TAKE_BOOK = 0;
    private final Player owner;
    private final InteractionHand bookHand;
    private final ItemStack bookStack;
    public final MagicLecternTile blockEntity;

    public MagicLecternMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(containerId, inventory, readContext(inventory, data));
    }

    public MagicLecternMenu(int containerId, Inventory inventory, MagicLecternTile blockEntity) {
        this(containerId, inventory, new MenuContext(blockEntity, null, ItemStack.EMPTY));
    }

    public MagicLecternMenu(int containerId, Inventory inventory, InteractionHand hand, ItemStack book) {
        this(containerId, inventory, new MenuContext(null, hand, book));
    }

    private MagicLecternMenu(int containerId, Inventory inventory, MenuContext context) {
        super(utsMenuRegistry.MAGIC_LECTERN_MENU.get(), containerId);
        this.owner = inventory.player;
        this.blockEntity = context.blockEntity();
        this.bookHand = context.bookHand();
        this.bookStack = context.bookStack();

        if (!isBookMenu()) addSlot(new SlotItemHandler(blockEntity.getItemHandler(), 0, 15, 142) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(utsItemRegistry.SPELL_SCROLL.get());
            }

            @Override
            public boolean isActive() {
                return false;
            }
        });
    }

    private static MenuContext readContext(Inventory inventory, RegistryFriendlyByteBuf data) {
        if (data.readBoolean()) {
            InteractionHand hand = InteractionHand.values()[data.readVarInt()];
            return new MenuContext(null, hand, inventory.player.getItemInHand(hand));
        }
        if (inventory.player.level().getBlockEntity(data.readBlockPos()) instanceof MagicLecternTile lectern) {
            return new MenuContext(lectern, null, ItemStack.EMPTY);
        }
        throw new IllegalStateException("Magic lectern block entity is missing");
    }

    public boolean isBookMenu() { return bookHand != null; }

    public boolean isBookHand(InteractionHand hand) {
        return isBookMenu() && bookHand == hand && owner.getItemInHand(hand).is(utsItemRegistry.REVEALING_BOOK.get());
    }

    public int getStoredScrollCount() {
        if (isBookMenu()) {
            ItemStack stored = RevealingBookItem.getStoredStack(bookStack);
            return stored.is(utsItemRegistry.SPELL_SCROLL.get()) ? stored.getCount() : 0;
        }
        return blockEntity.getStoredScrollCount();
    }

    public int getStoredEldritchManuscriptCount() {
        if (isBookMenu()) {
            ItemStack stored = RevealingBookItem.getStoredStack(bookStack);
            return stored.is(ItemRegistry.ELDRITCH_PAGE.get()) ? stored.getCount() : 0;
        }
        return blockEntity.getStoredEldritchManuscriptCount();
    }

    public boolean consumeResources(boolean eldritch, int amount) {
        int required = Math.max(1, amount);
        if (isBookMenu()) {
            ItemStack stored = RevealingBookItem.getStoredStack(bookStack);
            boolean matches = eldritch ? Configuration.isEldritchSchoolLearningEnabled() && stored.is(ItemRegistry.ELDRITCH_PAGE.get()) : stored.is(utsItemRegistry.SPELL_SCROLL.get());

            return matches && stored.getCount() >= required && RevealingBookItem.consumeStoredItems(bookStack, required, owner) == required;
        }

        return eldritch ? blockEntity.consumeEldritchManuscripts(required) : blockEntity.consumeSpellScrolls(required);
    }

    public void tableSlotChange(ResourceLocation spellId, boolean eldritch, int amount) {
        ModMessages.sendToServer(isBookMenu() ? new LearnSpellPacket(bookHand, spellId) : new LearnSpellPacket(blockEntity.getBlockPos(), spellId));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (isBookMenu()) return isBookHand(bookHand);
        return stillValid(ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos()), player, MAGIC_LECTERN_BLOCK.get());
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId != BUTTON_TAKE_BOOK || isBookMenu() || player.level().isClientSide
                || player != owner || player.containerMenu != this || blockEntity == null
                || !stillValid(player)) {
            return false;
        }

        var level = blockEntity.getLevel();
        var pos = blockEntity.getBlockPos();
        if (level == null || !level.getBlockState(pos).is(MAGIC_LECTERN_BLOCK.get())
                || level.getBlockEntity(pos) != blockEntity) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        var facing = state.getValue(MagicLecternBlock.FACING);
        var itemHandler = blockEntity.getItemHandler();
        List<ItemStack> storedItems = new ArrayList<>();
        for (int slot = 0; slot < itemHandler.getSlots(); slot++) {
            ItemStack stack = itemHandler.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                storedItems.add(itemHandler.extractItem(slot, stack.getCount(), false));
            }
        }

        if (!level.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing))) {
            for (ItemStack stack : storedItems) {
                for (int slot = 0; slot < itemHandler.getSlots() && !stack.isEmpty(); slot++) {
                    stack = itemHandler.insertItem(slot, stack, false);
                }
            }
            return false;
        }

        player.addItem(new ItemStack(utsItemRegistry.REVEALING_BOOK.get()));
        for (ItemStack stack : storedItems) {
            if (!stack.isEmpty()) player.addItem(stack);
        }
        player.closeContainer();
        return true;
    }

    private record MenuContext(MagicLecternTile blockEntity, InteractionHand bookHand, ItemStack bookStack) { }
}
