package com.wotagei.client.fan;

import com.mojang.blaze3d.platform.NativeImage;
import com.wotagei.WotageiMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 讀 .minecraft/wotagei/images 裡的圖片變成貼圖。檔案改了會自動重讀（每 2 秒檢查一次） */
public final class PhotoImages {
	public record Img(ResourceLocation tex, int w, int h) {}

	private record Entry(Img img, long modified, long checkedAt) {}

	private static final Map<String, Entry> CACHE = new HashMap<>();
	private static final int MAX_SIDE = 2048;
	private static final long MAX_BYTES = 20L << 20;
	private static final java.net.http.HttpClient HTTP = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.NORMAL).connectTimeout(java.time.Duration.ofSeconds(10)).build();
	/** 網址: 下載中／失敗的狀態 */
	private static final Map<String, String> STATUS = new HashMap<>();
	private static int ids;

	public static Path dir() {
		Path d = FMLPaths.GAMEDIR.get().resolve("wotagei").resolve("images");
		try { Files.createDirectories(d); } catch (Exception ignored) {}
		return d;
	}

	public static List<String> list() {
		List<String> out = new ArrayList<>();
		File[] fs = dir().toFile().listFiles();
		if (fs != null) for (File f : fs) {
			String n = f.getName().toLowerCase(Locale.ROOT);
			if (f.isFile() && (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg"))) out.add(f.getName());
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** 找不到／讀不了 = null */
	public static Img get(String name) {
		if (name == null || name.isEmpty()) return null;
		if (com.wotagei.fan.PhotoPanelBlockEntity.isUrl(name)) return url(name);
		long now = System.currentTimeMillis();
		Entry e = CACHE.get(name);
		if (e != null && now - e.checkedAt() < 2000) return e.img();
		File f = dir().resolve(name).toFile();
		long mod = f.isFile() ? f.lastModified() : -1;
		if (e != null && e.modified() == mod) {
			CACHE.put(name, new Entry(e.img(), mod, now));
			return e.img();
		}
		if (e != null && e.img() != null) Minecraft.getInstance().getTextureManager().release(e.img().tex());
		Img img = mod < 0 ? null : load(f);
		CACHE.put(name, new Entry(img, mod, now));
		return img;
	}

/** 網址的狀態文字（null = 已載入） */
	public static String status(String url) {
		return STATUS.get(url);
	}

	private static Img url(String url) {
		Entry e = CACHE.get(url);
		if (e != null) return e.img();
		if (STATUS.containsKey(url)) return null;
		STATUS.put(url, "下載中…");
		var req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(20)).header("User-Agent", "Mozilla/5.0 (Minecraft mod image panel)").build();
		HTTP.sendAsync(req, java.net.http.HttpResponse.BodyHandlers.ofInputStream()).thenAccept(res -> {
			try (var in = res.body()) {
				if (res.statusCode() != 200) { STATUS.put(url, "下載失敗 HTTP " + res.statusCode()); return; }
				byte[] data = in.readNBytes((int) MAX_BYTES + 1);
				if (data.length > MAX_BYTES) { STATUS.put(url, "圖片太大（上限 20MB）"); return; }
				BufferedImage src = ImageIO.read(new java.io.ByteArrayInputStream(data));
				if (src == null) { STATUS.put(url, "不是圖片（PNG/JPG/GIF/BMP）"); return; }
				Minecraft.getInstance().execute(() -> {
					Img img = upload(src);
					CACHE.put(url, new Entry(img, 0, 0));
					STATUS.remove(url);
				});
			} catch (Exception ex) {
				STATUS.put(url, "下載失敗");
			}
		}).exceptionally(ex -> { STATUS.put(url, "連不上"); return null; });
		return null;
	}

	/** 重新下載（設定畫面按「重新整理」） */
	public static void forget(String url) {
		Entry e = CACHE.remove(url);
		if (e != null && e.img() != null) Minecraft.getInstance().getTextureManager().release(e.img().tex());
		STATUS.remove(url);
	}

	private static Img load(File f) {
		try {
			BufferedImage src = ImageIO.read(f);
			return src == null ? null : upload(src);
		} catch (Exception ex) {
			return null;
		}
	}

	private static Img upload(BufferedImage src) {
		try {
			if (src == null) return null;
			int w = src.getWidth(), h = src.getHeight();
			float k = Math.min(1f, (float) MAX_SIDE / Math.max(w, h));
			int tw = Math.max(1, Math.round(w * k)), th = Math.max(1, Math.round(h * k));
			NativeImage ni = new NativeImage(tw, th, false);
			for (int y = 0; y < th; y++) for (int x = 0; x < tw; x++) {
				int argb = src.getRGB(Math.min(w - 1, (int) (x / k)), Math.min(h - 1, (int) (y / k)));
				// NativeImage 是 ABGR
				int a = argb >>> 24, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
				ni.setPixelRGBA(x, y, (a << 24) | (b << 16) | (g << 8) | r);
			}
			ResourceLocation id = WotageiMod.id("photo/" + (ids++));
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(ni));
			return new Img(id, w, h);
		} catch (Exception ex) {
			return null;
		}
	}

	private PhotoImages() {}
}
