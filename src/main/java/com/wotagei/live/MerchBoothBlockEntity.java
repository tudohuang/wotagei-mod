package com.wotagei.live;

import com.wotagei.GlowstickItem;
import com.wotagei.WotageiMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class MerchBoothBlockEntity extends BlockEntity {
	/** 商品: 名稱鍵、價格（綠寶石）、每天庫存範圍、產生商品 */
	public record Product(String key, int price, int minStock, int maxStock, Function<RandomSource, ItemStack> make) {}

	public static final List<Product> PRODUCTS = new ArrayList<>();
	static {
		PRODUCTS.add(new Product("cd", 1, 12, 40, r -> new ItemStack(LiveContent.CD)));
		PRODUCTS.add(new Product("blind_badge", 1, 6, 20, r -> new ItemStack(LiveContent.BLIND_BADGE)));
		PRODUCTS.add(new Product("glowstick", 2, 4, 12, r -> {
			List<GlowstickItem> all = new ArrayList<>(WotageiMod.GLOWSTICKS.values());
			return new ItemStack(all.get(r.nextInt(all.size())));
		}));
		PRODUCTS.add(new Product("uo", 3, 2, 8, r -> new ItemStack(WotageiMod.UO, 4)));
		PRODUCTS.add(new Product("bd", 6, 2, 6, r -> new ItemStack(com.wotagei.fan.FanContent.BD)));
	}

	private final int[] stock = new int[PRODUCTS.size()];
	private long stockDay = -1;

	public MerchBoothBlockEntity(BlockPos pos, BlockState state) {
		super(LiveContent.MERCH_BOOTH_BE, pos, state);
	}

	public int stock(int i) {
		return stock[i];
	}

	public void restockIfNewDay() {
		if (level == null || level.isClientSide) return;
		long day = level.getDayTime() / 24000L;
		if (day == stockDay) return;
		stockDay = day;
		for (int i = 0; i < stock.length; i++) {
			Product p = PRODUCTS.get(i);
			stock[i] = p.minStock() + level.random.nextInt(p.maxStock() - p.minStock() + 1);
		}
		sync();
	}

	public void buy(ServerPlayer player, int index) {
		restockIfNewDay();
		if (index < 0 || index >= stock.length) return;
		Product p = PRODUCTS.get(index);
		if (stock[index] <= 0) {
			player.displayClientMessage(Component.translatable("message.wotagei.sold_out").withStyle(ChatFormatting.RED), true);
			return;
		}
		if (!player.getAbilities().instabuild) {
			if (player.getInventory().countItem(Items.EMERALD) < p.price()) {
				player.displayClientMessage(Component.translatable("message.wotagei.no_money").withStyle(ChatFormatting.RED), true);
				return;
			}
			removeItem(player, Items.EMERALD, p.price());
		}
		stock[index]--;
		ItemStack bought = p.make().apply(level.random);
		if (!player.getInventory().add(bought)) player.drop(bought, false);
		level.playSound(null, worldPosition, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 0.7f, 1.2f);
		if (stock[index] == 0) {
			player.displayClientMessage(Component.translatable("message.wotagei.just_sold_out",
					Component.translatable("merch.wotagei." + p.key())).withStyle(ChatFormatting.GOLD), false);
		}
		sync();
	}

	static void removeItem(ServerPlayer player, Item item, int count) {
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize() && count > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(item)) {
				int take = Math.min(count, s.getCount());
				s.shrink(take);
				count -= take;
			}
		}
	}

	private void sync() {
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putIntArray("stock", stock);
		tag.putLong("day", stockDay);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		int[] s = tag.getIntArray("stock");
		System.arraycopy(s, 0, stock, 0, Math.min(s.length, stock.length));
		stockDay = tag.contains("day") ? tag.getLong("day") : -1;
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
