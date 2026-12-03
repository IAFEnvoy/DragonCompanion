package com.iafenvoy.iceandfire.companion.compat.jade;

import com.iafenvoy.iceandfire.companion.DragonCompanion;
import com.iafenvoy.iceandfire.companion.entity.DragonShifterEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum DragonShifterProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(DragonCompanion.MOD_ID, "dragon_shifter");
    private static final String DATA_KEY = UID.toString();
    private static final String HUNGER = "Hunger";
    private static final String COMMAND = "Command";
    private static final String TEXT = "tooltip.dragon_companion.jade.";

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        if (!(accessor.getEntity() instanceof DragonShifterEntity dragon)) return;
        CompoundTag info = new CompoundTag();
        dragon.getDragonHunger().ifPresent(hunger -> info.putInt(HUNGER, hunger));
        if (dragon.isTame()) info.putInt(COMMAND, dragon.getDragonCommand());
        if (!info.isEmpty()) data.put(DATA_KEY, info);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        if (!(accessor.getEntity() instanceof DragonShifterEntity dragon)) return;
        tooltip.add(Component.translatable(TEXT + "growth", dragon.getDragonStage(), dragon.getDragonAgeInDays())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(TEXT + "gender", Component.translatable(
                dragon.isMale() ? "dragon.gender.male" : "dragon.gender.female")).withStyle(ChatFormatting.GRAY));

        CompoundTag info = accessor.getServerData().getCompound(DATA_KEY);
        if (info.contains(HUNGER, Tag.TAG_INT)) {
            tooltip.add(Component.translatable(TEXT + "hunger", info.getInt(HUNGER)).withStyle(ChatFormatting.GRAY));
        }
        if (info.contains(COMMAND, Tag.TAG_INT)) {
            String command = switch (info.getInt(COMMAND)) {
                case 1 -> "stay";
                case 2 -> "follow";
                default -> "wander";
            };
            tooltip.add(Component.translatable(TEXT + "command", Component.translatable(TEXT + command))
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
