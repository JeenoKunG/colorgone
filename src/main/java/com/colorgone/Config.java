package com.colorgone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** ตั้งค่าอยู่ที่ config/colorgone.json (สร้างให้อัตโนมัติตอนรันครั้งแรก) */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();

	/** นับถอยหลังกี่วินาทีก่อนบล็อกจะหาย */
	public int countdownSeconds = 10;
	/** หมุนสุ่มสีนานกี่ tick (20 tick = 1 วินาที) */
	public int spinTicks = 60;
	/** พักกี่วินาทีหลังบล็อกหาย ก่อนเริ่มรอบใหม่ */
	public int pauseSeconds = 5;
	/** รัศมีแนวนอนรอบตัวผู้เล่นที่บล็อกจะหาย (บล็อก) */
	public int radius = 32;
	/** ลึกลงไปจากตัวผู้เล่นกี่บล็อก */
	public int down = 24;
	/** สูงขึ้นไปจากตัวผู้เล่นกี่บล็อก */
	public int up = 16;
	/** จำนวนบล็อกที่ลบได้สูงสุดต่อ tick (ยิ่งมากยิ่งหายเร็ว แต่เสี่ยงแลค) */
	public int maxChangesPerTick = 6000;
	/** เริ่มเกมอัตโนมัติเมื่อโหลดเวิลด์ */
	public boolean autoStart = true;

	public static Config get() {
		return instance;
	}

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("colorgone.json");
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				Config loaded = GSON.fromJson(reader, Config.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception e) {
				System.err.println("[colorgone] อ่าน config ไม่ได้ ใช้ค่าเริ่มต้นแทน: " + e);
			}
		}
		instance.sanitize();
		try (Writer writer = Files.newBufferedWriter(path)) {
			GSON.toJson(instance, writer);
		} catch (IOException e) {
			System.err.println("[colorgone] เขียน config ไม่ได้: " + e);
		}
	}

	private void sanitize() {
		countdownSeconds = Math.max(1, Math.min(120, countdownSeconds));
		spinTicks = Math.max(10, Math.min(400, spinTicks));
		pauseSeconds = Math.max(0, Math.min(120, pauseSeconds));
		radius = Math.max(4, Math.min(128, radius));
		down = Math.max(1, Math.min(320, down));
		up = Math.max(1, Math.min(320, up));
		maxChangesPerTick = Math.max(500, Math.min(100000, maxChangesPerTick));
	}
}
