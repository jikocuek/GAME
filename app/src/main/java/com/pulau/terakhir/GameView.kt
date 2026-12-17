package com.pulau.terakhir

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import kotlin.random.Random

class Obj(var x: Float, var y: Float, var type: Int, var hp: Int, var timer: Float = 0f)

class GameView(c: Context) : View(c) {
    private val prefs = c.getSharedPreferences("save", 0)
    private var vw = 320
    private val vh = 180
    private var bmp = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
    private var cv = Canvas(bmp)
    private val p = Paint()
    private val dst = Rect()
    private val mapW = 640f
    private val mapH = 384f

    private var px = 300f; private var py = 200f
    private var fx = 0f; private var fy = 1f
    private var hp = 100f; private var food = 100f
    private var wood = 0; private var stone = 0; private var berry = 2
    private var lv = 1; private var xp = 0; private var quest = 0; private var kills = 0
    private var fire = false; private var sword = false
    private var fireX = 0f; private var fireY = 0f
    private var time = 0f; private var day = 1
    private var last = 0L; private var hurt = 0f; private var swing = 0f
    private var note = ""; private var noteT = 0f
    private var jx = 0f; private var jy = 0f; private var joyId = -1
    private var jox = 0f; private var joy0 = 0f
    private val talk = ArrayDeque<String>()
    private var choosing = false; private var ending = ""
    // 0 lobi, 1 main, 2 misi, 3 tas, 4 cara main, 5 jeda, 6 pengaturan, 7 konfirmasi
    private var screen = 0; private var back = 0
    private var started = false
    private var armor = false; private var boots = false; private var potion = 0
    private var tw = 0; private var ts = 0; private var tb = 0; private var tk = 0; private var boss = 0
    private var claimed = 0; private var level = 1; private var buzz = true; private var bossDay = 0
    private var clock = 0f
    private class Btn(val r: RectF, val act: () -> Unit)
    private val btns = mutableListOf<Btn>()
    private class Misi(val nama: String, val target: Int, val now: () -> Int)
    private val misi by lazy { listOf(Misi("Penebang: 20 kayu", 20) { tw }, Misi("Penambang: 15 batu", 15) { ts },
        Misi("Peramu: 10 buah", 10) { tb }, Misi("Pemburu: 10 makhluk", 10) { tk }, Misi("Ksatria: 30 makhluk", 30) { tk },
        Misi("Tumbuh: level 5", 5) { lv }, Misi("Penyintas: hari ke-5", 5) { day }, Misi("Taklukkan Raja Mimpi", 1) { boss }) }

    // 0 pohon, 1 batu, 2 semak buah, 3 makhluk
    private val objs = mutableListOf<Obj>()
    private val oldX = 340f; private val oldY = 180f

    private val hero = arrayOf("..hhhh..", ".hhhhhh.", ".hsesesh", "..ssss..", ".rrrrrr.", "srrrrrrs", "..bbbb..", "..b..b..")
    private val elder = arrayOf("..wwww..", ".wwwwww.", "..sese..", "..wwww..", ".gggggg.", "sggwwggs", ".gggggg.", "..b..b..")
    private val beast = arrayOf("p......p", "pp....pp", ".pppppp.", "pyppppyp", "pppppppp", ".pwpwpw.", ".pppppp.", ".p.pp.p.")
    private val colors = mapOf('h' to 0xFF4A2B1D, 's' to 0xFFF0B98A, 'e' to 0xFF20151A, 'r' to 0xFFD9483B,
        'b' to 0xFF2E3A66, 'w' to 0xFFE9E6D8, 'g' to 0xFF6B5B8C, 'p' to 0xFF3B1F4F, 'y' to 0xFFFFD447)

    init {
        spawnWorld()
        started = prefs.contains("quest")
        buzz = prefs.getBoolean("buzz", true); level = prefs.getInt("diff", 1)
        load()
    }

    private fun spawnWorld() {
        objs.clear()
        val r = Random(7)
        for (i in 0 until 110) {
            val x = 40 + r.nextFloat() * (mapW - 80); val y = 40 + r.nextFloat() * (mapH - 80)
            if (hypot(x - 320, y - 190) > 60) objs.add(Obj(x, y, if (i < 50) 0 else if (i < 80) 1 else 2, 3))
        }
    }

    fun save() {
        if (!started) return
        prefs.edit().putBoolean("armor", armor).putBoolean("boots", boots).putInt("potion", potion)
            .putInt("tw", tw).putInt("ts", ts).putInt("tb", tb).putInt("tk", tk).putInt("boss", boss)
            .putInt("claimed", claimed).putInt("bossDay", bossDay).putFloat("px", px).putFloat("py", py)
            .putFloat("hp", hp).putFloat("food", food).apply()
        prefs.edit().putInt("wood", wood).putInt("stone", stone).putInt("berry", berry)
            .putInt("lv", lv).putInt("xp", xp).putInt("quest", quest).putInt("kills", kills).putInt("day", day)
            .putBoolean("fire", fire).putBoolean("sword", sword).putFloat("fx", fireX).putFloat("fy", fireY).apply()
    }
    private fun load() {
        armor = prefs.getBoolean("armor", false); boots = prefs.getBoolean("boots", false); potion = prefs.getInt("potion", 0)
        tw = prefs.getInt("tw", 0); ts = prefs.getInt("ts", 0); tb = prefs.getInt("tb", 0); tk = prefs.getInt("tk", 0)
        boss = prefs.getInt("boss", 0); claimed = prefs.getInt("claimed", 0); bossDay = prefs.getInt("bossDay", 0)
        px = prefs.getFloat("px", 300f); py = prefs.getFloat("py", 200f)
        hp = prefs.getFloat("hp", 100f); food = prefs.getFloat("food", 100f)
        wood = prefs.getInt("wood", 0); stone = prefs.getInt("stone", 0); berry = prefs.getInt("berry", 2)
        lv = prefs.getInt("lv", 1); xp = prefs.getInt("xp", 0); quest = prefs.getInt("quest", 0)
        kills = prefs.getInt("kills", 0); day = prefs.getInt("day", 1)
        fire = prefs.getBoolean("fire", false); sword = prefs.getBoolean("sword", false)
        fireX = prefs.getFloat("fx", 0f); fireY = prefs.getFloat("fy", 0f)
    }

    private fun say(s: String) { note = s; noteT = 2.5f }
    private fun night() = time % 90f > 55f
    private fun gain(n: Int) {
        xp += n
        if (xp >= lv * 20) { xp -= lv * 20; lv++; hp = 100f; say("Naik level $lv!") }
    }

    private fun update(dt: Float) {
        if (screen != 1 || talk.isNotEmpty() || choosing || ending.isNotEmpty()) return
        val wasNight = night()
        time += dt; noteT -= dt; hurt -= dt; swing -= dt
        if (wasNight && !night()) { day++; objs.removeAll { it.type >= 3 }; say("Pagi. Hari ke-$day"); save() }
        if (hypot(jx, jy) > 0.2f) {
            px = (px + jx * (if (boots) 95 else 70) * dt).coerceIn(10f, mapW - 10)
            py = (py + jy * (if (boots) 95 else 70) * dt).coerceIn(10f, mapH - 10)
            val d = hypot(jx, jy); fx = jx / d; fy = jy / d
        }
        food = max(0f, food - dt * 0.7f)
        if (food <= 0f) hp -= dt * 2
        if (fire && hypot(px - fireX, py - fireY) < 35 && food > 0) hp = min(100f, hp + dt * 5)
        if (night() && objs.count { it.type == 3 } < min(2 + day, 7) && Random.nextFloat() < dt) {
            val a = Random.nextFloat() * 6.28f
            objs.add(Obj(px + cos(a) * 150, py + sin(a) * 110, 3, 3 + day / 3))
        }
        if (night() && day % 3 == 0 && bossDay != day) {
            bossDay = day; objs.add(Obj(px + 160, py, 4, 25 + day * 3)); say("Raja Mimpi bangkit!")
        }
        for (o in objs) {
            o.timer -= dt
            if (o.type == 2 && o.hp <= 0 && o.timer <= 0) o.hp = 3
            if (o.type < 3) continue
            val d = max(1f, hypot(px - o.x, py - o.y))
            val scared = fire && hypot(o.x - fireX, o.y - fireY) < 40
            val s = if (scared) -30f else 28f
            o.x += (px - o.x) / d * s * dt; o.y += (py - o.y) / d * s * dt
            if (d < 11 && hurt <= 0) { hp -= (8 + day) * (0.5f + level * 0.5f) * (if (armor) 0.5f else 1f) * (if (o.type == 4) 2 else 1)
                hurt = 1f; if (buzz) performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }
        }
        if (hp <= 0) {
            hp = 100f; food = 70f; wood /= 2; stone /= 2; px = 300f; py = 200f
            objs.removeAll { it.type >= 3 }; say("Kamu pingsan. Separuh bahan hilang.")
        }
    }

    private fun action() {
        if (hypot(px - oldX, py - oldY) < 24) { elderTalk(); return }
        swing = 0.2f
        val o = objs.filter { (it.type >= 3 || it.hp > 0) && hypot(it.x - px - fx * 10, it.y - py - fy * 10) < 18 }
            .minByOrNull { hypot(it.x - px, it.y - py) } ?: return
        o.hp -= if (o.type >= 3 && sword) 3 else 1
        when (o.type) {
            0 -> { wood++; tw++; gain(1); say("+1 kayu") }
            1 -> { stone++; ts++; gain(1); say("+1 batu") }
            2 -> { berry++; tb++; say("+1 buah"); if (o.hp <= 0) o.timer = 40f }
            3 -> { o.x += fx * 10; o.y += fy * 10; if (o.hp <= 0) { kills++; tk++; gain(8); say("Makhluk kalah") } }
            4 -> if (o.hp <= 0) { boss = 1; tk++; potion += 3; gain(60); say("Raja Mimpi tumbang! +3 ramuan") }
        }
        if (o.hp <= 0 && o.type != 2) objs.remove(o)
        if (o.hp <= 0 && o.type < 2) objs.add(Obj(Random.nextFloat() * 560 + 40, Random.nextFloat() * 300 + 40, o.type, 3))
    }

    private fun elderTalk() {
        when {
            quest == 0 -> { talk.addAll(listOf("Pak Wira: Pulau ini hidup, Nak. Malam hari ia bermimpi buruk.",
                "Mimpinya jadi makhluk. Buat api unggun dulu. (5 kayu, 2 batu)")); quest = 1 }
            quest == 1 && fire -> { talk.add("Pak Wira: Bagus. Sekarang tempa pedang. (4 kayu, 4 batu)"); quest = 2 }
            quest == 2 && sword -> { talk.add("Pak Wira: Kalahkan 5 makhluk mimpi di malam hari."); quest = 3; kills = 0 }
            quest == 3 && kills >= 5 -> { talk.addAll(listOf("Pak Wira: Kamu mendengarnya? Jantung pulau memanggil.",
                "Pulang pakai rakit (15 kayu, 8 batu), atau tinggal dan menjaganya?")); quest = 4 }
            quest == 4 -> choosing = true
            else -> talk.add(listOf("Pak Wira: Api unggun dulu.", "Pak Wira: Pedangmu belum ada.",
                "Pak Wira: Makhluk kalah: $kills/5")[(quest - 1).coerceIn(0, 2)])
        }
        save()
    }

    private fun eat() {
        if (berry > 0) { berry--; food = min(100f, food + 25); hp = min(100f, hp + 5) } else say("Tidak ada buah")
    }

    private fun box(x: Float, y: Float, w: Float, h: Float, col: Long) {
        p.color = col.toInt(); cv.drawRect(x, y, x + w, y + h, p)
    }
    private fun sprite(s: Array<String>, x: Float, y: Float) {
        for ((j, row) in s.withIndex()) for ((i, ch) in row.withIndex())
            colors[ch]?.let { box(floor(x) - 8 + i * 2, floor(y) - 8 + j * 2, 2f, 2f, it) }
    }
    private fun text(s: String, x: Float, y: Float, col: Long = 0xFFFFFFFF, size: Float = 8f) {
        p.typeface = Typeface.MONOSPACE; p.textSize = size; p.color = col.toInt(); cv.drawText(s, x, y, p)
    }

    private fun render() {
        btns.clear()
        if (screen != 1) { menu(); return }
        box(0f, 0f, vw.toFloat(), vh.toFloat(), 0xFF1D5C7A)
        val cx = floor((px - vw / 2).coerceIn(0f, max(0f, mapW - vw)))
        val cy = floor((py - vh / 2).coerceIn(0f, mapH - vh))
        cv.save(); cv.translate(-cx, -cy)
        box(0f, 0f, mapW, mapH, 0xFFD9C27E); box(12f, 12f, mapW - 24, mapH - 24, 0xFF4E9A4A)
        for (i in 0 until 260) box(20f + i * 137 % 600, 20f + i * 89 % 344, 2f, 3f, 0xFF6DB559)
        if (fire) { box(fireX - 7, fireY + 2, 14f, 3f, 0xFF5A3825)
            val f = (time * 8).toInt() % 3
            box(fireX - 4, fireY - 6f - f, 8f, 8f + f, 0xFFFF7A1A); box(fireX - 2, fireY - 3, 4f, 5f, 0xFFFFE066) }
        sprite(elder, oldX, oldY); text("!", oldX - 2, oldY - 11, 0xFFFFD447, 10f)
        for (o in objs) when (o.type) {
            0 -> { box(o.x - 2, o.y, 5f, 9f, 0xFF6B4226); box(o.x - 9, o.y - 10, 18f, 11f, 0xFF245C36); box(o.x - 6, o.y - 15, 12f, 6f, 0xFF2F7A43) }
            1 -> { box(o.x - 7, o.y - 2, 14f, 8f, 0xFF7C8088); box(o.x - 4, o.y - 6, 8f, 5f, 0xFFA6AAB2) }
            2 -> { box(o.x - 7, o.y - 5, 14f, 10f, 0xFF2F7A43)
                if (o.hp > 0) for (k in 0 until o.hp) box(o.x - 5 + k * 4, o.y - 2 + k % 2 * 3, 2f, 2f, 0xFFE8364F) }
            3 -> sprite(beast, o.x, o.y)
            else -> { cv.save(); cv.scale(2.5f, 2.5f, o.x, o.y); sprite(beast, o.x, o.y); cv.restore()
                box(o.x - 20, o.y - 26, max(0, o.hp) * 40f / (25 + day * 3), 3f, 0xFFE8364F) }
        }
        if (hurt <= 0.6f || (hurt * 10).toInt() % 2 == 0) sprite(hero, px, py)
        if (swing > 0) box(px + fx * 11 - 3, py + fy * 11 - 3, 6f, 6f, if (sword) 0xFFDDF4FF else 0xFFFFFFFF)
        cv.restore()
        if (night()) {
            val near = fire && hypot(px - fireX, py - fireY) < 45
            box(0f, 0f, vw.toFloat(), vh.toFloat(), if (near) 0x44301050L else 0x88100830)
        }
        box(4f, 4f, 62f, 6f, 0xAA000000); box(5f, 5f, max(0f, hp) * 0.6f, 4f, 0xFFE8364F)
        box(4f, 12f, 62f, 6f, 0xAA000000); box(5f, 13f, food * 0.6f, 4f, 0xFFF2A93B)
        text("Lv$lv  Hari $day ${if (night()) "Malam" else "Siang"}", 4f, 28f)
        text("Kayu $wood  Batu $stone  Buah $berry", vw - 170f, 11f)
        if (noteT > 0) text(note, vw / 2f - note.length * 2.4f, 40f, 0xFFFFE066)
        p.color = 0x55FFFFFF; cv.drawCircle(42f, 138f, 26f, p); cv.drawCircle(42f + jx * 18, 138f + jy * 18, 10f, p)
        btn("AKSI", vw - 46f, 132f, 40f, 40f, 0xCCB8433AL) { action() }
        btn("MAKAN", vw - 90f, 146f, 40f, 26f) { eat() }
        btn("RAMUAN $potion", vw - 46f, 102f, 40f, 24f) { if (potion > 0) { potion--; hp = min(100f, hp + 50) } else say("Ramuan habis"); Unit }
        btn("TAS", vw - 90f, 116f, 40f, 24f) { screen = 3 }
        btn("MISI", vw - 90f, 18f, 40f, 16f) { back = 1; screen = 2 }
        btn("II", vw - 46f, 18f, 40f, 16f) { screen = 5 }
        box(4f, 34f, 48f, 29f, 0xAA1D5C7AL); box(6f, 36f, 44f, 25f, 0xAA4E9A4AL)
        for (o in objs) if (o.type >= 3) box(6 + (o.x / mapW).coerceIn(0f, 1f) * 42, 36 + (o.y / mapH).coerceIn(0f, 1f) * 23, 2f, 2f, 0xFFE8364F)
        box(6 + oldX / mapW * 42, 36 + oldY / mapH * 23, 2f, 2f, 0xFFFFD447); box(6 + px / mapW * 42, 36 + py / mapH * 23, 2f, 2f, 0xFFFFFFFF)
        text(listOf("Temui Pak Wira", "Buat api unggun, lapor", "Buat pedang, lapor", "Kalahkan makhluk $kills/5", "Kembali ke Pak Wira")[quest.coerceIn(0, 4)], 4f, 73f, 0xFFFFD447, 7f)
        if (talk.isNotEmpty()) {
            box(8f, 118f, vw - 16f, 54f, 0xF01A1430)
            var line = ""; var y = 134f
            for (w in talk.first().split(" ")) {
                if ((line.length + w.length) * 4.8f > vw - 40) { text(line, 16f, y); y += 11; line = "" }
                line += "$w "
            }
            text(line, 16f, y); text("ketuk untuk lanjut", vw - 104f, 167f, 0xFF9D93C4, 7f)
        }
        if (choosing) {
            box(0f, 40f, vw / 2f, 100f, 0xF0274B6D); box(vw / 2f, 40f, vw / 2f, 100f, 0xF02F6B3F)
            text("PULANG", vw / 4f - 18, 90f, size = 10f); text("JAGA PULAU", vw * 0.75f - 30, 90f, size = 10f)
        }
        if (ending.isNotEmpty()) {
            box(0f, 0f, vw.toFloat(), vh.toFloat(), 0xF0100A22)
            text(ending, vw / 2f - ending.length * 2.4f, 85f); text("TAMAT - ketuk untuk main lagi", vw / 2f - 70, 110f, 0xFFFFD447)
        }
    }

    private fun btn(label: String, x: Float, y: Float, w: Float, h: Float, col: Long = 0xCC241C45L, act: () -> Unit) {
        val r = RectF(x, y, x + w, y + h)
        p.color = col.toInt(); cv.drawRoundRect(r, 4f, 4f, p)
        p.textAlign = Paint.Align.CENTER; text(label, r.centerX(), r.centerY() + 2.5f, size = if (w < 50) 7f else 9f)
        p.textAlign = Paint.Align.LEFT
        btns.add(Btn(r, act))
    }

    private fun newGame() {
        prefs.edit().clear().putBoolean("buzz", buzz).putInt("diff", level).apply()
        load(); spawnWorld(); started = true; ending = ""; choosing = false; time = 0f
        talk.clear(); talk.addAll(listOf("Kapalmu karam. Kamu terdampar di pulau asing.",
            "Tanah di bawah kakimu... bernapas?", "Cari orang tua berjubah ungu. (tombol AKSI)"))
        screen = 1; save()
    }

    private fun craft(ok: Boolean, w: Int, s: Int, b: Int, make: () -> Unit) {
        if (ok) say("Sudah punya") else if (wood < w || stone < s || berry < b) say("Bahan kurang")
        else { wood -= w; stone -= s; berry -= b; make(); say("Berhasil dibuat"); save() }
    }

    private fun menu() {
        val c = vw / 2f
        box(0f, 0f, vw.toFloat(), vh.toFloat(), 0xFF140F2E)
        for (i in 0 until 60) if ((clock * 2 + i).toInt() % 7 != 0) box((i * 97 % vw).toFloat(), (i * 53 % 110).toFloat(), 1f, 1f, 0xFFE9E6D8)
        box(vw - 60f, 16f, 22f, 22f, 0xFFF4E7A1); box(vw - 54f, 14f, 20f, 18f, 0xFF140F2E)
        box(0f, 150f, vw.toFloat(), 30f, 0xFF1D5C7A)
        val bob = sin(clock * 1.5f) * 2
        box(20f, 140 + bob, 100f, 14f, 0xFF4E9A4A); box(36f, 128 + bob, 66f, 14f, 0xFF3F8440); box(56f, 114 + bob, 24f, 16f, 0xFF2F7A43)
        sprite(hero, 30f, 133 + bob)
        if (screen == 0) {
            text("PULAU TERAKHIR", 16f, 36f, 0xFFFFD447, 18f); text("Bertahan di pulau yang bernapas", 16f, 50f, 0xFF9D93C4)
            val x = vw - 130f
            if (started) btn("LANJUTKAN", x, 46f, 110f, 20f, 0xFFB8433AL) { screen = 1 }
            btn("GAME BARU", x, 70f, 110f, 20f) { if (started) screen = 7 else newGame(); Unit }
            btn("MISI", x, 94f, 52f, 20f) { back = 0; screen = 2 }
            btn("BANTUAN", x + 58, 94f, 52f, 20f) { screen = 4 }
            btn("PENGATURAN", x, 118f, 110f, 20f) { back = 0; screen = 6 }
            btn("KELUAR", x, 142f, 110f, 20f) { (context as android.app.Activity).finish() }
            return
        }
        box(10f, 8f, vw - 20f, 164f, 0xF0241C45)
        when (screen) {
            2 -> for ((i, m) in misi.withIndex()) {
                val y = 14f + i * 17; val n = min(m.now(), m.target); val done = claimed and (1 shl i) != 0
                text("${m.nama}  $n/${m.target}", 18f, y + 9)
                if (done) text("Selesai", vw - 62f, y + 9, 0xFF6DB559)
                else if (n >= m.target) btn("KLAIM", vw - 66f, y, 46f, 14f, 0xFFB8433AL) {
                    claimed = claimed or (1 shl i); potion++; berry += 3; gain(25); save() }
            }
            3 -> {
                text("Kayu $wood  Batu $stone  Buah $berry  Ramuan $potion", 18f, 22f, 0xFFFFD447)
                val w = vw - 40f
                btn("Api unggun: 5 kayu 2 batu", 20f, 30f, w, 18f) { craft(false, 5, 2, 0) { fire = true; fireX = px; fireY = py + 14 } }
                btn(if (sword) "Pedang (punya)" else "Pedang: 4 kayu 4 batu", 20f, 51f, w, 18f) { craft(sword, 4, 4, 0) { sword = true } }
                btn(if (armor) "Zirah (punya)" else "Zirah: 10 kayu 10 batu", 20f, 72f, w, 18f) { craft(armor, 10, 10, 0) { armor = true } }
                btn(if (boots) "Sepatu (punya)" else "Sepatu cepat: 8 kayu 4 batu", 20f, 93f, w, 18f) { craft(boots, 8, 4, 0) { boots = true } }
                btn("Ramuan: 3 buah", 20f, 114f, w, 18f) { craft(false, 0, 0, 3) { potion++ } }
                if (noteT > 0) text(note, 20f, 146f, 0xFFFFE066)
            }
            4 -> listOf("Geser sisi kiri layar untuk berjalan.", "AKSI: tebang, tambang, petik, serang, bicara.",
                "Jaga darah (merah) dan lapar (oranye).", "Malam hari muncul makhluk mimpi.", "Api unggun mengusir dan memulihkan.",
                "Tiap hari ke-3 datang Raja Mimpi.").forEachIndexed { i, t -> text(t, 18f, 30f + i * 17) }
            5 -> {
                btn("LANJUT", c - 55, 30f, 110f, 22f, 0xFFB8433AL) { screen = 1 }
                btn("PENGATURAN", c - 55, 58f, 110f, 22f) { back = 5; screen = 6 }
                btn("SIMPAN KE LOBI", c - 55, 86f, 110f, 22f) { save(); screen = 0 }
            }
            6 -> {
                btn("Getar: ${if (buzz) "NYALA" else "MATI"}", c - 70, 40f, 140f, 22f) { buzz = !buzz; prefs.edit().putBoolean("buzz", buzz).apply() }
                btn("Sulit: ${listOf("MUDAH", "NORMAL", "SUSAH")[level]}", c - 70, 70f, 140f, 22f) { level = (level + 1) % 3; prefs.edit().putInt("diff", level).apply() }
            }
            7 -> {
                text("Hapus progres dan mulai baru?", c - 70, 50f)
                btn("YA, MULAI BARU", c - 60, 70f, 120f, 22f, 0xFFB8433AL) { newGame() }
            }
        }
        if (screen != 5) btn("KEMBALI", c - 35, 152f, 70f, 16f) { goBack() }
    }

    fun goBack(): Boolean {
        if (screen == 0) return false
        screen = when (screen) { 1 -> 5; 2, 6 -> back; 3, 5 -> 1; else -> 0 }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else min(0.05f, (now - last) / 1e9f); last = now
        clock += dt; if (screen == 3) noteT -= dt; update(dt); render()
        dst.set(0, 0, width, height); p.color = -1
        canvas.drawBitmap(bmp, null, dst, null)
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (h == 0) return
        vw = (vh * w / h).coerceIn(240, 440)
        bmp = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888); cv = Canvas(bmp)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        val x = e.getX(i) * vw / width; val y = e.getY(i) * vh / height
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val play = screen == 1
                if (play && ending.isNotEmpty()) { started = false; prefs.edit().remove("quest").apply(); ending = ""; screen = 0 }
                else if (play && talk.isNotEmpty()) talk.removeFirst()
                else if (play && choosing) {
                    choosing = false
                    if (x > vw / 2) ending = "Pulau itu akhirnya tidur dengan damai."
                    else if (wood >= 15 && stone >= 8) ending = "Rakitmu melaju. Pulau itu melambai."
                    else say("Rakit: 15 kayu, 8 batu")
                } else {
                    val hit = btns.firstOrNull { it.r.contains(x, y) }
                    if (hit != null) hit.act() else if (play && x < vw / 3) { joyId = id; jox = x; joy0 = y }
                }
                if (screen != 1) { joyId = -1; jx = 0f; jy = 0f }
            }
            MotionEvent.ACTION_MOVE -> for (k in 0 until e.pointerCount) if (e.getPointerId(k) == joyId) {
                var dx = (e.getX(k) * vw / width - jox) / 20; var dy = (e.getY(k) * vh / height - joy0) / 20
                val d = hypot(dx, dy); if (d > 1) { dx /= d; dy /= d }
                jx = dx; jy = dy
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL ->
                if (id == joyId || e.actionMasked != MotionEvent.ACTION_POINTER_UP) { joyId = -1; jx = 0f; jy = 0f }
        }
        return true
    }
}
