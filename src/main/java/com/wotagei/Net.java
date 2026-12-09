package com.wotagei;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** 網路: Forge SimpleChannel。每種封包是一個 record，實作 Msg.write，附一個讀取函式 */
public final class Net {
	public interface Msg {
		void write(FriendlyByteBuf buf);
	}

	private static final String VERSION = "2";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(WotageiMod.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);
	private static int nextId;

	/** 伺服器 → 客戶端封包的處理（客戶端程式碼啟動時填進來；伺服器上是空的） */
	private static final Map<Class<?>, Consumer<Object>> CLIENT = new HashMap<>();

	public static <M extends Msg> void c2s(Class<M> type, Function<FriendlyByteBuf, M> read, BiConsumer<M, ServerPlayer> handler) {
		CHANNEL.registerMessage(nextId++, type, Msg::write, read, (M m, Supplier<NetworkEvent.Context> ctx) -> {
			ServerPlayer p = ctx.get().getSender();
			ctx.get().enqueueWork(() -> { if (p != null) handler.accept(m, p); });
			ctx.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_SERVER));
	}

	public static <M extends Msg> void s2c(Class<M> type, Function<FriendlyByteBuf, M> read) {
		CHANNEL.registerMessage(nextId++, type, Msg::write, read, (M m, Supplier<NetworkEvent.Context> ctx) -> {
			ctx.get().enqueueWork(() -> {
				Consumer<Object> h = CLIENT.get(type);
				if (h != null) h.accept(m);
			});
			ctx.get().setPacketHandled(true);
		}, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
	}

	@SuppressWarnings("unchecked")
	public static <M extends Msg> void onClient(Class<M> type, Consumer<M> handler) {
		CLIENT.put(type, o -> handler.accept((M) o));
	}

	public static void toPlayer(ServerPlayer p, Msg m) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), m);
	}

	public static void toServer(Msg m) {
		CHANNEL.sendToServer(m);
	}

	/** 看得到這個實體的人（含自己，如果是玩家） */
	public static void toTrackingAndSelf(Entity e, Msg m) {
		CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e), m);
	}

	public static void toTracking(Entity e, Msg m) {
		CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> e), m);
	}

	private Net() {}
}
