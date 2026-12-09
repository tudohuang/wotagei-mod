package com.wotagei.fan;

import com.wotagei.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 這個世界（維度）裡所有的バス停 */
public class BusStops extends SavedData {
	public record Stop(BlockPos pos, String name) {}

	private final Map<BlockPos, String> stops = new LinkedHashMap<>();

	public static BusStops get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(BusStops::load, BusStops::new, "wotagei_bus_stops");
	}

	static BusStops load(CompoundTag tag) {
		BusStops s = new BusStops();
		for (Tag t : tag.getList("stops", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			s.stops.put(BlockPos.of(c.getLong("pos")), c.getString("name"));
		}
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		ListTag list = new ListTag();
		stops.forEach((p, n) -> {
			CompoundTag c = new CompoundTag();
			c.putLong("pos", p.asLong());
			c.putString("name", n);
			list.add(c);
		});
		tag.put("stops", list);
		return tag;
	}

	void put(BlockPos pos, String name) {
		stops.put(pos.immutable(), name);
		setDirty();
	}

	void ensure(BlockPos pos) {
		if (!stops.containsKey(pos)) put(pos, "");
	}

	void remove(BlockPos pos) {
		if (stops.remove(pos) != null) setDirty();
	}

	String name(BlockPos pos) {
		String n = stops.getOrDefault(pos, "");
		return n.isEmpty() ? pos.getX() + ", " + pos.getZ() : n;
	}

	List<Stop> others(BlockPos from) {
		List<Stop> l = new ArrayList<>();
		for (BlockPos p : stops.keySet()) if (!p.equals(from)) l.add(new Stop(p, name(p)));
		l.sort(Comparator.comparingDouble(s -> s.pos().distSqr(from)));
		return l;
	}

	/** 搭車: 用掉一張券，眼前一黑，到站後遠征疲れ */
	static void travel(ServerPlayer player, BlockPos from, BlockPos to) {
		ServerLevel level = player.serverLevel();
		BusStops s = get(level);
		if (!s.stops.containsKey(from) || !s.stops.containsKey(to) || player.blockPosition().distSqr(from) > 8 * 8) return;
		var hand = player.getMainHandItem().is(FanContent.BUS_TICKET) ? player.getMainHandItem() : player.getOffhandItem();
		if (!hand.is(FanContent.BUS_TICKET)) return;
		if (!player.getAbilities().instabuild) hand.shrink(1);
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, false));
		level.playSound(null, from, SoundEvents.MINECART_RIDING, SoundSource.PLAYERS, 1f, 0.6f);
		player.displayClientMessage(Component.translatable("message.wotagei.bus_depart", s.name(to)).withStyle(ChatFormatting.AQUA), false);
		ShowManager.later(level, 50, l -> {
			if (!player.isAlive() || player.level() != l) return;
			// 站牌旁邊找個能站的地方
			BlockPos dest = to;
			for (BlockPos p : BlockPos.betweenClosed(to.offset(-1, 0, -1), to.offset(1, 1, 1))) {
				if (!p.equals(to) && l.isEmptyBlock(p) && l.isEmptyBlock(p.above()) && !l.isEmptyBlock(p.below())) { dest = p.immutable(); break; }
			}
			player.teleportTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
			player.addEffect(new MobEffectInstance(FanContent.EXPEDITION_FATIGUE, 6000, 0));
			player.displayClientMessage(Component.translatable("message.wotagei.bus_arrive", s.name(to)).withStyle(ChatFormatting.AQUA), false);
		});
	}
}
