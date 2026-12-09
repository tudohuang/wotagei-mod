package com.wotagei.client.live;

import com.cinemamod.mcef.MCEF;
import com.cinemamod.mcef.MCEFBrowser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.wotagei.live.LedPanelBlock;
import com.wotagei.live.LiveContent;
import com.wotagei.live.ScreenGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 用 MCEF（內建 Chromium）在 LED 大螢幕上播 YouTube 官方嵌入播放器。
 * 只在裝了 MCEF 時載入這個類別。
 */
final class McefScreens {
	private static final double LOAD_DIST = 112, AUDIBLE_DIST = 48;

	/** 螢幕中心（不是左下角: 巨蛋的大螢幕 31 格寬） */
	private static Vec3 middle(Level level, BlockPos o) {
		int[] size = ScreenGeometry.size(level, o);
		BlockState s = level.getBlockState(o);
		if (size == null || !s.hasProperty(LedPanelBlock.FACING)) return o.getCenter();
		return Vec3.atCenterOf(o).add(0, (size[1] - 1) / 2.0, 0).add(Vec3.atLowerCornerOf(ScreenGeometry.right(s.getValue(LedPanelBlock.FACING)).getNormal()).scale((size[0] - 1) / 2.0));
	}

	private static final class Live {
		final MCEFBrowser browser;
		final String videoId;
		final long start;
		Direction facing;
		int w, h;
		List<BlockPos> speakers = new ArrayList<>();
		final ScreenAudio audio = new ScreenAudio();
		ScreenAudio.Instance sound;
		boolean muted, reported;

		Live(MCEFBrowser b, String id, long start) { browser = b; videoId = id; this.start = start; }

		void close() {
			if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound);
			audio.close();
			AUDIO.remove(browser);
			browser.close();
		}
	}

	private static final Map<BlockPos, Live> LIVE = new HashMap<>();
	/** Chromium 的瀏覽器 → 聲音（音訊執行緒會查，所以用 concurrent） */
	private static final Map<org.cef.browser.CefBrowser, ScreenAudio> AUDIO = new java.util.concurrent.ConcurrentHashMap<>();
	private static int tick;
	private static boolean handlerAdded;

	/** 模組自己提供的播放頁（攔截這個網址，不會真的連網） */
	private static final String PAGE = "https://screen.wotagei.invalid/";

	/**
	 * YouTube 嵌入播放器會檢查「嵌入它的網頁」是誰（錯誤 153 = 沒有來源）。
	 * 所以由模組在一個 https 網址上提供一頁 HTML，裡面用 iframe 放官方嵌入播放器。
	 */
	private static void addRefererHandler() {
		if (handlerAdded) return;
		handlerAdded = true;
		MCEF.getClient().getHandle().addAudioHandler(new org.cef.handler.CefAudioHandlerAdapter() {
			@Override
			public boolean getAudioParameters(org.cef.browser.CefBrowser b, org.cef.misc.CefAudioParameters params) {
				ScreenAudio a = AUDIO.get(b);
				if (a != null && params != null && params.sampleRate > 0) a.sampleRate = params.sampleRate;
				return true;
			}

			@Override
			public void onAudioStreamPacket(org.cef.browser.CefBrowser b, float[] data, int frames, long pts) {
				if (b == null || data == null) return;   // 關掉中的瀏覽器
				ScreenAudio a = AUDIO.get(b);
				if (a != null) a.push(data, frames);
			}
		});
		MCEF.getClient().getHandle().addRequestHandler(new org.cef.handler.CefRequestHandlerAdapter() {
			@Override
			public org.cef.handler.CefResourceRequestHandler getResourceRequestHandler(org.cef.browser.CefBrowser b, org.cef.browser.CefFrame frame,
					org.cef.network.CefRequest req, boolean nav, boolean download, String initiator, org.cef.misc.BoolRef disable) {
				if (!req.getURL().startsWith(PAGE)) return null;
				return new org.cef.handler.CefResourceRequestHandlerAdapter() {
					@Override
					public org.cef.handler.CefResourceHandler getResourceHandler(org.cef.browser.CefBrowser b2, org.cef.browser.CefFrame f2, org.cef.network.CefRequest r2) {
						return new PageHandler(r2.getURL());
					}
				};
			}
		});
	}

	private static final class PageHandler extends org.cef.handler.CefResourceHandlerAdapter {
		private final byte[] data;
		private int pos;

		PageHandler(String url) {
			String q = url.contains("?") ? url.substring(url.indexOf('?') + 1) : "";
			String id = "", t = "0", list = "";
			boolean mute = false;
			for (String kv : q.split("&")) {
				if (kv.startsWith("v=")) id = kv.substring(2).replaceAll("[^A-Za-z0-9_-]", "");
				if (kv.startsWith("t=")) t = kv.substring(2).replaceAll("[^0-9]", "");
				if (kv.startsWith("list=")) list = kv.substring(5).replaceAll("[^A-Za-z0-9_,-]", "");
				if (kv.equals("mute=1")) mute = true;
			}
			String origin = PAGE.substring(0, PAGE.length() - 1);
			// list= 有逗號 = 臨時清單（一串影片 ID）；沒有 = YouTube 的播放清單
			String src = !list.isEmpty()
					? (list.contains(",") ? "https://www.youtube.com/embed/" + list.substring(0, list.indexOf(',')) + "?playlist=" + list.substring(list.indexOf(',') + 1) + "&"
							: "https://www.youtube.com/embed/videoseries?list=" + list + "&")
						+ "autoplay=1&mute=1&controls=0&enablejsapi=1&origin=" + origin
					: "https://www.youtube.com/embed/" + id + "?autoplay=1&controls=0&rel=0&playsinline=1&iv_load_policy=3&enablejsapi=1"
						+ "&loop=1&playlist=" + id + "&start=" + t + "&origin=" + origin;
			String html = "<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='referrer' content='strict-origin-when-cross-origin'>"
					+ "<style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{border:0;width:100%;height:100%}</style></head><body>"
					+ "<iframe id='p' src='" + src + "' allow='autoplay; encrypted-media' referrerpolicy='strict-origin-when-cross-origin'></iframe>"
					+ "<script>let vol=" + (mute ? 0 : 100) + ",vid='',pl=[];function cmd(f,a){document.getElementById('p').contentWindow.postMessage(JSON.stringify({event:'command',func:f,args:a||[]}),'*')}"
					+ "function setVol(v){vol=v;cmd('unMute');cmd('setVolume',[v]);cmd('playVideo')}"
					+ "let cur=-1,dur=0,state=-1,at=0;"
					+ "window.addEventListener('message',e=>{try{const d=JSON.parse(e.data);const i=d.info||{};"
					+ "if(typeof i.currentTime==='number'){cur=i.currentTime;at=performance.now()}if(i.duration)dur=i.duration;if(typeof i.playerState==='number')state=i.playerState;"
					+ "if(i.videoData&&i.videoData.video_id)vid=i.videoData.video_id;if(Array.isArray(i.playlist)&&i.playlist.length)pl=i.playlist}catch(x){}});"
					// 回報給遊戲: 改網址的 # 後面（遊戲每秒讀一次網址）
					+ "setInterval(()=>{location.replace('#d='+dur+'&v='+vid+'&s='+state+'&pl='+pl.join(','))},1000);"
					+ "function sync(t){if(dur>0)t=t%dur;cmd('playVideo');if(cur<0)return;const now=cur+(state===1?(performance.now()-at)/1000:0);"
					+ "if(Math.abs(now-t)>0.35&&(dur===0||Math.abs(now-t)<dur-0.35))cmd('seekTo',[t,true])}"
					+ "document.getElementById('p').addEventListener('load',()=>{const w=document.getElementById('p').contentWindow;"
					+ "w.postMessage(JSON.stringify({event:'listening',id:1,channel:'widget'}),'*');"
					+ "for(const d of [500,1500,3000])setTimeout(()=>setVol(vol),d)});</script></body></html>";
			data = html.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		}

		@Override
		public boolean processRequest(org.cef.network.CefRequest req, org.cef.callback.CefCallback cb) {
			cb.Continue();
			return true;
		}

		@Override
		public void getResponseHeaders(org.cef.network.CefResponse resp, org.cef.misc.IntRef len, org.cef.misc.StringRef redirect) {
			resp.setStatus(200);
			resp.setMimeType("text/html");
			len.set(data.length);
		}

		@Override
		public boolean readResponse(byte[] out, int max, org.cef.misc.IntRef read, org.cef.callback.CefCallback cb) {
			int n = Math.min(max, data.length - pos);
			if (n <= 0) { read.set(0); return false; }
			System.arraycopy(data, pos, out, 0, n);
			pos += n;
			read.set(n);
			return true;
		}
	}

	static void init() {
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> { if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) McefScreens.tick(net.minecraft.client.Minecraft.getInstance()); });
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.RenderLevelStageEvent e) -> { if (e.getStage() == net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES) McefScreens.render(e); });
		net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> closeAll());
	}

	private static void closeAll() {
		for (Live l : LIVE.values()) l.close();
		LIVE.clear();
	}

	private static String url(String id, double elapsed, boolean muted) {
		return PAGE + "?v=" + id + "&t=" + (long) elapsed + (muted ? "&mute=1" : "");
	}

	/** 網頁回報的資料（網址 # 後面的 key=value） */
	static Map<String, String> report(MCEFBrowser b) {
		Map<String, String> out = new HashMap<>();
		String u = b.getURL();
		if (u == null || u.indexOf('#') < 0) return out;
		for (String kv : u.substring(u.indexOf('#') + 1).split("&")) {
			int eq = kv.indexOf('=');
			if (eq > 0) out.put(kv.substring(0, eq), java.net.URLDecoder.decode(kv.substring(eq + 1), java.nio.charset.StandardCharsets.UTF_8));
		}
		return out;
	}

	// ---------------------------------------------------------------- 讀播放清單: 開一個看不見的播放器，讀到清單就關掉
	private record Resolver(int req, MCEFBrowser browser, int startTick) {}
	private static final List<Resolver> RESOLVERS = new ArrayList<>();

	static void resolve(int req, String listId) {
		if (!MCEF.isInitialized()) { com.wotagei.Net.toServer(new com.wotagei.live.LiveNetwork.PlaylistResolved(req, "")); return; }
		addRefererHandler();
		MCEFBrowser b = MCEF.createBrowser(PAGE + "?list=" + listId + "&mute=1", false, 320, 180);
		b.setCursorChangeListener(cursor -> {});
		RESOLVERS.add(new Resolver(req, b, tick));
	}

	private static void tickResolvers() {
		for (Iterator<Resolver> it = RESOLVERS.iterator(); it.hasNext(); ) {
			Resolver r = it.next();
			if ((tick - r.startTick()) % 10 != 0) continue;
			String pl = report(r.browser()).getOrDefault("pl", "");
			boolean timeout = tick - r.startTick() > 400;
			if (!pl.isEmpty() || timeout) {
				System.out.println("[wotagei] playlist " + r.req() + " -> " + (pl.isEmpty() ? "(timeout)" : pl));
				com.wotagei.Net.toServer(new com.wotagei.live.LiveNetwork.PlaylistResolved(r.req(), pl));
				r.browser().close();
				it.remove();
			}
		}
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) { if (!LIVE.isEmpty()) closeAll(); return; }
		if (!MCEF.isInitialized()) return;
		tick++;
		tickResolvers();
		Level level = mc.level;
		Vec3 eye = mc.player.getEyePosition();

		// 關掉: 停播、螢幕被拆、走太遠、換了影片
		for (Iterator<Map.Entry<BlockPos, Live>> it = LIVE.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			ScreenClient.Playing p = ScreenClient.PLAYING.get(e.getKey());
			int[] size = ScreenGeometry.size(level, e.getKey());
			boolean far = middle(level, e.getKey()).distanceTo(eye) > LOAD_DIST + 16;
			if (p == null || size == null || far || !p.videoId().equals(e.getValue().videoId) || p.start() != e.getValue().start) {
				e.getValue().close();
				it.remove();
			}
		}
		// 打開: 附近有在播的螢幕
		for (var e : ScreenClient.PLAYING.entrySet()) {
			BlockPos o = e.getKey();
			if (LIVE.containsKey(o) || middle(level, o).distanceTo(eye) > LOAD_DIST) continue;
			int[] size = ScreenGeometry.size(level, o);
			if (size == null) continue;
			int pw = Math.min(1920, size[0] * 120), ph = Math.min(1080, size[1] * 120);
			addRefererHandler();
			MCEFBrowser b = MCEF.createBrowser(url(e.getValue().videoId(), ScreenClient.elapsedSeconds(e.getValue()), e.getValue().muted()), false, pw, ph);
			// MCEF 預設會在網頁游標改變時切換滑鼠模式 → 遊戲中滑鼠跑出來。螢幕不需要游標，忽略
			b.setCursorChangeListener(cursor -> {});
			Live live = new Live(b, e.getValue().videoId(), e.getValue().start());
			live.muted = e.getValue().muted();
			AUDIO.put(b, live.audio);
			LIVE.put(o, live);
		}
		// 更新形狀、喇叭、音量
		for (var e : LIVE.entrySet()) {
			Live l = e.getValue();
			BlockState s = level.getBlockState(e.getKey());
			int[] size = ScreenGeometry.size(level, e.getKey());
			if (size == null) continue;
			if (size[0] != l.w || size[1] != l.h) {
				l.w = size[0]; l.h = size[1];
				l.browser.resize(Math.min(1920, l.w * 120), Math.min(1080, l.h * 120));
			}
			l.facing = s.getValue(LedPanelBlock.FACING);
			if (tick % 100 == 1) l.speakers = findSpeakers(level, e.getKey());
			updateSound(mc, l, e.getKey(), eye);
			ScreenClient.Playing p = ScreenClient.PLAYING.get(e.getKey());
			if (p != null) l.muted = p.muted();
			if (tick % 40 == 20 && p != null)
				l.browser.executeJavaScript("sync(" + ScreenClient.elapsedSeconds(p) + ")", l.browser.getURL(), 0);
			// 影片長度回報給伺服器（一支影片一次）
			if (!l.reported && tick % 20 == 5) {
				var rep = report(l.browser);
				try {
					double d = Double.parseDouble(rep.getOrDefault("d", "0"));
					if (d > 0 && l.videoId.equals(rep.get("v"))) {
						l.reported = true;
						System.out.println("[wotagei] screen " + e.getKey().toShortString() + " video " + l.videoId + " = " + d + "s");
						com.wotagei.Net.toServer(new com.wotagei.live.LiveNetwork.ScreenReport(e.getKey(), l.videoId, (int) (d * 1000)));
					}
				} catch (NumberFormatException ignored) {}
			}
		}
	}

	/** 螢幕附近 32 格內的喇叭（聲音從最近的喇叭出來；越多越大聲、傳越遠） */
	private static List<BlockPos> findSpeakers(Level level, BlockPos origin) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(origin.offset(-32, -10, -32), origin.offset(32, 16, 32))) {
			BlockState s = level.getBlockState(p);
			if (s.is(LiveContent.SPEAKER) || s.is(LiveContent.FLOOR_MONITOR)) out.add(p.immutable());
		}
		return out;
	}

	/** 聲音從離你最近的喇叭出來（沒有喇叭就從螢幕中間）；聲音斷了就重新接上 */
	private static void updateSound(Minecraft mc, Live l, BlockPos origin, Vec3 eye) {
		Vec3 src = Vec3.atLowerCornerOf(origin).add(0.5, l.h / 2.0, 0.5).add(Vec3.atLowerCornerOf(ScreenGeometry.right(l.facing).getNormal()).scale((l.w - 1) / 2.0));
		double best = 1e9;
		for (BlockPos sp : l.speakers) {
			double d = sp.getCenter().distanceTo(eye);
			if (d < best) { best = d; src = sp.getCenter(); }
		}
		var sm = mc.getSoundManager();
		if (l.muted) {
			// 連動的副螢幕: 只放畫面
			if (l.sound != null) { sm.stop(l.sound); l.sound = null; }
			if (tick % 100 == 0) l.browser.executeJavaScript("setVol(0)", l.browser.getURL(), 0);
			return;
		}
		if (!l.audio.gotAudio) return;
		// 現在聽的這面螢幕的節拍（ヲタ、玩家跟著打）
		ScreenClient.music(l.audio.beat, Vec3.atCenterOf(origin));
		if (l.sound != null && l.sound.speakers != l.speakers.size()) { sm.stop(l.sound); l.sound = null; }
		if (l.sound == null || !sm.isActive(l.sound)) {
			l.audio.clear();
			l.sound = l.audio.new Instance(src, l.speakers.size());
			sm.play(l.sound);
		} else l.sound.moveTo(src);
		if (tick % 100 == 0) l.browser.executeJavaScript("setVol(100)", l.browser.getURL(), 0);
	}

	private static void render(net.minecraftforge.client.event.RenderLevelStageEvent ctx) {
		if (LIVE.isEmpty()) return;
		Vec3 cam = ctx.getCamera().getPosition();
		Matrix4f mat = new Matrix4f(ctx.getPoseStack().last().pose());
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		RenderSystem.disableCull();
		RenderSystem.enablePolygonOffset();
		RenderSystem.polygonOffset(-3f, -3f);
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		for (var e : LIVE.entrySet()) {
			Live l = e.getValue();
			if (l.facing == null || l.w == 0) continue;
			int tex = l.browser.getRenderer().getTextureID();
			if (tex == 0) continue;
			Vec3 n = Vec3.atLowerCornerOf(l.facing.getNormal()), r = Vec3.atLowerCornerOf(ScreenGeometry.right(l.facing).getNormal());
			// 左下角（觀眾看過去）: 原點方塊中心 + 法線 0.502 − 右 0.5 − 上 0.5
			Vec3 bl = e.getKey().getCenter().add(n.scale(0.515)).subtract(r.scale(0.5)).subtract(0, 0.5, 0).subtract(cam);
			Vec3 br = bl.add(r.scale(l.w)), tl = bl.add(0, l.h, 0), tr = br.add(0, l.h, 0);
			RenderSystem.setShaderTexture(0, tex);
			BufferBuilder b = com.wotagei.client.Buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
			b.vertex(mat, (float) bl.x, (float) bl.y, (float) bl.z).uv(0, 1).color(255, 255, 255, 255).endVertex();
			b.vertex(mat, (float) br.x, (float) br.y, (float) br.z).uv(1, 1).color(255, 255, 255, 255).endVertex();
			b.vertex(mat, (float) tr.x, (float) tr.y, (float) tr.z).uv(1, 0).color(255, 255, 255, 255).endVertex();
			b.vertex(mat, (float) tl.x, (float) tl.y, (float) tl.z).uv(0, 0).color(255, 255, 255, 255).endVertex();
			BufferUploader.drawWithShader(b.end());
		}
		RenderSystem.polygonOffset(0f, 0f);
		RenderSystem.disablePolygonOffset();
		RenderSystem.enableCull();
	}

	private McefScreens() {}
}
