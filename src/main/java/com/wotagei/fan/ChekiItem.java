package com.wotagei.fan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.List;
import java.util.function.Consumer;

/** チェキ: 特典會拍的拍立得，印著自己（皮膚）和出演者的剪影、日期。可以擺在祭壇 */
public class ChekiItem extends Item {
	/** uuid = 拍的人；frame = 框的顏色 0～5；pose = 出演者的姿勢 0～3 */
	public record Info(String name, String uuid, int day, int frame, int pose) {
		public static final Codec<Info> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("name").forGetter(Info::name),
				Codec.STRING.fieldOf("uuid").forGetter(Info::uuid),
				Codec.INT.fieldOf("day").forGetter(Info::day),
				Codec.INT.fieldOf("frame").forGetter(Info::frame),
				Codec.INT.fieldOf("pose").forGetter(Info::pose)
		).apply(i, Info::new));
	}

	public ChekiItem(Properties p) {
		super(p);
	}

	@Override
	public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		Info i = FanContent.CHEKI.get(stack);
		if (i != null) tooltip.add(Component.translatable("tooltip.wotagei.cheki", i.name(), i.day()).withStyle(ChatFormatting.LIGHT_PURPLE));
		tooltip.add(Component.translatable("tooltip.wotagei.cheki_hint").withStyle(ChatFormatting.GRAY));
	}

	@Override
	public void initializeClient(Consumer<IClientItemExtensions> consumer) {
		consumer.accept(new IClientItemExtensions() {
			@Override
			public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
				return com.wotagei.client.fan.ChekiRenderer.get();
			}
		});
	}
}
