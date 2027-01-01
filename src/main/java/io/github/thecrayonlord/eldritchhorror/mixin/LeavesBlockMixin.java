package io.github.thecrayonlord.eldritchhorror.mixin;

import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

/** Lets the screecher, and nothing else, move through leaves. The game has no other way to say so. */
@Mixin(LeavesBlock.class)
abstract class LeavesBlockMixin extends Block {
	private LeavesBlockMixin(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return context instanceof EntityCollisionContext of && of.getEntity() instanceof ScreecherEntity
				? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
	}
}
