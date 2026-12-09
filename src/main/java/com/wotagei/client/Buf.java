package com.wotagei.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

/** 1.20.1 的 BufferBuilder 要先 begin */
public final class Buf {
	public static BufferBuilder begin(VertexFormat.Mode mode, VertexFormat format) {
		BufferBuilder b = Tesselator.getInstance().getBuilder();
		b.begin(mode, format);
		return b;
	}

	private Buf() {}
}
