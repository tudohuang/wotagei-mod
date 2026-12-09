package com.wotagei.fan;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 場館地板（怪物不會生）。zone = 區塊編號（0 = 走道、不屬於任何區）。
 * ヲタ會記住自己第一次站上的區，之後只在那一區裡活動。
 * 結構裡用方塊狀態標記，所以不管結構怎麼旋轉都對得上。
 */
public class ZoneFloorBlock extends Block {
	public static final IntegerProperty ZONE = IntegerProperty.create("zone", 0, 9);

	public ZoneFloorBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(ZONE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(ZONE);
	}
}
