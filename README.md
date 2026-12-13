# DevelopCraft VPT

บอต Minecraft Java 26.3 สำหรับ **Mc-DevelopCraft.net · Survival Classic SMP** บน Windows 64 บิต ใช้โมเดล [OpenAI VPT 1x](#credits) ประมวลผลภาพในเครื่องผ่าน CPU ร่วมกับโค้ด Java สำหรับวางแผนขุดแร่ คราฟต์ และใช้คำสั่งเซิร์ฟเวอร์ มีหน้าควบคุมภาษาไทยกับเว็บดูสดในเครื่อง

> ใช้เฉพาะเมื่อกฎเซิร์ฟเวอร์อนุญาต ฝากของมีค่าก่อนเริ่ม บอตอาจหลงทาง ตาย หรือทำของหายได้

## ติดตั้ง

เตรียม [Git สำหรับ Windows](https://git-scm.com/downloads/win), [Python 3.12 x64](https://www.python.org/downloads/release/python-31210/) พร้อม pip, tkinter และ py launcher เปิด Minecraft Java รุ่น 26.3 แบบปกติให้ได้ก่อนแล้วปิดเกม เผื่อพื้นที่ว่างอย่างน้อย 3 GB

เปิด PowerShell ในโฟลเดอร์ที่เขียนได้และ **ไม่มีช่องว่างในเส้นทาง** แล้วรัน

```powershell
git clone https://github.com/jorgejord/DevelopCraft-VPT.git
Set-Location DevelopCraft-VPT
.\01-Install.cmd
.\02-Control.cmd
```

ตัวติดตั้งจะสร้าง Python environment ใน `app/env` ดาวน์โหลดไลบรารีและน้ำหนักโมเดลประมาณ 284 MB จาก OpenAI ตรวจ SHA-256 แล้วทดสอบโมเดล รอให้ขึ้น `Setup complete` ก่อนเปิดหน้าควบคุม

1. กด **คัดลอก JVM Argument** ในหน้าควบคุม แล้วเปิด Minecraft Launcher → Java Edition → Installations → New Installation
2. เลือก **release 26.3** เปิด More Options → JVM Arguments เว้นวรรคแล้ววางค่าที่คัดลอกต่อท้ายค่าเดิม บันทึกโปรไฟล์แยกสำหรับบอต
3. เปิดเกมด้วยโปรไฟล์ใหม่ ล็อกอินด้วยบัญชีของตัวเอง เข้า **Mc-DevelopCraft.net → Survival Classic SMP** กรอกรหัสผ่านในเกมเอง บอตไม่ต้องใช้รหัสผ่าน
4. เตรียมที่ขุดหินอย่างน้อยหนึ่งอัน อาหาร และช่องว่างในกระเป๋า ยืนบนพื้นปลอดภัย ปิดแชตและเมนู รอให้หน้าควบคุมขึ้นว่าอยู่ใน SMP แล้วกด **เริ่มภารกิจใหม่**
5. กด **เปิดเว็บดูสด** เพื่อดูที่ [127.0.0.1:8765](http://127.0.0.1:8765/) เมื่อต้องการเล่นเองให้กด **หยุดบอตและคืนการควบคุม** ในหน้าควบคุม ปุ่มพักภาพในเว็บจะพักเฉพาะภาพ

ครั้งต่อไปเปิด `02-Control.cmd` กับโปรไฟล์ที่สร้างไว้ได้เลย ดู [คู่มือฉบับเต็มและวิธีแก้ปัญหา](READ-ME-TH.txt)

## สิ่งที่บอตเรียนรู้และข้อจำกัด

- **ภารกิจ** เรียก `/rtp` เลือก Resource หาไม้และแร่ ถลุง แล้วคราฟต์อุปกรณ์เพชรโดยไม่ซื้อของ ยังต้องมีที่ขุดหินตอนเริ่ม
- **ความจำคำสั่ง** มี [ข้อมูลตั้งต้น 55 รายการ](app/command-seed.json) เคยได้รับผลสำเร็จ 7 คำสั่ง ได้แก่ `/rtp`, `/guide`, `/menu`, `/warplist`, `/ping`, `/bal` และ `/balance` ผลจริงขึ้นอยู่กับสิทธิ์บัญชีและเมนูปัจจุบันของเซิร์ฟเวอร์
- **การเรียนรู้เพิ่ม** ใช้ F7 ในเกมเพื่อสำรวจคำสั่งดูข้อมูล สถิติใหม่อยู่ใน `app/developcraft-memory.json` บนเครื่องผู้เล่น การติดตั้งซ้ำจะเก็บไฟล์เดิมไว้ น้ำหนักโมเดล VPT ยังคงเป็นรุ่นต้นฉบับ
- **ตัวเลือก** การขายผ่าน `/sell` และการเข้า Nether ปิดไว้ตอนเปิดหน้าควบคุม หากเปิดขาย บอตอาจขายวัสดุส่วนเกินที่มีอยู่ก่อนเริ่มด้วย ภารกิจ Netherite ยังอยู่ระหว่างทดลอง
- **ความเป็นส่วนตัว** พิกัด ภาพล่าสุด บันทึกการเล่น และความจำของแต่ละคนอยู่ในเครื่อง แชร์ลิงก์รีโปนี้แทนการส่งโฟลเดอร์ที่ใช้เล่นแล้ว

<a id="credits"></a>
## เครดิตโมเดลและงานวิจัย

**OpenAI · Video PreTraining (VPT) · Foundation 1x** โมเดลนี้ผ่านการฝึกจากวิดีโอสาธิตการเล่น Minecraft ทีมงานของโครงการนี้เพิ่มระบบควบคุมเกม ทักษะขุดและคราฟต์ ความจำคำสั่ง และหน้าดูสด โดยไม่ได้ฝึกน้ำหนักโมเดลเพิ่ม

- **ทีมวิจัย OpenAI** Bowen Baker, Ilge Akkaya, Peter Zhokhov, Joost Huizinga, Jie Tang, Adrien Ecoffet, Brandon Houghton, Raul Sampedro และ Jeff Clune (2022) — [Video PreTraining (VPT): Learning to Act by Watching Unlabeled Online Videos](https://arxiv.org/abs/2206.11795)
- **โค้ดต้นฉบับ** [openai/Video-Pre-Training](https://github.com/openai/Video-Pre-Training/tree/095519fbd4ee0e9281d19f19601e45629de9ac3f) ขอบคุณ Anssi Kanervisto และผู้ร่วมพัฒนาโค้ดตัวอย่าง [สัญญาอนุญาต MIT ของไลบรารี VPT](app/VPT/LICENSE) © 2022 OpenAI
- **ไฟล์จาก OpenAI** [โครงสร้างโมเดล 1x](https://openaipublic.blob.core.windows.net/minecraft-rl/models/foundation-model-1x.model) และ [น้ำหนัก Foundation 1x](https://openaipublic.blob.core.windows.net/minecraft-rl/models/foundation-model-1x.weights) ดูค่า SHA-256 และการปรับโค้ดใน [NOTICES.txt](NOTICES.txt)

โครงการอิสระนี้ไม่มีส่วนเกี่ยวข้องอย่างเป็นทางการกับ OpenAI, Mojang, Microsoft หรือ DevelopCraft ผู้เล่นต้องมี Minecraft Java ของตัวเอง

## ตรวจสอบซอร์สโค้ด Java

รีโปมี Java agent และคลาสทักษะที่คอมไพล์ไว้แล้ว ผู้ที่ต้องการตรวจสอบใช้ JDK 25 บน PATH พร้อม Minecraft 26.3 ในโฟลเดอร์มาตรฐาน แล้วรัน

```powershell
py -3.12 tools/build.py --verify
```

คำสั่งนี้คอมไพล์ในโฟลเดอร์ชั่วคราว ทดสอบคำสั่งและการตรวจอันตรายแบบออฟไลน์ แล้วเปรียบเทียบไบต์โค้ดกับไฟล์ที่แจก หากต้องการสร้างไฟล์ใหม่ให้ปิดเกมก่อนแล้วรันโดยเอา `--verify` ออก

