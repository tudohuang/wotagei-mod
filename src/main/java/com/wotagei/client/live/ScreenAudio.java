package com.wotagei.client.live;

import com.wotagei.WotageiMod;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.world.phys.Vec3;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 大螢幕的聲音: Chromium 交出來的 PCM（單聲道）→ Minecraft 音效引擎的串流音效。
 * 所以聲音會從喇叭的位置發出來、有距離衰減和左右聲道、跟著「唱片機」音量、遊戲暫停也會停。
 */
public final class ScreenAudio {
	/** 串流音效的假檔名 → 音源（SoundBufferLibraryMixin 用） */
	public static final Map<String, ScreenAudio> BY_KEY = new ConcurrentHashMap<>();
	private static final AtomicInteger NEXT = new AtomicInteger();
	public static final String PREFIX = "screen_stream_";
	private static final float RANGE = 48;

	final String key = PREFIX + NEXT.incrementAndGet();
	volatile int sampleRate = 48000;
	volatile boolean gotAudio;
	/** 這面螢幕聲音的節拍 */
	public final BeatTracker beat = new BeatTracker();

	// 環形緩衝（16-bit）
	private final short[] ring = new short[48000 * 4];
	private int head, size;

	ScreenAudio() {
		BY_KEY.put(key, this);
	}

	void close() {
		BY_KEY.remove(key);
	}

	/** Chromium 的音訊執行緒呼叫 */
	synchronized void push(float[] data, int frames) {
		gotAudio = true;
		beat.push(data, frames, sampleRate);
		int n = Math.min(frames, data.length);
		for (int i = 0; i < n; i++) {
			float f = Math.max(-1f, Math.min(1f, data[i]));
			ring[(head + size) % ring.length] = (short) (f * 32767);
			if (size < ring.length) size++;
			else head = (head + 1) % ring.length;
		}
	}

	synchronized void clear() {
		head = size = 0;
	}

	/** 音效引擎的執行緒呼叫: 有多少給多少；不夠就補一點靜音（音源斷掉會被當成播完） */
	private synchronized ByteBuffer read(int maxBytes) {
		int rate = sampleRate;
		int maxBacklog = rate * 35 / 100;           // 積太多（例如遊戲暫停過）就丟掉舊的，聲音才跟得上畫面
		if (size > maxBacklog) { int drop = size - rate / 10; head = (head + drop) % ring.length; size -= drop; }
		int min = rate * 6 / 100;                   // 至少 60ms
		int frames = Math.min(Math.max(size, min), Math.max(min, maxBytes / 2));
		ByteBuffer buf = org.lwjgl.BufferUtils.createByteBuffer(frames * 2).order(ByteOrder.nativeOrder());
		int take = Math.min(size, frames);
		for (int i = 0; i < take; i++) buf.putShort(ring[(head + i) % ring.length]);
		head = (head + take) % ring.length;
		size -= take;
		for (int i = take; i < frames; i++) buf.putShort((short) 0);
		buf.flip();
		return buf;
	}

	public AudioStream newStream() {
		AudioFormat fmt = new AudioFormat(sampleRate, 16, 1, true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
		return new AudioStream() {
			@Override public AudioFormat getFormat() { return fmt; }
			@Override public ByteBuffer read(int size) { return ScreenAudio.this.read(size); }
			@Override public void close() {}
		};
	}

	/** 跟著最近的喇叭移動的串流音效 */
	/** 全場合唱中: 影片聲音壓低，聽得到大家唱 */
	public static volatile long duckUntil;

	final class Instance extends AbstractTickableSoundInstance {
		private float baseVolume;
		/** 聽得到的距離: PA 喇叭越多越遠、越大聲 */
		final int range;
		final int speakers;

		Instance(Vec3 pos, int speakers) {
			super(SoundEvent.createVariableRangeEvent(WotageiMod.id(key)), SoundSource.RECORDS, RandomSource.create());
			x = pos.x; y = pos.y; z = pos.z;
			looping = false;
			// 距離衰減自己算（原版的線性衰減在大場館後排會整個聽不到）
			attenuation = SoundInstance.Attenuation.NONE;
			this.speakers = speakers;
			this.range = (int) Math.min(200, Math.max(64, 40 + speakers * 10));
			this.volume = this.baseVolume = Math.min(1f, 0.55f + speakers * 0.06f);
		}

		/** 前 20 格全音量；之後到 range 慢慢降到 40%（場館最後面也聽得到）；超過 range 再 24 格內淡出 */
		private float falloff() {
			var pl = net.minecraft.client.Minecraft.getInstance().player;
			if (pl == null) return 1f;
			double d = Math.sqrt(pl.distanceToSqr(x, y, z));
			if (d <= 20) return 1f;
			if (d <= range) return (float) (1 - 0.6 * (d - 20) / Math.max(1, range - 20));
			return (float) Math.max(0, 0.4 * (1 - (d - range) / 24));
		}

		void moveTo(Vec3 p) {
			x = p.x; y = p.y; z = p.z;
		}

		void end() {
			stop();
		}

		@Override
		public WeighedSoundEvents resolve(SoundManager manager) {
			ResourceLocation loc = WotageiMod.id(key);
			sound = new Sound(loc.toString(), ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, range);
			return new WeighedSoundEvents(loc, null);
		}

		@Override
		public void tick() {
			if (!BY_KEY.containsKey(key)) stop();
			float target = (System.currentTimeMillis() < duckUntil ? baseVolume * 0.3f : baseVolume) * falloff();
			volume += (target - volume) * 0.15f;
		}
	}
}
