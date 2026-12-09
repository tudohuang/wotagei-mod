package com.wotagei.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 開發用自動截圖（環境變數 WOTAGEI_AUTOSHOT=1 才會動）:
 * 建一個超平坦世界 → 蓋三個場館 → 開燈光特效、開演 → 架鏡頭截圖到 run/screenshots/autoshot_*.png → 關遊戲。
 */
public final class AutoShot {
	private static BlockPos screen0;
	private static final int Y0 = -61;   // 超平坦的草地那層（結構的 y=0 取代它）
	private record Step(int delay, Consumer<Minecraft> run) {}

	private static final List<Step> STEPS = new ArrayList<>();
	private static int index, wait;
	private static boolean worldCreated;

	public static void init() {
		if (System.getenv("WOTAGEI_AUTOSHOT") == null) return;
		script();
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
			if (e.phase != TickEvent.Phase.END) return;
			Minecraft mc = Minecraft.getInstance();
			if (!worldCreated && mc.screen instanceof TitleScreen) {
				worldCreated = true;
				String name = "autoshot-" + System.currentTimeMillis();
				mc.createWorldOpenFlows().createFreshLevel(name,
						new LevelSettings(name, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
						new WorldOptions(20261209L, false, false),
						ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
				return;
			}
			// 視窗沒焦點也不要暫停（截圖時人不在電腦前）
			mc.options.pauseOnLostFocus = false;
			if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
			if (mc.player == null || mc.getSingleplayerServer() == null || index >= STEPS.size()) return;
			if (wait > 0) { wait--; return; }
			Step s = STEPS.get(index++);
			s.run.accept(mc);
			if (index < STEPS.size()) wait = STEPS.get(index).delay;
		});
	}

	private static void step(int delay, Consumer<Minecraft> run) {
		STEPS.add(new Step(delay, run));
	}

	private static void cmd(int delay, String... commands) {
		step(delay, mc -> {
			var server = mc.getSingleplayerServer();
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			server.execute(() -> {
				for (String c : commands) {
					int r = server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSuppressedOutput(), c);
					System.out.println("[autoshot] " + c + " -> " + r);
				}
			});
		});
	}

	/** 演出卓按 n 下（結構座標） */
	private static void console(int delay, int ox, int x, int y, int z, int times) {
		step(delay, mc -> {
			var server = mc.getSingleplayerServer();
			server.execute(() -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				ServerLevel level = p.serverLevel();
				for (int i = 0; i < times; i++) com.wotagei.fan.ShowManager.debugAdvance(level, new BlockPos(ox + x, Y0 + y, z), p);
			});
		});
	}

	/** セットリスト右鍵（開始／中止） */
	private static void autoShow(int delay, int ox, int x, int y, int z) {
		step(delay, mc -> {
			var server = mc.getSingleplayerServer();
			server.execute(() -> {
				ServerPlayer p = server.getPlayerList().getPlayers().get(0);
				com.wotagei.fan.ShowManager.toggleAuto(p.serverLevel(), new BlockPos(ox + x, Y0 + y, z), p);
			});
		});
	}

	/** 鏡頭: 結構座標 + 視角（yaw 0 = 朝南、180 = 朝北；pitch 正 = 往下看） */
	private static void camera(int delay, int ox, double x, double y, double z, float yaw, float pitch) {
		cmd(delay, String.format(java.util.Locale.ROOT, "tp @s %.1f %.1f %.1f %.1f %.1f", ox + x, Y0 + y, z, yaw, pitch));
	}

	private static void shot(int delay, String name) {
		step(delay, mc -> mc.setScreen(null));
		step(2, mc -> Screenshot.grab(mc.gameDirectory, "autoshot_" + name + ".png", mc.getMainRenderTarget(), c -> {}));
	}

	private static String lever(int ox, int x, int y, int z, boolean on) {
		return String.format("setblock %d %d %d lever[face=floor,facing=north,powered=%s]", ox + x, Y0 + y, z, on);
	}

	private static void script() {
		step(100, mc -> { mc.options.hideGui = true; mc.options.renderDistance().set(16); });
		cmd(0, "gamemode spectator @s", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false",
				"time set 6000", "weather clear");

		// ---------------- ドーム（x 0）: セトリ表（白 → 0:08 全場切橘＋UO）、進場・退場・背影照、客席的ペンライトの海
		int D = 0;
		camera(20, D, 63, 60, 63, 180, 90);
		cmd(200, String.format("place template wotagei:dome %d %d 0", D, Y0));
		cmd(120, "time set 18000");
		camera(20, D, 63, 30, 180, 180, 10);                        // 看外面（測試影片不入鏡）
		// 1) 播放清單（臨時清單 = 一串影片 ID）讀得出來嗎
		step(10, mc -> mc.getSingleplayerServer().execute(() -> {
			var p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
			com.wotagei.live.ScreenManager.resolve(p, "jNQXAC9IVRw,dQw4w9WgXcQ", ids -> System.out.println("[autoshot] playlist resolved: " + ids));
		}));
		// 2) 螢幕連動 + 影片長度回報 + 節拍偵測（只看 log）
		step(200, mc -> mc.getSingleplayerServer().execute(() -> {
			var p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
			var scr = com.wotagei.live.ScreenManager.screensNear(p.serverLevel(), new BlockPos(D + 63, Y0 + 1, 40), 60);
			System.out.println("[autoshot] screens found " + scr);
			if (scr.isEmpty()) return;
			screen0 = scr.get(0);
			p.teleportTo(screen0.getX() + 0.5, screen0.getY(), screen0.getZ() + 0.5);
			com.wotagei.live.ScreenManager.set(p, screen0, "https://youtu.be/dQw4w9WgXcQ");
			p.teleportTo(D + 63.5, Y0 + 2, 60.5);
		}));
		camera(5, D, 63, 4, 60, 0, 0);                                // 背對螢幕
		for (int i = 0; i < 6; i++) step(100, mc -> {
			var b = com.wotagei.client.live.ScreenClient.beatFor(mc.player);
			System.out.println("[autoshot] beat " + (b == null ? "none" : String.format("bpm %.1f beat %.2f", b[1], b[0])) + " screens " + com.wotagei.client.live.ScreenClient.PLAYING.size()
					+ " crowd " + com.wotagei.client.fan.CrowdRenderer.count());
		});
		step(10, mc -> mc.getSingleplayerServer().execute(() -> {
			var p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
			if (screen0 == null) return;
			p.teleportTo(screen0.getX() + 0.5, screen0.getY(), screen0.getZ() + 0.5);
			com.wotagei.live.ScreenManager.set(p, screen0, "");
		}));
		// 3) 自己寫的セトリ表
		step(40, mc -> mc.getSingleplayerServer().execute(() -> {
			var p = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.wotagei.WotageiMod.GLOWSTICKS.get("pink")));
			var prog = com.wotagei.fan.ShowProgram.parse(String.join("\n", "M1 白 https://www.youtube.com/watch?v=VOKPpAW0Y8w", "0:20 橘 UO UOグルグル", "0:52 銀テ", "退場"));
			System.out.println("[autoshot] program errors " + prog.errors);
			com.wotagei.fan.ShowManager.startProgram(p.serverLevel(), new BlockPos(D + 63, Y0 + 1, 86), p, prog);
		}));
				camera(100, D, 30, 14, 96, -135, 14);                      // M1 白（西南看台往舞台）
		shot(60, "dome_white");
		step(1, mc -> { var b = com.wotagei.client.live.ScreenClient.beatFor(mc.player); System.out.println("[autoshot] show beat " + (b == null ? "none" : String.format("%.1f", b[1])) + " screens " + com.wotagei.client.live.ScreenClient.PLAYING.size()); });
		shot(300, "dome_orange_uo");
		camera(5, D, 63, 30, 112, 180, 18);
		shot(20, "dome_sea_orange");
		camera(5, D, 63, 14, 70, 180, -8);
		shot(600, "dome_burst_052");                              // 0:08 全場切橘
		camera(500, D, 63, 21, 117, 180, 14);                      // 退場
		shot(200, "dome_leaving");
		camera(400, D, 63, 20, 133, 180, 6);                        // 場外背影照（從背後拍）
		shot(200, "dome_back_photo");
		camera(5, D, 55, 19.5, 116, -20, 4);
		shot(30, "dome_back_photo_side");
		step(40, Minecraft::stop);
	}

	private AutoShot() {}
}
