package com.wotagei.live;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 大螢幕的形狀: 從任一片 LED 找到左下角（從觀眾看過去）當作「原點」，再往右、往上數出寬高。
 * 觀眾的右手方向 = FACING 逆時針轉 90°。
 */
public final class ScreenGeometry {
	public static Direction right(Direction facing) {
		return facing.getCounterClockWise();
	}

	private static boolean panel(BlockGetter level, BlockPos p, Direction facing) {
		BlockState s = level.getBlockState(p);
		return s.is(LiveContent.LED_PANEL) && s.getValue(LedPanelBlock.FACING) == facing;
	}

	/** 左下角；不是 LED 就回傳原位置 */
	public static BlockPos origin(BlockGetter level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (!s.is(LiveContent.LED_PANEL)) return pos;
		Direction f = s.getValue(LedPanelBlock.FACING), left = right(f).getOpposite();
		BlockPos p = pos;
		for (int guard = 0; guard < 128; guard++) {
			boolean moved = false;
			while (panel(level, p.below(), f)) { p = p.below(); moved = true; }
			while (panel(level, p.relative(left), f)) { p = p.relative(left); moved = true; }
			if (!moved) break;
		}
		return p;
	}

	/** {寬, 高}（格）；原點不是 LED = null */
	public static int[] size(BlockGetter level, BlockPos origin) {
		BlockState s = level.getBlockState(origin);
		if (!s.is(LiveContent.LED_PANEL)) return null;
		Direction f = s.getValue(LedPanelBlock.FACING), r = right(f);
		int w = 1, h = 1;
		while (w < 32 && panel(level, origin.relative(r, w), f)) w++;
		while (h < 18 && panel(level, origin.above(h), f)) h++;
		return new int[]{w, h};
	}

	/** YouTube 網址 → 影片 ID（11 碼）；不是 YouTube = null */
	public static String youtubeId(String url) {
		if (url == null) return null;
		url = url.trim();
		var m = java.util.regex.Pattern.compile("(?:youtu\\.be/|[?&]v=|/shorts/|/live/|/embed/)([A-Za-z0-9_-]{11})").matcher(url);
		if (m.find()) return m.group(1);
		return url.matches("[A-Za-z0-9_-]{11}") ? url : null;
	}

	private ScreenGeometry() {}
}
