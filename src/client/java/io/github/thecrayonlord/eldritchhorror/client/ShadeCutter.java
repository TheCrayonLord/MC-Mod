package io.github.thecrayonlord.eldritchhorror.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;

/**
 * Passes on a flat shade that lies on the water, without what of it would be inside a boat. A boat's floor is lower than
 * the water around it, so that the shade would otherwise lie over it.
 */
final class ShadeCutter implements VertexConsumer {
	/** Half the length and half the width of a boat, in blocks, up to the middle of its planks. */
	private static final double HALF_LENGTH = 15 / 16.0;
	private static final double HALF_WIDTH = 9 / 16.0;

	/** A boat, seen from above: its middle, and its heading in degrees. */
	record Boat(double x, double z, double yaw) {
	}

	record Corner(double x, double y, double z, double u, double v) {
		private Corner towards(Corner other, double share) {
			return new Corner(x + share * (other.x - x), y + share * (other.y - y), z + share * (other.z - z),
					u + share * (other.u - u), v + share * (other.v - v));
		}
	}

	private final VertexConsumer target;
	private final List<Boat> boats;
	private final List<Corner> quad = new ArrayList<>(4);

	ShadeCutter(VertexConsumer target, List<Boat> boats) {
		this.target = target;
		this.boats = boats;
	}

	@Override
	public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX,
			float normalY, float normalZ) {
		quad.add(new Corner(x, y, z, u, v));
		if (quad.size() < 4) {
			return;
		}
		for (List<Corner> piece : cut(quad, boats)) {
			// As many quads as it takes. The last of them may have two corners in one place.
			for (int i = 1; i < piece.size() - 1; i += 2) {
				for (Corner corner : List.of(piece.get(0), piece.get(i), piece.get(i + 1),
						piece.get(Math.min(i + 2, piece.size() - 1)))) {
					target.addVertex((float) corner.x, (float) corner.y, (float) corner.z, color, (float) corner.u,
							(float) corner.v, overlay, light, normalX, normalY, normalZ);
				}
			}
		}
		quad.clear();
	}

	/** What is left of a shape outside all boats. None of its pieces overlap. */
	static List<List<Corner>> cut(List<Corner> shape, List<Boat> boats) {
		List<List<Corner>> pieces = List.of(List.copyOf(shape));
		for (Boat boat : boats) {
			List<List<Corner>> left = new ArrayList<>();
			for (List<Corner> piece : pieces) {
				cut(piece, boat, left);
			}
			pieces = left;
		}
		return pieces;
	}

	private static void cut(List<Corner> shape, Boat boat, List<List<Corner>> left) {
		double ahead = Math.toRadians(boat.yaw);
		List<Corner> inside = shape;
		for (int side = 0; side < 4 && !inside.isEmpty(); side++) {
			double out = ahead + side * Math.PI / 2;
			double[] distances = new double[inside.size()];
			for (int i = 0; i < distances.length; i++) {
				Corner corner = inside.get(i);
				distances[i] = -Math.sin(out) * (corner.x - boat.x) + Math.cos(out) * (corner.z - boat.z)
						- (side % 2 == 0 ? HALF_LENGTH : HALF_WIDTH);
			}
			List<Corner> outside = part(inside, distances, 1);
			if (!outside.isEmpty()) {
				left.add(outside);
			}
			inside = part(inside, distances, -1);
		}
	}

	/** The part of a shape on one side of a line. Empty if it only touches that line. */
	private static List<Corner> part(List<Corner> shape, double[] distances, int sign) {
		List<Corner> part = new ArrayList<>();
		boolean any = false;
		for (int i = 0; i < distances.length; i++) {
			int next = (i + 1) % distances.length;
			double here = sign * distances[i];
			double there = sign * distances[next];
			any |= here > 0;
			if (here >= 0) {
				part.add(shape.get(i));
			}
			if (here * there < 0) {
				part.add(shape.get(i).towards(shape.get(next), here / (here - there)));
			}
		}
		return any ? part : List.of();
	}

	/* Models only ever call the method above, which has all of a corner at once. */

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setColor(int color) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setUv3(float u, float v) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		throw new UnsupportedOperationException();
	}

	@Override
	public VertexConsumer setLineWidth(float width) {
		throw new UnsupportedOperationException();
	}
}
