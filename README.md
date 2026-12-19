# Color Gone (Fabric, Minecraft 26.4)

ม็อดสไตล์คลิป "Minecraft stand on the color"

## กติกา
1. หน้าจอหมุนสุ่มสี (`Spinning...`) แล้วโชว์ชื่อสีด้วยสีนั้น เช่น **Purple**, **Coquelicot**, **Fuliginous**, **Perse**
2. ใต้ชื่อสีขึ้นว่า `Gone in 10s` นับถอยหลังทีละวินาที
3. พอครบ จะขึ้น **Gone!** และ **บล็อกทุกอย่างที่ไม่ใช่สีนั้น** รอบตัวผู้เล่นจะหายไปเป็นระลอก
4. ต้องยืนบนบล็อกสีนั้นให้ทัน (เก็บ/คราฟต์/วางบล็อกสีนั้นไว้ใต้เท้า) ไม่งั้นตกลงไป
5. พัก 5 วินาที แล้วเริ่มรอบใหม่

สีของบล็อกดูจาก "สีบนแผนที่" (MapColor) ของบล็อก แล้วจัดเข้าสีที่ใกล้ที่สุดในพาเลตต์ 25 สี
ที่อยู่ใน `Palette.java` (แก้ชื่อ/เพิ่มสีได้) การสุ่มจะเลือกเฉพาะสีที่มีบล็อกอยู่ใกล้ผู้เล่นจริง

## คำสั่ง
- `/colorgone start` เริ่มเกม
- `/colorgone stop` หยุดเกม

ค่าเริ่มต้นคือเริ่มอัตโนมัติตอนเข้าเวิลด์ (ปิดได้ใน config)
หมายเหตุ: คำสั่งยังไม่ล็อกสิทธิ์ OP ใครพิมพ์ก็ได้ (ดูหมายเหตุท้ายไฟล์)

## ตั้งค่า
ไฟล์ `config/colorgone.json` (สร้างให้ตอนรันครั้งแรก)

| ค่า | ความหมาย | ค่าเริ่มต้น |
|---|---|---|
| countdownSeconds | นับถอยหลังกี่วินาที | 10 |
| spinTicks | หมุนสุ่มสีนานกี่ tick | 60 |
| pauseSeconds | พักหลังบล็อกหาย | 5 |
| radius | รัศมีที่บล็อกหาย | 32 |
| down / up | ช่วงความสูงที่หาย (ลง/ขึ้นจากตัวผู้เล่น) | 24 / 16 |
| maxChangesPerTick | จำกัดบล็อกที่ลบต่อ tick (กันแลค) | 6000 |
| autoStart | เริ่มอัตโนมัติ | true |

ถ้าเครื่องแลคตอนบล็อกหาย ให้ลด `radius` หรือ `maxChangesPerTick`

## วิธีบิลด์
1. ติดตั้ง JDK 25
2. ดาวน์โหลดเทมเพลตทางการจาก https://fabricmc.net/develop/template/ แล้วคัดลอก
   `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` มาใส่โฟลเดอร์นี้
   (หรือถ้ามี Gradle ในเครื่อง รัน `gradle wrapper` ก็ได้)
3. รัน `./gradlew build` (Windows: `gradlew.bat build`)
4. ได้ไฟล์ `build/libs/colorgone-1.0.0.jar`
5. ใส่ jar นี้ + Fabric API ลงโฟลเดอร์ `mods` (Fabric Loader 0.20.1+, Minecraft 26.4)

ทดสอบรันในเกมเลย: `./gradlew runClient`

ม็อดทำงานฝั่งเซิร์ฟเวอร์ล้วน ใช้ได้ทั้งโลกเดี่ยวและเซิร์ฟเวอร์ ไคลเอนต์ไม่ต้องลงม็อด

## หมายเหตุ
- เวอร์ชันที่ใช้ (MC 26.4, Loom 1.19, Gradle 9.8.0, Loader 0.20.1, Fabric API 0.169.2+26.4)
  ดึงจากประกาศของ Fabric ณ วันที่เขียน เช็กเลขล่าสุดที่ https://fabricmc.net/develop/
- Minecraft 26.4 เปลี่ยนระบบคำสั่งหนัก (`requires` ต้องใช้ PermissionProviderCheck)
  จึงเลือกไม่ใส่ `requires` เพื่อให้คอมไพล์ผ่านแน่นอน ถ้าอยากล็อกให้เฉพาะ OP ดูตัวอย่างใน
  `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)` ของ vanilla
