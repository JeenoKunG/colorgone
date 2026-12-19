package com.colorgone;

import java.util.IdentityHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * จัดบล็อกทุกชนิดลงในถังสีที่มีชื่อ โดยใช้ "สีบนแผนที่" (MapColor) ของบล็อก
 * แล้วหาสีในพาเลตต์ที่ใกล้ที่สุด ทำงานฝั่งเซิร์ฟเวอร์ล้วนๆ ไม่ต้องใช้เท็กซ์เจอร์
 */
public final class Palette {
	public static final int AIR = -1;
	public static final int UNTOUCHABLE = -2; // เช่น bedrock, barrier — ไม่ลบ
	public static final int COLORLESS = -3;   // บล็อกที่ไม่มีสีบนแผนที่ (กระจก, ไม้กระดาน ฯลฯ ที่เป็น NONE)

	public record NamedColor(String name, int rgb) {
		/** สีสำหรับโชว์ตัวอักษร: ถ้ามืดมากจะปรับให้อ่านออก */
		public int displayRgb() {
			int r = (rgb >> 16) & 255;
			int g = (rgb >> 8) & 255;
			int b = rgb & 255;
			int lum = (r * 299 + g * 587 + b * 114) / 1000;
			if (lum >= 70) {
				return rgb;
			}
			r = (r + 136) / 2;
			g = (g + 136) / 2;
			b = (b + 136) / 2;
			return (r << 16) | (g << 8) | b;
		}
	}

	public static final NamedColor[] COLORS = {
		new NamedColor("White", 0xF5F5F5),
		new NamedColor("Cream", 0xF7E9A3),
		new NamedColor("Silver", 0xBFBFBF),
		new NamedColor("Grey", 0x808080),
		new NamedColor("Charcoal", 0x484848),
		new NamedColor("Black", 0x141414),
		new NamedColor("Fuliginous", 0x3A2A24),
		new NamedColor("Brown", 0x6B4423),
		new NamedColor("Tan", 0xB89A66),
		new NamedColor("Maroon", 0x701818),
		new NamedColor("Red", 0xD02828),
		new NamedColor("Coquelicot", 0xFF3800),
		new NamedColor("Orange", 0xF08020),
		new NamedColor("Yellow", 0xE8E030),
		new NamedColor("Lime", 0x80D020),
		new NamedColor("Green", 0x2E8B2E),
		new NamedColor("Olive", 0x6B7B2A),
		new NamedColor("Teal", 0x1F8C8C),
		new NamedColor("Cyan", 0x40D0E0),
		new NamedColor("Sky", 0x6699D8),
		new NamedColor("Blue", 0x2848C8),
		new NamedColor("Perse", 0x34406E),
		new NamedColor("Purple", 0x8030C0),
		new NamedColor("Magenta", 0xD040D0),
		new NamedColor("Pink", 0xF28CA8),
	};

	private static final IdentityHashMap<BlockState, Integer> CACHE = new IdentityHashMap<>();

	private Palette() {
	}

	/** คืนค่า index ใน COLORS (>= 0) หรือค่าลบถ้าเป็นอากาศ/ลบไม่ได้/ไม่มีสี */
	public static int bucketOf(BlockState state, ServerLevel level, BlockPos pos) {
		Integer cached = CACHE.get(state);
		if (cached != null) {
			return cached;
		}
		int value = classify(state, level, pos);
		CACHE.put(state, value);
		return value;
	}

	private static int classify(BlockState state, ServerLevel level, BlockPos pos) {
		if (state.isAir()) {
			return AIR;
		}
		if (state.getDestroySpeed(level, pos) < 0.0F) {
			return UNTOUCHABLE;
		}
		MapColor mapColor = state.getMapColor(level, pos);
		if (mapColor == MapColor.NONE) {
			return COLORLESS;
		}
		return nearest(mapColor.col);
	}

	private static int nearest(int rgb) {
		int best = 0;
		long bestDist = Long.MAX_VALUE;
		for (int i = 0; i < COLORS.length; i++) {
			long d = distance(rgb, COLORS[i].rgb());
			if (d < bestDist) {
				bestDist = d;
				best = i;
			}
		}
		return best;
	}

	/** ระยะสี "redmean" — ใกล้เคียงสายตามนุษย์กว่า RGB ธรรมดา */
	private static long distance(int c1, int c2) {
		int r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
		int r2 = (c2 >> 16) & 255, g2 = (c2 >> 8) & 255, b2 = c2 & 255;
		int rmean = (r1 + r2) / 2;
		int dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
		return (long) (((512 + rmean) * dr * dr) >> 8) + 4L * dg * dg + (long) (((767 - rmean) * db * db) >> 8);
	}
}
