package com.wotagei.client.fan;

import com.wotagei.fan.ShowProgram;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** 曲庫: .minecraft/wotagei/songs/*.txt，一個檔案一首（和節目單同格式，連時間點特效） */
public final class SongLibrary {
	public static Path dir() {
		Path d = FMLPaths.GAMEDIR.get().resolve("wotagei").resolve("songs");
		try { Files.createDirectories(d); } catch (Exception ignored) {}
		return d;
	}

	public static List<String> list() {
		List<String> out = new ArrayList<>();
		File[] fs = dir().toFile().listFiles((d, n) -> n.toLowerCase().endsWith(".txt"));
		if (fs != null) for (File f : fs) out.add(f.getName().substring(0, f.getName().length() - 4));
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** 存檔，回傳曲庫裡的名字（失敗 = null） */
	public static String save(ShowProgram.Step s) {
		String base = s.title != null && !s.title.isBlank() ? s.title : s.video != null ? s.video : "song";
		String name = base.replaceAll("[\\\\/:*?\"<>|#\\r\\n]", "_").trim();
		if (name.length() > 40) name = name.substring(0, 40);
		boolean wasEncore = s.encore;
		s.encore = false;
		String text = ShowProgram.write(List.of(s), null, null);
		s.encore = wasEncore;
		try {
			Files.writeString(dir().resolve(name + ".txt"), text, StandardCharsets.UTF_8);
			return name;
		} catch (Exception e) {
			return null;
		}
	}

	/** 讀一首（新的 Step，可以直接加進節目單） */
	public static ShowProgram.Step load(String name) {
		try {
			String text = Files.readString(dir().resolve(name + ".txt"), StandardCharsets.UTF_8);
			for (ShowProgram.Step s : ShowProgram.parse(text).steps) if (s.kind == ShowProgram.Kind.SONG) return s;
		} catch (Exception ignored) {}
		return null;
	}

	private SongLibrary() {}
}
