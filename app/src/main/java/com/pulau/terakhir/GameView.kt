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
    private var cv = Canvas()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var vx = 0f; private var vy = 0f; private var camX = -1f; private var camY = 0f
    private var walk = 0f; private var loadT = 0f; private var flash = 0f; private var lastR = RectF()
    private class Part(var x: Float, var y: Float, var dx: Float, var dy: Float, var life: Float, val col: Long)
    private val parts = mutableListOf<Part>()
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
    private var screen = 8; private var back = 0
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
        val spd = if (boots) 95f else 70f
        val k = min(1f, dt * 10)
        vx += (jx * spd - vx) * k; vy += (jy * spd - vy) * k
        px = (px + vx * dt).coerceIn(14f, mapW - 14); py = (py + vy * dt).coerceIn(14f, mapH - 14)
        walk += hypot(vx, vy) * dt * 0.18f
        if (hypot(jx, jy) > 0.2f) { val d = hypot(jx, jy); fx = jx / d; fy = jy / d }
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
        swing = 0.25f
        val o = objs.filter { (it.type >= 3 || it.hp > 0) && hypot(it.x - px - fx * 10, it.y - py - fy * 10) < 18 }
            .minByOrNull { hypot(it.x - px, it.y - py) } ?: return
        o.hp -= if (o.type >= 3 && sword) 3 else 1
        val pc = when (o.type) { 0 -> 0xFF8BD36A; 1 -> 0xFFD0D6E0; 2 -> 0xFFFF5C7A; else -> 0xFFC07BFF }
        repeat(14) { parts.add(Part(o.x, o.y - 8, Random.nextFloat() * 70 - 35, Random.nextFloat() * -55, 0.6f, pc)) }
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
    private fun oval(x: Float, y: Float, rx: Float, ry: Float, col: Long) {
        p.color = col.toInt(); cv.drawOval(x - rx, y - ry, x + rx, y + ry, p)
    }
    private fun ball(x: Float, y: Float, r: Float, light: Long, dark: Long) {
        p.color = -1; p.shader = RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.5f, light.toInt(), dark.toInt(), Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, r, p); p.shader = null
    }
    private fun grad(r: RectF, top: Long, bottom: Long, round: Float = 0f) {
        p.color = -1; p.shader = LinearGradient(0f, r.top, 0f, r.bottom, top.toInt(), bottom.toInt(), Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, round, round, p); p.shader = null
    }
    private fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, col: Long) {
        p.color = col.toInt(); p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; cv.drawLine(x1, y1, x2, y2, p)
    }
    private fun text(s: String, x: Float, y: Float, col: Long = 0xFFFFFFFF, size: Float = 8f) {
        p.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); p.textSize = size; p.color = col.toInt()
        p.setShadowLayer(1.5f, 0f, 0.8f, 0xAA000000.toInt()); cv.drawText(s, x, y, p); p.clearShadowLayer()
    }
    private fun person(x: Float, y: Float, coat: Long, hair: Long) {
        val moving = hypot(vx, vy) > 5 && coat == 0xFFD9483B
        val step = if (moving) sin(walk) * 3 else 0f
        val bob = if (moving) abs(cos(walk)) * 1.2f else sin(clock * 2.5f) * 0.6f
        oval(x, y + 8, 7f, 2.5f, 0x55000000L)
        line(x - 2.5f, y + 2, x - 2.5f + step, y + 7, 3.2f, 0xFF27304F)
        line(x + 2.5f, y + 2, x + 2.5f - step, y + 7, 3.2f, 0xFF27304F)
        line(x - 5, y - 4 - bob, x - 7 - step / 2, y + 1 - bob, 2.6f, 0xFFF0B98A)
        line(x + 5, y - 4 - bob, x + 7 + step / 2, y + 1 - bob, 2.6f, 0xFFF0B98A)
        grad(RectF(x - 5.5f, y - 7 - bob, x + 5.5f, y + 4 - bob), coat, 0xFF3A2038, 4f)
        ball(x, y - 12 - bob, 5.8f, 0xFFFFD9B3, 0xFFD99A6C)
        p.color = hair.toInt(); cv.drawArc(x - 6.4f, y - 19 - bob, x + 6.4f, y - 7 - bob, 175f, 190f, true, p)
        oval(x - 2 + fx, y - 11 - bob, 0.8f, 1.1f, 0xFF20151A); oval(x + 2 + fx, y - 11 - bob, 0.8f, 1.1f, 0xFF20151A)
    }
    private fun monster(x: Float, y: Float, k: Float) {
        val b = sin(clock * 6 + x * 0.1f) * 1.5f * k
        oval(x, y + 8 * k, 8 * k, 2.5f * k, 0x55000000L)
        oval(x, y - 2 * k + b, 12 * k, 12 * k, 0x337B2FBF)
        line(x - 5 * k, y - 8 * k + b, x - 9 * k, y - 15 * k + b, 2.5f * k, 0xFF2A1038)
        line(x + 5 * k, y - 8 * k + b, x + 9 * k, y - 15 * k + b, 2.5f * k, 0xFF2A1038)
        ball(x, y - 2 * k + b, 9 * k, 0xFF8A4BC0, 0xFF1C0A2A)
        oval(x - 3.5f * k, y - 4 * k + b, 2 * k, 1.4f * k, 0xFFFFD447); oval(x + 3.5f * k, y - 4 * k + b, 2 * k, 1.4f * k, 0xFFFFD447)
    }
    private fun thing(o: Obj) {
        val x = o.x; val y = o.y
        when (o.type) {
            0 -> { val w = sin(clock * 1.3f + x) * 1.2f
                oval(x + 3, y + 9, 13f, 4f, 0x55000000L); line(x, y + 7, x + w / 2, y - 7, 5f, 0xFF6B4226)
                ball(x - 6 + w, y - 9, 9f, 0xFF4FA35A, 0xFF163F2A); ball(x + 7 + w, y - 10, 9f, 0xFF4FA35A, 0xFF163F2A)
                ball(x + w, y - 17, 11f, 0xFF78C667, 0xFF1F5533) }
            1 -> { oval(x + 2, y + 5, 11f, 3.5f, 0x55000000L); ball(x, y - 1, 8f, 0xFFD5DAE3, 0xFF4B505C); ball(x + 6, y + 2, 5f, 0xFFBFC5D0, 0xFF454A55) }
            2 -> { oval(x, y + 5, 10f, 3f, 0x55000000L); ball(x - 4, y, 6f, 0xFF66B85C, 0xFF1D4D2E); ball(x + 4, y - 1, 7f, 0xFF66B85C, 0xFF1D4D2E)
                for (i in 0 until o.hp) ball(x - 5 + i * 5, y - 2 + i % 2 * 3, 2f, 0xFFFF9AA8, 0xFFB3173A) }
            3 -> monster(x, y, 1f)
            else -> { monster(x, y, 2.4f); box(x - 22, y - 42, 44f, 4f, 0xAA000000); box(x - 21, y - 41, max(0, o.hp) * 42f / (25 + day * 3), 2f, 0xFFE8364F) }
        }
    }
    private fun logo(x: Float, y: Float, k: Float) {
        oval(x, y, 30 * k, 30 * k, 0x22FFD447); oval(x, y, 24 * k, 24 * k, 0x33FF8A3D)
        ball(x, y, 19 * k, 0xFF3F7FA8, 0xFF141A45)
        oval(x, y + 9 * k, 16 * k, 5 * k, 0xFF3F8440); oval(x, y + 6 * k, 10 * k, 5 * k, 0xFF66B85C)
        val g = y - 7 * k + sin(clock * 2) * 2 * k
        val d = Path().apply { moveTo(x, g - 9 * k); lineTo(x + 6 * k, g); lineTo(x, g + 9 * k); lineTo(x - 6 * k, g); close() }
        p.color = -1; p.shader = LinearGradient(x, g - 9 * k, x, g + 9 * k, 0xFFFFF2A8.toInt(), 0xFFFF5C3D.toInt(), Shader.TileMode.CLAMP)
        cv.drawPath(d, p); p.shader = null
    }
    private fun scenery() {
        val w = vw.toFloat()
        grad(RectF(0f, 0f, w, 180f), 0xFF0B0A26, 0xFF6A3D78)
        for (i in 0 until 70) oval((i * 97 % vw).toFloat(), (i * 53 % 105).toFloat(), 0.7f, 0.7f, if (sin(clock * 2 + i) > 0) 0xFFFFFFFF else 0x55FFFFFF)
        oval(w - 50, 28f, 24f, 24f, 0x22FFF2C0); ball(w - 50, 28f, 13f, 0xFFFFFBE0, 0xFFE0C878)
        for (i in 0..5) oval(i * w / 5, 150f, w / 7, 25f + i % 2 * 14, 0xFF342457)
        grad(RectF(0f, 145f, w, 180f), 0xFF2B6F92, 0xFF0E2747)
        for (i in 0 until 24) { val x = (i * 61 + clock * 8) % w; line(x, 150f + i % 6 * 5, x + 10, 150f + i % 6 * 5, 0.8f, 0x66BFE8FF) }
    }

    private fun render() {
        btns.clear()
        if (screen != 1) { menu(); return }
        val tx = (px - vw / 2).coerceIn(0f, max(0f, mapW - vw)); val ty = (py - vh / 2).coerceIn(0f, mapH - vh)
        if (camX < 0) { camX = tx; camY = ty }
        camX += (tx - camX) * 0.12f; camY += (ty - camY) * 0.12f
        cv.save(); cv.translate(-camX, -camY)
        grad(RectF(-20f, -20f, mapW + 20, mapH + 20), 0xFF2E86AB, 0xFF12476B)
        val wave = sin(clock * 2) * 2
        p.color = 0x88FFFFFF.toInt(); cv.drawRoundRect(2 - wave, 2 - wave, mapW - 2 + wave, mapH - 2 + wave, 44f, 44f, p)
        grad(RectF(6f, 6f, mapW - 6, mapH - 6), 0xFFF0DCA0, 0xFFC9A763, 40f)
        grad(RectF(18f, 18f, mapW - 18, mapH - 18), 0xFF63B356, 0xFF2F7445, 32f)
        for (n in 0 until 90) oval(30f + n * 211 % 580, 30f + n * 137 % 324, 9f + n % 5 * 3, 5f + n % 4, if (n % 2 == 0) 0x1AFFFFAA else 0x1A002010)
        for (n in 0 until 220) { val x = 24f + n * 137 % 592; val y = 26f + n * 89 % 334; val w = sin(clock * 2 + x) 
            line(x, y, x - 2 + w, y - 4, 0.9f, 0xFF8FD46F); line(x, y, x + 2 + w, y - 3, 0.9f, 0xFF4E9A4A)
            if (n % 17 == 0) oval(x + 5, y, 1.6f, 1.6f, if (n % 34 == 0) 0xFFFFE066 else 0xFFFF9EC4) }
        if (fire) {
            oval(fireX, fireY + 3, 28f, 14f, 0x33FF9A2E); line(fireX - 8, fireY + 5, fireX + 8, fireY + 1, 3.5f, 0xFF5A3825); line(fireX - 8, fireY + 1, fireX + 8, fireY + 5, 3.5f, 0xFF6B4226)
            for (n in 0..2) ball(fireX + sin(clock * 9 + n * 2) * 2, fireY - n * 4, 6f - n * 1.5f, 0xFFFFF2A8, 0xCCFF5A1A)
            if (Random.nextFloat() < 0.15f) parts.add(Part(fireX, fireY - 8, Random.nextFloat() * 14 - 7, -28f, 1f, 0xFFFFC04D))
        }
        var drawn = false
        for (o in objs.filter { it.x > camX - 50 && it.x < camX + vw + 50 }.sortedBy { it.y }) {
            if (!drawn && o.y > py) { person(px, py, 0xFFD9483B, 0xFF3B2116); drawn = true }
            thing(o)
        }
        if (!drawn) person(px, py, 0xFFD9483B, 0xFF3B2116)
        person(oldX, oldY, 0xFF7A63A8, 0xFFE9E6D8); text("!", oldX - 2, oldY - 22 + sin(clock * 4) * 2, 0xFFFFD447, 12f)
        if (swing > 0) { p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = if (sword) 0xFFBFEFFF.toInt() else -1
            val a = Math.toDegrees(atan2(fy, fx).toDouble()).toFloat()
            cv.drawArc(px - 17, py - 22, px + 17, py + 12, a - 60 + (0.25f - swing) * 300, 70f, false, p); p.style = Paint.Style.FILL }
        for (q in parts) oval(q.x, q.y, 1.8f * min(1f, q.life * 2), 1.8f * min(1f, q.life * 2), q.col)
        cv.restore()
        val t = time % 90f
        val dark = min(((t - 50) / 8).coerceIn(0f, 1f), ((90 - t) / 4).coerceIn(0f, 1f))
        if (dark > 0) {
            val lit = fire && hypot(px - fireX, py - fireY) < 60
            val lx = (if (lit) fireX else px) - camX; val ly = (if (lit) fireY else py) - camY
            p.color = -1; p.alpha = (dark * 255).toInt()
            p.shader = RadialGradient(lx, ly, if (lit) 150f else 100f, if (lit) 0x10FF8020 else 0x20100830, 0xE60A0620.toInt(), Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, vw.toFloat(), 180f, p); p.shader = null; p.alpha = 255
            for (n in 0 until 14) oval((n * 71 + sin(clock + n) * 20 + vw) % vw, 40f + n * 37 % 120 + cos(clock * 1.4f + n) * 9, 1.1f, 1.1f, 0xCCE8FF7A)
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
                if (p.measureText(line + w) > vw - 40) { text(line, 16f, y); y += 11; line = "" }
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
        val down = flash > 0 && r == lastR
        grad(RectF(x, y + 2, x + w, y + h + 2), 0x55000000, 0x55000000, 8f)
        grad(r, if (down) 0xFFFFD447 else col or 0x00303030L, col, 8f)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f; p.color = 0x66FFFFFF; cv.drawRoundRect(r, 8f, 8f, p); p.style = Paint.Style.FILL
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
        scenery()
        if (screen == 8) {
            val a = min(1f, loadT / 1.2f)
            logo(c, 62f, 0.4f + a * 0.8f)
            p.textAlign = Paint.Align.CENTER
            text("PULAU TERAKHIR".take((loadT * 9).toInt().coerceAtMost(14)), c, 118f, 0xFFFFD447, 22f)
            text("Memuat pulau... ${(min(1f, loadT / 3) * 100).toInt()}%", c, 148f)
            p.textAlign = Paint.Align.LEFT
            grad(RectF(c - 80, 154f, c + 80, 160f), 0x66000000, 0x66000000, 3f)
            grad(RectF(c - 80, 154f, c - 80 + 160 * min(1f, loadT / 3), 160f), 0xFFFFE066, 0xFFFF6A3D, 3f)
            if (loadT >= 3.2f) screen = 0
            return
        }
        if (screen == 0) {
            logo(70f, 100f, 1.3f); text("PULAU TERAKHIR", 16f, 36f, 0xFFFFD447, 24f); text("Bertahan di pulau yang bernapas", 16f, 50f, 0xFFE0D6FF, 9f)
            val x = vw - 130f
            if (started) btn("LANJUTKAN", x, 46f, 110f, 20f, 0xFFB8433AL) { screen = 1 }
            btn("GAME BARU", x, 70f, 110f, 20f) { if (started) screen = 7 else newGame(); Unit }
            btn("MISI", x, 94f, 52f, 20f) { back = 0; screen = 2 }
            btn("BANTUAN", x + 58, 94f, 52f, 20f) { screen = 4 }
            btn("PENGATURAN", x, 118f, 110f, 20f) { back = 0; screen = 6 }
            btn("KELUAR", x, 142f, 110f, 20f) { (context as android.app.Activity).finish() }
            return
        }
        grad(RectF(10f, 8f, vw - 10f, 172f), 0xF23A2D6B, 0xF2150F30, 10f)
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
        if (screen == 8) return true
        screen = when (screen) { 1 -> 5; 2, 6 -> back; 3, 5 -> 1; else -> 0 }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else min(0.05f, (now - last) / 1e9f); last = now
        clock += dt; flash -= dt
        if (screen == 8) loadT += dt
        if (screen == 3) noteT -= dt
        update(dt)
        for (q in parts) { q.x += q.dx * dt; q.y += q.dy * dt; q.dy += 40 * dt; q.life -= dt }
        parts.removeAll { it.life <= 0 }
        cv = canvas
        canvas.save(); canvas.scale(width / vw.toFloat(), height / vh.toFloat()); render(); canvas.restore()
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (h > 0) vw = (vh * w / h).coerceIn(240, 440)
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
                    if (hit != null) { lastR = hit.r; flash = 0.15f; hit.act() } else if (play && x < vw / 3) { joyId = id; jox = x; joy0 = y }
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
