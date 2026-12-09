package com.wotagei.fan;

import com.wotagei.WotaMob;
import com.wotagei.live.CanBadgeItem;
import com.wotagei.live.LiveContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TradeBoardBlockEntity extends BlockEntity {
	public static final int MAX = 6;

	/** 一則貼文: give = 押在板上的「譲」（換掉後變空），want = 「求」的樣本，payout = 換到、等貼文的人來領 */
	public static final class Offer {
		public UUID owner;
		public String ownerName;
		public ItemStack give, want, payout = ItemStack.EMPTY;

		public boolean done() {
			return give.isEmpty();
		}

		CompoundTag save() {
			CompoundTag c = new CompoundTag();
			c.putUUID("owner", owner);
			c.putString("name", ownerName);
			c.put("give", give.save(new CompoundTag()));
			c.put("want", want.save(new CompoundTag()));
			c.put("payout", payout.save(new CompoundTag()));
			return c;
		}

		static Offer load(CompoundTag c) {
			Offer o = new Offer();
			o.owner = c.getUUID("owner");
			o.ownerName = c.getString("name");
			o.give = ItemStack.of(c.getCompound("give"));
			o.want = ItemStack.of(c.getCompound("want"));
			o.payout = ItemStack.of(c.getCompound("payout"));
			return o;
		}
	}

	private final List<Offer> offers = new ArrayList<>();

	public TradeBoardBlockEntity(BlockPos pos, BlockState state) {
		super(FanContent.TRADE_BOARD_BE, pos, state);
	}

	public List<Offer> offers() {
		return offers;
	}

	List<ItemStack> allItems() {
		List<ItemStack> l = new ArrayList<>();
		for (Offer o : offers) { l.add(o.give); l.add(o.payout); }
		return l;
	}

	void post(ServerPlayer p, ItemStack give, ItemStack want) {
		if (offers.size() >= MAX) {
			p.displayClientMessage(Component.translatable("message.wotagei.trade_board_full").withStyle(ChatFormatting.RED), true);
			return;
		}
		Offer o = new Offer();
		o.owner = p.getUUID();
		o.ownerName = p.getGameProfile().getName();
		o.give = give.split(1);
		o.want = want.copyWithCount(1);
		offers.add(o);
		p.displayClientMessage(Component.translatable("message.wotagei.trade_posted", o.give.getHoverName(), o.want.getHoverName()).withStyle(ChatFormatting.AQUA), true);
		level.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1.2f);
		sync();
	}

	/** 領取自己貼文換到的東西；有領到回傳 true */
	boolean collect(ServerPlayer p) {
		boolean any = false;
		for (var it = offers.iterator(); it.hasNext(); ) {
			Offer o = it.next();
			if (!o.owner.equals(p.getUUID()) || !o.done()) continue;
			if (!p.getInventory().add(o.payout)) p.drop(o.payout, false);
			p.displayClientMessage(Component.translatable("message.wotagei.trade_collected").withStyle(ChatFormatting.GREEN), true);
			it.remove();
			any = true;
		}
		if (any) sync();
		return any;
	}

	/** 交換畫面的按鈕: action 0 = 接受交換，1 = 收回自己的貼文 */
	void action(ServerPlayer p, int index, int action) {
		if (index < 0 || index >= offers.size() || p.blockPosition().distSqr(worldPosition) > 8 * 8) return;
		Offer o = offers.get(index);
		if (action == 1) {
			if (!o.owner.equals(p.getUUID())) return;
			for (ItemStack s : new ItemStack[]{o.give, o.payout}) if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
			offers.remove(index);
			sync();
			return;
		}
		if (o.done() || o.owner.equals(p.getUUID())) return;
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, o.want)) {
				o.payout = s.split(1);
				ItemStack got = o.give;
				o.give = ItemStack.EMPTY;
				if (!inv.add(got)) p.drop(got, false);
				p.displayClientMessage(Component.translatable("message.wotagei.trade_accepted", got.getHoverName()).withStyle(ChatFormatting.GREEN), false);
				level.playSound(null, worldPosition, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 1f, 1.2f);
				var owner = level.getServer().getPlayerList().getPlayer(o.owner);
				if (owner != null) owner.displayClientMessage(Component.translatable("message.wotagei.trade_notify", p.getGameProfile().getName()).withStyle(ChatFormatting.GOLD), false);
				sync();
				return;
			}
		}
		p.displayClientMessage(Component.translatable("message.wotagei.trade_missing", o.want.getHoverName()).withStyle(ChatFormatting.RED), true);
	}

	/** 偶爾附近的ヲタ來換「求缶バッジ」的貼文 */
	void serverTick() {
		if (level == null || level.getGameTime() % 600 != 0 || level.random.nextInt(3) != 0) return;
		if (level.getEntitiesOfClass(WotaMob.class, new AABB(worldPosition).inflate(10)).isEmpty()) return;
		for (Offer o : offers) {
			if (!o.done() && o.want.is(LiveContent.CAN_BADGE)) {
				o.payout = CanBadgeItem.make(CanBadgeItem.variant(o.want));
				o.give = ItemStack.EMPTY;
				var owner = level.getServer().getPlayerList().getPlayer(o.owner);
				if (owner != null) owner.displayClientMessage(Component.translatable("message.wotagei.trade_wota").withStyle(ChatFormatting.GOLD), false);
				sync();
				return;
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
		ListTag l = new ListTag();
		for (Offer o : offers) l.add(o.save());
		tag.put("offers", l);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		offers.clear();
		for (Tag t : tag.getList("offers", Tag.TAG_COMPOUND)) offers.add(Offer.load((CompoundTag) t));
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
