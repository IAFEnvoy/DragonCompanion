package com.iafenvoy.iceandfire.companion.screen;

import com.iafenvoy.iceandfire.IceAndFire;
import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public final class DragonShifterScreen extends AbstractContainerScreen<DragonShifterMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(IceAndFire.MOD_ID, "textures/gui/dragon.png");

    public DragonShifterScreen(DragonShifterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageHeight = 214;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        DragonShifterEntity shifter = this.menu.getShifter();
        if (shifter != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, this.leftPos + 34, this.topPos + 8, this.leftPos + 142, this.topPos + 72, 46, 0, mouseX, mouseY, shifter);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        int center = this.imageWidth / 2;
        graphics.drawCenteredString(this.font, this.title, center, 75, 0xFFFFFF);
        DragonShifterEntity shifter = this.menu.getShifter();
        if (shifter == null) return;
        graphics.drawCenteredString(this.font, Component.translatable("dragon.health").append(" " + (int) Math.ceil(shifter.getHealth()) + "/" + (int) Math.ceil(shifter.getMaxHealth())), center, 84, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("dragon.gender").append(Component.translatable(shifter.isMale() ? "dragon.gender.male" : "dragon.gender.female")), center, 93, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("tooltip.dragon_companion.jade.hunger",
                shifter.getDragonHunger()), center, 102, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.translatable("tooltip.dragon_companion.jade.growth",
                shifter.getDragonStage(), shifter.getDragonAgeInDays()), center, 111, 0xFFFFFF);
    }
}
