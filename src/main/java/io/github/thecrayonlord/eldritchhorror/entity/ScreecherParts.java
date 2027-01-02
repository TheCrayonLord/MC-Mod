package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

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
		for (int index = 0; index < ScreecherBody.PARTS; index++) {
			ScreecherPart part = find(index);
			if (part != null) {
				owner.motion().place(index, part);
			} else {
				add(level, index);
			}
		}
	}

	private void add(ServerLevel level, int index) {
		ScreecherPart part = new ScreecherPart(owner, index);
		owner.motion().place(index, part);
		if (level.isLoaded(part.blockPosition())) {
			parts.add(part);
			level.addFreshEntity(part);
		}
	}

	private @Nullable ScreecherPart find(int index) {
		for (int i = 0; i < parts.size(); i++) {
			if (parts.get(i).index() == index) {
				return parts.get(i);
			}
		}
		return null;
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
