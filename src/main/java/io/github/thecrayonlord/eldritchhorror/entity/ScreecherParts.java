package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Sees to it on the server that a screecher has its parts for as long as it is there itself. */
final class ScreecherParts {
	private final ScreecherEntity owner;
	private final List<ScreecherPart> parts = new ArrayList<>();

	ScreecherParts(ScreecherEntity owner) {
		this.owner = owner;
	}

	/** To be called once it has moved. */
	void tick(ServerLevel level) {
		// They go with the land that they are in, which need not be where the rest of it is.
		parts.removeIf(Entity::isRemoved);
		List<ScreecherBody.Box> boxes = owner.motion().parts();
		for (int index = 0; index < boxes.size(); index++) {
			ScreecherBody.Box box = boxes.get(index);
			ScreecherPart part = find(index);
			if (part != null) {
				part.place(box);
			} else if (level.isLoaded(BlockPos.containing(box.x(), box.y(), box.z()))) {
				part = new ScreecherPart(owner, index);
				part.place(box);
				parts.add(part);
				level.addFreshEntity(part);
			}
		}
	}

	private ScreecherPart find(int index) {
		return parts.stream().filter(part -> part.index() == index).findFirst().orElse(null);
	}

	/**
	 * To be called as it goes. When land unloads, the game is going through what is on it, and takes those of them that
	 * are there too. The rest must wait until it is done.
	 */
	void remove(ServerLevel level, Entity.RemovalReason reason) {
		List<ScreecherPart> left = List.copyOf(parts);
		parts.clear();
		if (reason.shouldSave()) {
			MinecraftServer server = level.getServer();
			server.schedule(server.wrapRunnable(() -> left.stream().filter(part -> !part.isRemoved()).forEach(Entity::discard)));
		} else {
			left.forEach(Entity::discard);
		}
	}
}
