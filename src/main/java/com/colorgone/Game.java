package com.colorgone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * วงจรของเกม: SPIN (หมุนสุ่มสี) -> COUNTDOWN (Gone in Ns) -> SWEEP (ลบบล็อกที่ไม่ใช่สีนั้น) -> PAUSE
 * ทุกอย่างรันบนเธรดเซิร์ฟเวอร์ใน END_SERVER_TICK
 */
public final class Game {
	private enum Phase { SPIN, COUNTDOWN, SWEEP, PAUSE }

	/** UPDATE_CLIENTS(2) | UPDATE_KNOWN_SHAPE(16) | UPDATE_SUPPRESS_DROPS(32) */
	private static final int REMOVE_FLAGS = 2 | 16 | 32;
	private static final int SAMPLES_PER_PLAYER = 2500;
	private static final int MIN_SAMPLE_HITS = 4;

	private static final Random RNG = new Random();

	private static boolean running = false;
	private static Phase phase = Phase.SPIN;
	private static int ticks = 0;
	private static int nextSwitch = 0;
	private static int shownSecond = -1;
	private static int target = -1;
	private static int lastTarget = -1;

	private static final List<SweepTask> TASKS = new ArrayList<>();
	private static int[][] offsets = new int[0][];
	private static int offsetsRadius = -1;

	private static final class SweepTask {
		final ServerLevel level;
		final int cx;
		final int cy;
		final int cz;
		final int target;
		int index = 0;

		SweepTask(ServerLevel level, int cx, int cy, int cz, int target) {
			this.level = level;
			this.cx = cx;
			this.cy = cy;
			this.cz = cz;
			this.target = target;
		}
	}

	private Game() {
	}

	public static boolean isRunning() {
		return running;
	}

	public static void start() {
		running = true;
		enterSpin();
		TASKS.clear();
	}

	public static void stop() {
		running = false;
		TASKS.clear();
	}

	public static void reset() {
		running = false;
		TASKS.clear();
		target = -1;
		lastTarget = -1;
	}

	public static void tick(MinecraftServer server) {
		if (!running) {
			return;
		}
		if (server.getPlayerList().getPlayers().isEmpty()) {
			return;
		}
		switch (phase) {
			case SPIN -> tickSpin(server);
			case COUNTDOWN -> tickCountdown(server);
			case SWEEP -> tickSweep(server);
			case PAUSE -> tickPause();
		}
	}

	// ---------------------------------------------------------------- phases

	private static void enterSpin() {
		phase = Phase.SPIN;
		ticks = 0;
		nextSwitch = 0;
	}

	private static void tickSpin(MinecraftServer server) {
		Config cfg = Config.get();
		if (ticks >= nextSwitch) {
			Palette.NamedColor c = Palette.COLORS[RNG.nextInt(Palette.COLORS.length)];
			sendTitle(server, coloredName(c), Component.literal("Spinning...").withStyle(ChatFormatting.GRAY), 10);
			// ยิ่งใกล้จบ ยิ่งสลับช้าลง
			nextSwitch = ticks + 2 + (ticks * 6 / cfg.spinTicks);
		}
		ticks++;
		if (ticks >= cfg.spinTicks) {
			target = pickTarget(server);
			lastTarget = target;
			phase = Phase.COUNTDOWN;
			ticks = 0;
			shownSecond = -1;
		}
	}

	private static void tickCountdown(MinecraftServer server) {
		Config cfg = Config.get();
		int total = cfg.countdownSeconds * 20;
		int secondsLeft = (total - ticks + 19) / 20;
		if (secondsLeft != shownSecond) {
			shownSecond = secondsLeft;
			sendTitle(server,
				coloredName(Palette.COLORS[target]),
				Component.literal("Gone in " + secondsLeft + "s").withStyle(ChatFormatting.GOLD),
				30);
		}
		ticks++;
		if (ticks >= total) {
			beginSweep(server);
		}
	}

	private static void beginSweep(MinecraftServer server) {
		sendTitle(server,
			Component.literal("Gone!").withStyle(ChatFormatting.WHITE),
			Component.empty(),
			40);
		ensureOffsets(Config.get().radius);
		TASKS.clear();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.level() instanceof ServerLevel level) {
				BlockPos pos = player.blockPosition();
				TASKS.add(new SweepTask(level, pos.getX(), pos.getY(), pos.getZ(), target));
			}
		}
		phase = Phase.SWEEP;
		ticks = 0;
	}

	private static void tickSweep(MinecraftServer server) {
		if (TASKS.isEmpty()) {
			enterPause();
			return;
		}
		int perTask = Math.max(500, Config.get().maxChangesPerTick / TASKS.size());
		Iterator<SweepTask> it = TASKS.iterator();
		while (it.hasNext()) {
			if (runTask(it.next(), perTask)) {
				it.remove();
			}
		}
		if (TASKS.isEmpty()) {
			enterPause();
		}
	}

	private static void enterPause() {
		phase = Phase.PAUSE;
		ticks = 0;
	}

	private static void tickPause() {
		ticks++;
		if (ticks >= Config.get().pauseSeconds * 20) {
			enterSpin();
		}
	}

	// ----------------------------------------------------------------- sweep

	/** @return true เมื่อกวาดครบทุกคอลัมน์แล้ว */
	private static boolean runTask(SweepTask task, int budget) {
		Config cfg = Config.get();
		ServerLevel level = task.level;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		BlockState air = Blocks.AIR.defaultBlockState();
		int minY = Math.max(level.getMinY(), task.cy - cfg.down);
		int maxY = Math.min(level.getMaxY(), task.cy + cfg.up);
		int changes = 0;

		while (task.index < offsets.length) {
			int[] o = offsets[task.index++];
			int x = task.cx + o[0];
			int z = task.cz + o[1];
			if (!level.hasChunkAt(pos.set(x, task.cy, z))) {
				continue;
			}
			for (int y = minY; y <= maxY; y++) {
				pos.set(x, y, z);
				BlockState state = level.getBlockState(pos);
				int bucket = Palette.bucketOf(state, level, pos);
				if (bucket == Palette.AIR || bucket == Palette.UNTOUCHABLE || bucket == task.target) {
					continue;
				}
				level.setBlock(pos, air, REMOVE_FLAGS);
				changes++;
			}
			if (changes >= budget) {
				return false;
			}
		}
		return true;
	}

	/** คอลัมน์ (dx,dz) ในรัศมี r เรียงจากใกล้ตัวไปไกล — บล็อกจะหายเป็นระลอกจากตัวผู้เล่นออกไป */
	private static void ensureOffsets(int r) {
		if (r == offsetsRadius) {
			return;
		}
		List<int[]> list = new ArrayList<>();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz <= r * r) {
					list.add(new int[] {dx, dz});
				}
			}
		}
		list.sort(Comparator.comparingInt(a -> a[0] * a[0] + a[1] * a[1]));
		offsets = list.toArray(new int[0][]);
		offsetsRadius = r;
	}

	// ------------------------------------------------------------- targeting

	/** สุ่มสีเป้าหมาย โดยเลือกจากสีที่มีบล็อกอยู่ใกล้ผู้เล่นจริง (กันรอบที่ไม่มีทางรอด) */
	private static int pickTarget(MinecraftServer server) {
		Config cfg = Config.get();
		int n = Palette.COLORS.length;
		int[] counts = new int[n];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int r = cfg.radius;

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}
			BlockPos base = player.blockPosition();
			int minY = Math.max(level.getMinY(), base.getY() - cfg.down);
			int maxY = Math.min(level.getMaxY(), base.getY() + cfg.up);
			if (maxY < minY) {
				continue;
			}
			for (int i = 0; i < SAMPLES_PER_PLAYER; i++) {
				int x = base.getX() + RNG.nextInt(2 * r + 1) - r;
				int z = base.getZ() + RNG.nextInt(2 * r + 1) - r;
				int y = minY + RNG.nextInt(maxY - minY + 1);
				pos.set(x, y, z);
				if (!level.hasChunkAt(pos)) {
					continue;
				}
				int bucket = Palette.bucketOf(level.getBlockState(pos), level, pos);
				if (bucket >= 0) {
					counts[bucket]++;
				}
			}
		}

		List<Integer> candidates = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			if (i != lastTarget && counts[i] >= MIN_SAMPLE_HITS) {
				candidates.add(i);
			}
		}
		if (candidates.isEmpty()) {
			for (int i = 0; i < n; i++) {
				if (i != lastTarget) {
					candidates.add(i);
				}
			}
		}
		return candidates.get(RNG.nextInt(candidates.size()));
	}

	// ----------------------------------------------------------------- titles

	private static Component coloredName(Palette.NamedColor c) {
		return Component.literal(c.name())
			.withStyle(Style.EMPTY.withColor(TextColor.fromRgb(c.displayRgb())));
	}

	private static void sendTitle(MinecraftServer server, Component title, Component subtitle, int stayTicks) {
		var players = server.getPlayerList();
		players.broadcastAll(new ClientboundSetTitlesAnimationPacket(0, stayTicks, 5));
		players.broadcastAll(new ClientboundSetSubtitleTextPacket(subtitle));
		players.broadcastAll(new ClientboundSetTitleTextPacket(title));
	}
}
