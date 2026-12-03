package com.iafenvoy.iceandfire.companion.screen;

import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import com.iafenvoy.iceandfire.companion.registry.DCMenus;
import com.iafenvoy.iceandfire.data.DragonArmorPart;
import com.iafenvoy.iceandfire.screen.slot.BannerSlot;
import com.iafenvoy.iceandfire.screen.slot.DragonArmorSlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

public final class DragonShifterMenu extends AbstractContainerMenu {
    private static final int EQUIPMENT_SLOTS = 5;
    private final int shifterId;
    private final Container equipment;
    private final Player player;

    public DragonShifterMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readVarInt(), new SimpleContainer(EQUIPMENT_SLOTS));
    }

    public DragonShifterMenu(int id, Inventory inventory, DragonShifterEntity shifter, Container equipment) {
        this(id, inventory, shifter.getId(), equipment);
    }

    private DragonShifterMenu(int id, Inventory inventory, int shifterId, Container equipment) {
        super(DCMenus.DRAGON_SHIFTER.get(), id);
        this.shifterId = shifterId;
        this.equipment = equipment;
        this.player = inventory.player;
        this.equipment.startOpen(this.player);
        this.addSlot(new BannerSlot(equipment, 0, 8, 54));
        this.addSlot(new DragonArmorSlot(equipment, 1, 8, 18, DragonArmorPart.HEAD));
        this.addSlot(new DragonArmorSlot(equipment, 2, 8, 36, DragonArmorPart.NECK));
        this.addSlot(new DragonArmorSlot(equipment, 3, 153, 18, DragonArmorPart.BODY));
        this.addSlot(new DragonArmorSlot(equipment, 4, 153, 36, DragonArmorPart.TAIL));
        int columns = Inventory.getSelectionSize();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < columns; column++) {
                this.addSlot(new Slot(inventory, columns + row * columns + column, 8 + column * 18, 132 + row * 18));
            }
        }
        for (int column = 0; column < columns; column++) {
            this.addSlot(new Slot(inventory, column, 8 + column * 18, 190));
        }
    }

    @Nullable
    public DragonShifterEntity getShifter() {
        return this.player.level().getEntity(this.shifterId) instanceof DragonShifterEntity shifter ? shifter : null;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        DragonShifterEntity shifter = this.getShifter();
        return shifter != null && shifter.isAlive() && player.getUUID().equals(shifter.getOwnerUUID())
                && player.distanceToSqr(shifter) < 64 && this.equipment.stillValid(player);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        Slot slot = this.getSlot(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int playerMainEnd = this.slots.size() - Inventory.getSelectionSize();
        boolean moved;
        if (index < EQUIPMENT_SLOTS) {
            moved = this.moveItemStackTo(stack, EQUIPMENT_SLOTS, this.slots.size(), true);
        } else {
            moved = this.moveItemStackTo(stack, 0, EQUIPMENT_SLOTS, false);
            if (!moved) {
                moved = index < playerMainEnd
                        ? this.moveItemStackTo(stack, playerMainEnd, this.slots.size(), false)
                        : this.moveItemStackTo(stack, EQUIPMENT_SLOTS, playerMainEnd, false);
            }
        }
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public void removed(@NotNull Player player) {
        super.removed(player);
        this.equipment.stopOpen(player);
    }
}
