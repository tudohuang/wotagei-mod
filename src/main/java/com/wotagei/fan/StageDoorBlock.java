package com.wotagei.fan;

import net.minecraft.world.level.block.Block;

/** 楽屋口（出入口）: 旁邊要放待機エリア。衝到門前的人スタッフ會處理；規制退場後在待機エリア乖乖等，可能會有好事 */
public class StageDoorBlock extends FacingBlock {
	public StageDoorBlock(Properties p) {
		super(p, Block.box(0, 0, 0, 16, 16, 16));
	}
}
