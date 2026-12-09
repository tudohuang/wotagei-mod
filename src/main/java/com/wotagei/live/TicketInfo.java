package com.wotagei.live;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.RandomSource;

/**
 * 電子票的內容。tier: 0 = 一般席, 1 = A席, 2 = S席。used = 已經入場（もぎり済み）或作廢。
 */
public record TicketInfo(int day, int tier, String seat, boolean used, int number) {
	public static final Codec<TicketInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("day").forGetter(TicketInfo::day),
			Codec.INT.fieldOf("tier").forGetter(TicketInfo::tier),
			Codec.STRING.fieldOf("seat").forGetter(TicketInfo::seat),
			Codec.BOOL.fieldOf("used").forGetter(TicketInfo::used),
			Codec.INT.optionalFieldOf("number", 0).forGetter(TicketInfo::number)
	).apply(i, TicketInfo::new));


	public static final String[] TIER_KEYS = {"general", "a", "s"};
	/** 當選率: 一般 100%、A 30%、S 5% */
	public static final float[] WIN_RATE = {1f, 0.30f, 0.05f};

	public TicketInfo markUsed() {
		return new TicketInfo(day, tier, seat, true, number);
	}

	/** 整理番號（入場順序）: S 席 1～30、A 席 1～200、一般 1～1500 */
	public static int randomNumber(int tier, RandomSource r) {
		return 1 + r.nextInt(tier == 2 ? 30 : tier == 1 ? 200 : 1500);
	}

	/** 依席種隨機產生座位文字（翻譯鍵用 | 分隔參數，顯示時組回去） */
	public static String randomSeat(int tier, RandomSource r) {
		return switch (tier) {
			case 2 -> "arena|A" + (1 + r.nextInt(3)) + "|" + (1 + r.nextInt(8)) + "|" + (1 + r.nextInt(30));
			case 1 -> r.nextBoolean()
					? "arena|C" + (1 + r.nextInt(6)) + "|" + (10 + r.nextInt(25)) + "|" + (1 + r.nextInt(40))
					: "stand1|" + (1 + r.nextInt(30)) + "|" + (1 + r.nextInt(60));
			default -> switch (r.nextInt(3)) {
				case 0 -> "stand3|" + (1 + r.nextInt(40)) + "|" + (1 + r.nextInt(80));
				case 1 -> "obstructed|" + (1 + r.nextInt(20)) + "|" + (1 + r.nextInt(50));
				default -> "standing|" + (1 + r.nextInt(2000));
			};
		};
	}
}
