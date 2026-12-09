package com.wotagei.client.live;

/**
 * 從螢幕播出來的聲音抓節拍: 低頻（大鼓、貝斯）的能量突然變大 = 拍點候選，
 * 自相關找出週期（BPM），再找拍點落在哪（相位）。Chromium 的音訊執行緒呼叫 push。
 */
public final class BeatTracker {
	private static final int HOP = 1024, HISTORY = 400;          // 約 21ms 一格，看最近約 8.5 秒
	/** 聲音從 Chromium 出來到喇叭播出的大約延遲 */
	private static final long LATENCY_NANOS = 120_000_000L;

	private final float[] onset = new float[HISTORY];
	private final long[] hopTime = new long[HISTORY];
	private int count, write;
	private float low, prevLog, acc;
	private int inHop;
	private float energy, loud;

	/** 結果（其他執行緒讀） */
	public volatile float bpm;
	public volatile long anchorNanos, updatedNanos;
	private float candidate;
	private int agree;

	void push(float[] data, int frames, int sampleRate) {
		float a = (float) (1 - Math.exp(-2 * Math.PI * 160.0 / sampleRate));
		int n = Math.min(frames, data.length);
		for (int i = 0; i < n; i++) {
			float x = data[i];
			low += a * (x - low);
			energy += low * low;
			loud += x * x;
			if (++inHop < HOP) continue;
			float e = energy / HOP, rms = (float) Math.sqrt(loud / HOP);
			inHop = 0;
			energy = 0;
			loud = 0;
			float lg = (float) Math.log(1e-7 + e);
			float on = rms < 0.005f ? 0 : Math.max(0, lg - prevLog);
			prevLog = lg;
			onset[write] = on;
			hopTime[write] = System.nanoTime();
			write = (write + 1) % HISTORY;
			if (count < HISTORY) count++;
			if (++acc >= 24) { acc = 0; analyze(sampleRate); }
		}
	}

	private float at(int back) {
		return onset[Math.floorMod(write - 1 - back, HISTORY)];
	}

	private void analyze(int sampleRate) {
		if (count < 240) return;
		int n = count;
		double hopSec = (double) HOP / sampleRate;
		int minLag = (int) Math.floor(60.0 / 190 / hopSec), maxLag = (int) Math.ceil(60.0 / 80 / hopSec);
		double best = 0, mean = 0;
		int bestLag = -1;
		double[] score = new double[maxLag + 2];
		for (int lag = minLag; lag <= maxLag + 1; lag++) {
			double s = 0;
			for (int i = 0; i + lag < n; i++) s += at(i) * at(i + lag);
			s /= (n - lag);
			score[lag] = s;
		}
		for (int lag = minLag; lag <= maxLag; lag++) {
			double b = 60.0 / (lag * hopSec);
			// 偶像歌常見 120～190，輕微偏好 150 附近（避免抓成半速）
			double w = Math.exp(-Math.pow(Math.log(b / 150.0) / 0.45, 2));
			double s = score[lag] * (0.55 + 0.45 * w);
			mean += s;
			if (s > best) { best = s; bestLag = lag; }
		}
		mean /= (maxLag - minLag + 1);
		if (bestLag < 0 || best < mean * 1.25 || best <= 0) return;
		// 拋物線內插讓週期不是整數格
		double y0 = score[bestLag - 1 < minLag ? bestLag : bestLag - 1], y1 = score[bestLag], y2 = score[bestLag + 1];
		double denom = y0 - 2 * y1 + y2, shift = denom == 0 ? 0 : 0.5 * (y0 - y2) / denom;
		double period = bestLag + Math.max(-0.5, Math.min(0.5, shift));
		float found = (float) (60.0 / (period * hopSec));

		// 連續兩次一樣才換（不會一下子跳來跳去）
		if (bpm > 0 && Math.abs(found - bpm) / bpm < 0.04f) {
			bpm = bpm * 0.7f + found * 0.3f;
		} else if (candidate > 0 && Math.abs(found - candidate) / candidate < 0.04f) {
			if (++agree >= 2) { bpm = found; agree = 0; }
		} else {
			candidate = found;
			agree = 1;
		}
		if (bpm <= 0) return;
		// 相位: 拍點落在哪一格最整齊
		double p = 60.0 / bpm / hopSec;
		int bestOff = 0;
		double bestSum = -1;
		for (int off = 0; off < (int) Math.ceil(p); off++) {
			double s = 0;
			for (int k = 0; ; k++) {
				int idx = (int) Math.round(off + k * p);
				if (idx >= n) break;
				s += at(idx) * (k < 4 ? 1.5 : 1);
			}
			if (s > bestSum) { bestSum = s; bestOff = off; }
		}
		long last = hopTime[Math.floorMod(write - 1, HISTORY)];
		anchorNanos = last - (long) (bestOff * hopSec * 1e9) + LATENCY_NANOS;
		updatedNanos = System.nanoTime();
	}

	/** 現在是第幾拍（小數）；還沒抓到 = NaN */
	public double beatsNow() {
		float b = bpm;
		if (b <= 0 || System.nanoTime() - updatedNanos > 4_000_000_000L) return Double.NaN;
		return (System.nanoTime() - anchorNanos) / 1e9 * b / 60.0;
	}
}
