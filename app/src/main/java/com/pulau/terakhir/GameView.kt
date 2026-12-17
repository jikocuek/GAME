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
    private val bp = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tfB: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val tfBlack: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private var vx = 0f; private var vy = 0f; private var camX = -1f; private var camY = 0f
    private var walk = 0f; private var loadT = 0f; private var flash = 0f; private var lastR = RectF()
    private class Part(var x: Float, var y: Float, var dx: Float, var dy: Float, var life: Float, val col: Long)
    private val parts = mutableListOf<Part>()

    // ===== Peta besar: 1600x960 (sebelumnya 640x384) =====
    private val mapW = 1600f
    private val mapH = 960f
    private val cs = 4
    private val gw = 400
    private val gh = 240
    private val terr = ByteArray(gw * gh)   // 0 laut, 1 pasir, 2 rumput, 3 hutan, 4 batuan, 5 danau
    private lateinit var miniBmp: Bitmap
    private var startX = 0f; private var startY = 0f
    private var wreckX = 0f; private var wreckY = 0f
    private var oldX = 0f; private var oldY = 0f
    private var ruinX = 0f; private var ruinY = 0f
    private class Prop(val x: Float, val y: Float, val k: Int)
    private val props = mutableListOf<Prop>()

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
    // 0 lobi, 1 main, 2 misi, 3 tas, 4 cara main, 5 jeda, 6 pengaturan, 7 konfirmasi, 8 memuat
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

    // 0 pohon, 1 batu, 2 semak buah, 3 makhluk, 4 raja
    private val objs = mutableListOf<Obj>()
    private val tips = listOf("Api unggun mengusir makhluk mimpi.", "Pohon, batu, dan semak ada di tiap wilayah.",
        "Hutan lebat di barat, dataran batu di timur laut.", "Tiap hari ke-3 Raja Mimpi bangkit.")

    init {
        buildTerrain()
        placeLandmarks()
        spawnWorld()
        spawnProps()
        px = startX; py = startY
        started = prefs.contains("quest")
        buzz = prefs.getBoolean("buzz", true); level = prefs.getInt("diff", 1)
        load()
    }

    // ===== Noise & medan =====
    private fun h(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263 + 1013904223
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0xFFFF) / 65535f
    }
    private fun vn(x: Float, y: Float): Float {
        val xi = floor(x).toInt(); val yi = floor(y).toInt()
        val xf = x - xi; val yf = y - yi
        val u = xf * xf * (3 - 2 * xf); val v = yf * yf * (3 - 2 * yf)
        val a = h(xi, yi); val b = h(xi + 1, yi); val c2 = h(xi, yi + 1); val d = h(xi + 1, yi + 1)
        return a + (b - a) * u + (c2 - a) * v + (a - b - c2 + d) * u * v
    }
    private fun calc(x: Float, y: Float): Int {
        if (x < 24 || y < 24 || x > mapW - 24 || y > mapH - 24) return 0
        val cx = mapW / 2; val cy = mapH / 2
        val nx = (x - cx) / (mapW * 0.43f); val ny = (y - cy) / (mapH * 0.43f)
        val d = hypot(nx, ny) + (vn(x * 0.006f, y * 0.006f) - 0.5f) * 0.38f + (vn(x * 0.03f, y * 0.03f) - 0.5f) * 0.06f
        if (d > 1f) return 0
        val lk = hypot(x - (cx - 230), y - (cy + 160)) + (vn(x * 0.02f, y * 0.02f) - 0.5f) * 46
        if (lk < 70) return 5
        if (lk < 86) return 1
        if (d > 0.9f) return 1
        val rk = hypot(x - (cx + 380), y - (cy - 190)) + (vn(x * 0.015f + 9, y * 0.015f + 9) - 0.5f) * 90
        if (rk < 190) return 4
        val fo = vn(x * 0.008f + 30, y * 0.008f + 30)
        return if (fo > 0.55f || (x < cx - 250 && fo > 0.4f)) 3 else 2
    }
    private fun buildTerrain() {
        val px2 = IntArray(gw * gh)
        for (iy in 0 until gh) for (ix in 0 until gw) {
            val t = calc(ix * cs + 2f, iy * cs + 2f)
            terr[iy * gw + ix] = t.toByte()
            px2[iy * gw + ix] = when (t) {
                0 -> 0xFF1D6A93.toInt(); 5 -> 0xFF2F8FAE.toInt(); 1 -> 0xFFE3CC8E.toInt()
                2 -> 0xFF5BAA4F.toInt(); 3 -> 0xFF2F7041.toInt(); else -> 0xFF8C919B.toInt()
            }
        }
        miniBmp = Bitmap.createBitmap(px2, gw, gh, Bitmap.Config.ARGB_8888)
    }
    private fun tI(ix: Int, iy: Int): Int = if (ix < 0 || iy < 0 || ix >= gw || iy >= gh) 0 else terr[iy * gw + ix].toInt()
    private fun tAt(x: Float, y: Float): Int = tI((x / cs).toInt(), (y / cs).toInt())
    private fun wet(t: Int) = t == 0 || t == 5
    private fun walkable(x: Float, y: Float) = !wet(tAt(x, y))
    private fun land(ix: Int, iy: Int) = !wet(tI(ix, iy))
    private fun nearWet(x: Float, y: Float) = wet(tAt(x + 10, y)) || wet(tAt(x - 10, y)) || wet(tAt(x, y + 10)) || wet(tAt(x, y - 10))

    private fun findLand(x0: Float, y0: Float, sandOk: Boolean): Pair<Float, Float> {
        var best = Pair(x0, y0); var bd = 1e9f
        for (iy in -14..14) for (ix in -14..14) {
            val x = x0 + ix * 8; val y = y0 + iy * 8; val t = tAt(x, y)
            val d = hypot(ix.toFloat(), iy.toFloat())
            if (!wet(t) && (sandOk || t != 1) && d < bd) { bd = d; best = Pair(x, y) }
        }
        return best
    }
    private fun placeLandmarks() {
        var wx = mapW / 2
        while (wx > 10f && !wet(tAt(wx, mapH / 2))) wx -= 4f
        wreckX = wx + 26f; wreckY = mapH / 2
        val s = findLand(wreckX + 40f, wreckY + 6f, true); startX = s.first; startY = s.second
        val e = findLand(startX + 170f, startY - 30f, false); oldX = e.first; oldY = e.second
        val r = findLand(mapW / 2 + 120f, mapH / 2 - 130f, false); ruinX = r.first; ruinY = r.second
    }

    // ===== Dunia: objek & properti =====
    private fun accept(type: Int, t: Int): Float = when (type) {
        0 -> when (t) { 3 -> 1f; 2 -> 0.45f; 4 -> 0.3f; 1 -> 0.2f; else -> 0f }
        1 -> when (t) { 4 -> 1f; 3 -> 0.25f; 2 -> 0.2f; 1 -> 0.25f; else -> 0f }
        else -> when (t) { 2 -> 1f; 3 -> 0.5f; else -> 0f }
    }
    private fun spawnOne(type: Int, r: Random, far: Boolean): Boolean {
        repeat(40) {
            val x = 30f + r.nextFloat() * (mapW - 60); val y = 30f + r.nextFloat() * (mapH - 60)
            if (r.nextFloat() < accept(type, tAt(x, y)) && walkable(x, y) && (!far || hypot(x - px, y - py) > 120) &&
                objs.none { hypot(it.x - x, it.y - y) < 14 }) { objs.add(Obj(x, y, type, 3)); return true }
        }
        return false
    }
    private fun spawnWorld() {
        objs.clear()
        val r = Random(7)
        repeat(300) { spawnOne(0, r, false) }
        repeat(140) { spawnOne(1, r, false) }
        repeat(80) { spawnOne(2, r, false) }
        objs.removeAll { hypot(it.x - startX, it.y - startY) < 50 || hypot(it.x - oldX, it.y - oldY) < 36 ||
            hypot(it.x - ruinX, it.y - ruinY) < 40 || hypot(it.x - wreckX, it.y - wreckY) < 40 }
    }
    private fun spawnProps() {
        props.clear()
        val r = Random(11)
        repeat(1200) {
            val x = 30f + r.nextFloat() * (mapW - 60); val y = 30f + r.nextFloat() * (mapH - 60)
            val t = tAt(x, y)
            val k = when {
                t == 2 -> if (r.nextFloat() < 0.55f) 0 else if (r.nextFloat() < 0.5f) 4 else 2
                t == 3 -> intArrayOf(1, 2, 4, 1)[r.nextInt(4)]
                t == 4 -> 5
                t == 1 && nearWet(x, y) -> 3
                else -> -1
            }
            val nearLm = hypot(x - startX, y - startY) < 30 || hypot(x - oldX, y - oldY) < 30 || hypot(x - ruinX, y - ruinY) < 34 ||
                hypot(x - wreckX, y - wreckY) < 40
            if (k >= 0 && !nearLm) props.add(Prop(x, y, k))
        }
    }
    private fun spawnPoint(cx0: Float, cy0: Float, d0: Float, d1: Float): Pair<Float, Float>? {
        repeat(14) {
            val a = Random.nextFloat() * 6.283f; val d = d0 + Random.nextFloat() * (d1 - d0)
            val x = cx0 + cos(a) * d; val y = cy0 + sin(a) * d
            if (x > 20f && x < mapW - 20f && y > 20f && y < mapH - 20f && walkable(x, y)) return Pair(x, y)
        }
        return null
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
        px = prefs.getFloat("px", startX); py = prefs.getFloat("py", startY)
        if (!walkable(px, py)) { px = startX; py = startY }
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
        val spd = if (boots) 105f else 80f
        val k = min(1f, dt * 10)
        vx += (jx * spd - vx) * k; vy += (jy * spd - vy) * k
        val nx = (px + vx * dt).coerceIn(14f, mapW - 14); val ny = (py + vy * dt).coerceIn(14f, mapH - 14)
        if (walkable(nx, py + 4)) px = nx else vx = 0f
        if (walkable(px, ny + 4)) py = ny else vy = 0f
        walk += hypot(vx, vy) * dt * 0.18f
        if (hypot(vx, vy) > 20f && Random.nextFloat() < dt * 8)
            parts.add(Part(px, py + 7, Random.nextFloat() * 10 - 5, -6f, 0.5f, if (tAt(px, py) == 1) 0x99E3CC8EL else 0x77806040L))
        if (hypot(jx, jy) > 0.2f) { val d = hypot(jx, jy); fx = jx / d; fy = jy / d }
        food = max(0f, food - dt * 0.7f)
        if (food <= 0f) hp -= dt * 2
        if (fire && hypot(px - fireX, py - fireY) < 35 && food > 0) hp = min(100f, hp + dt * 5)
        if (night() && objs.count { it.type == 3 } < min(2 + day, 7) && Random.nextFloat() < dt) {
            spawnPoint(px, py, 130f, 190f)?.let { objs.add(Obj(it.first, it.second, 3, 3 + day / 3)) }
        }
        if (night() && day % 3 == 0 && bossDay != day) {
            spawnPoint(px, py, 150f, 210f)?.let { bossDay = day; objs.add(Obj(it.first, it.second, 4, 25 + day * 3)); say("Raja Mimpi bangkit!") }
        }
        for (o in objs) {
            o.timer -= dt
            if (o.type == 2 && o.hp <= 0 && o.timer <= 0) o.hp = 3
            if (o.type < 3) continue
            val d = max(1f, hypot(px - o.x, py - o.y))
            val scared = fire && hypot(o.x - fireX, o.y - fireY) < 40
            val s = if (scared) -30f else 28f
            val mx = o.x + (px - o.x) / d * s * dt; val my = o.y + (py - o.y) / d * s * dt
            if (walkable(mx, o.y)) o.x = mx
            if (walkable(o.x, my)) o.y = my
            if (d < 11 && hurt <= 0) { hp -= (8 + day) * (0.5f + level * 0.5f) * (if (armor) 0.5f else 1f) * (if (o.type == 4) 2 else 1)
                hurt = 1f; if (buzz) performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }
        }
        objs.removeAll { it.type == 3 && hypot(it.x - px, it.y - py) > 480f }
        if (hp <= 0) {
            hp = 100f; food = 70f; wood /= 2; stone /= 2; px = startX; py = startY
            objs.removeAll { it.type >= 3 }; say("Kamu pingsan. Separuh bahan hilang.")
        }
    }

    private fun action() {
        if (hypot(px - oldX, py - oldY) < 24) { elderTalk(); return }
        swing = 0.25f
        val o = objs.filter { (it.type >= 3 || it.hp > 0) && hypot(it.x - px - fx * 10, it.y - py - fy * 10) < 18 }
            .minByOrNull { hypot(it.x - px, it.y - py) } ?: return
        o.hp -= if (o.type >= 3 && sword) 3 else 1
        val pc = when (o.type) { 0 -> 0xFF8BD36AL; 1 -> 0xFFD0D6E0L; 2 -> 0xFFFF5C7AL; else -> 0xFFC07BFFL }
        repeat(14) { parts.add(Part(o.x, o.y - 8, Random.nextFloat() * 70 - 35, Random.nextFloat() * -55, 0.6f, pc)) }
        when (o.type) {
            0 -> { wood++; tw++; gain(1); say("+1 kayu") }
            1 -> { stone++; ts++; gain(1); say("+1 batu") }
            2 -> { berry++; tb++; say("+1 buah"); if (o.hp <= 0) o.timer = 40f }
            3 -> { o.x += fx * 10; o.y += fy * 10; if (o.hp <= 0) { kills++; tk++; gain(8); say("Makhluk kalah") } }
            4 -> if (o.hp <= 0) { boss = 1; tk++; potion += 3; gain(60); say("Raja Mimpi tumbang! +3 ramuan") }
        }
        if (o.hp <= 0 && o.type != 2) objs.remove(o)
        if (o.hp <= 0 && o.type < 2) spawnOne(o.type, Random, true)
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

    // ===== Primitif gambar =====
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
    private fun tri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, col: Long) {
        val q = Path(); q.moveTo(x1, y1); q.lineTo(x2, y2); q.lineTo(x3, y3); q.close(); p.color = col.toInt(); cv.drawPath(q, p)
    }
    private fun tint(c: Int, f: Float): Int {
        val r = (((c shr 16) and 255) * f).toInt().coerceIn(0, 255)
        val g = (((c shr 8) and 255) * f).toInt().coerceIn(0, 255)
        val b = ((c and 255) * f).toInt().coerceIn(0, 255)
        return (c and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
    }
    private fun text(s: String, x: Float, y: Float, col: Long = 0xFFFFFFFF, size: Float = 8f, al: Paint.Align = Paint.Align.LEFT) {
        p.typeface = tfB; p.textSize = size; p.color = col.toInt(); p.textAlign = al
        p.setShadowLayer(1.5f, 0f, 0.8f, 0xAA000000.toInt()); cv.drawText(s, x, y, p); p.clearShadowLayer()
        p.textAlign = Paint.Align.LEFT
    }
    private fun titleW(s: String, size: Float): Float {
        p.typeface = tfBlack; p.textSize = size; p.letterSpacing = 0.06f
        val w = p.measureText(s); p.letterSpacing = 0f; return w
    }
    private fun title(s: String, x: Float, y: Float, size: Float) {
        p.typeface = tfBlack; p.textSize = size; p.textAlign = Paint.Align.LEFT; p.letterSpacing = 0.06f
        p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.17f; p.strokeJoin = Paint.Join.ROUND; p.color = 0xFF2A1450.toInt()
        cv.drawText(s, x, y + 1.6f, p)
        p.style = Paint.Style.FILL; p.color = -1
        p.shader = LinearGradient(0f, y - size * 0.8f, 0f, y, 0xFFFFF2A8.toInt(), 0xFFFF7A2E.toInt(), Shader.TileMode.CLAMP)
        cv.drawText(s, x, y, p); p.shader = null
        p.letterSpacing = 0f; p.strokeJoin = Paint.Join.MITER
    }
    private fun panel(r: RectF, top: Long, bottom: Long, rad: Float = 6f) {
        grad(r, top, bottom, rad)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f; p.color = 0x55FFFFFF; cv.drawRoundRect(r, rad, rad, p); p.style = Paint.Style.FILL
    }
    private fun bar(x: Float, y: Float, w: Float, hh: Float, frac: Float, c1: Long, c2: Long) {
        grad(RectF(x, y, x + w, y + hh), 0xAA000000, 0xAA000000, hh / 2)
        val f = frac.coerceIn(0f, 1f)
        if (f > 0.02f) { grad(RectF(x, y, x + max(hh, w * f), y + hh), c1, c2, hh / 2)
            p.color = 0x44FFFFFF; cv.drawRoundRect(RectF(x + 1, y + 0.6f, x + max(hh, w * f) - 1, y + hh * 0.45f), hh / 2, hh / 2, p) }
    }
    private fun icon(k: Int, x: Float, y: Float) {
        when (k) {
            0 -> { ball(x - 2f, y - 1f, 2.7f, 0xFFFF8A9AL, 0xFFD21C3CL); ball(x + 2f, y - 1f, 2.7f, 0xFFFF8A9AL, 0xFFD21C3CL); tri(x - 4.7f, y - 0.2f, x, y + 4.8f, x + 4.7f, y - 0.2f, 0xFFD21C3CL) }
            1 -> { ball(x, y + 0.5f, 4f, 0xFFFFC857L, 0xFFE08A1EL); line(x, y - 3f, x + 2f, y - 5f, 1f, 0xFF4FA35AL) }
            2 -> { line(x - 4f, y + 2f, x + 4f, y - 2f, 3.2f, 0xFF8A5A33L); oval(x + 4f, y - 2f, 1.5f, 1.5f, 0xFFE2C08DL) }
            3 -> ball(x, y, 4.2f, 0xFFD5DAE3L, 0xFF5B6070L)
            4 -> { ball(x - 1.5f, y + 1f, 2.7f, 0xFFFF7A90L, 0xFFB3173AL); ball(x + 2f, y - 1f, 2.7f, 0xFFFF7A90L, 0xFFB3173AL) }
            5 -> { box(x - 1.6f, y - 5f, 3.2f, 3f, 0xFFCFD8E8L); ball(x, y + 1f, 4f, 0xFF9BF0B8L, 0xFF1E9A5AL) }
            6 -> ball(x, y, 4.2f, 0xFFFFF2A8L, 0xFFFFA52EL)
            else -> { ball(x, y, 4.2f, 0xFFFFFBE0L, 0xFFC8B878L); oval(x + 2f, y - 1.5f, 3f, 3f, 0xFF2A2150L) }
        }
    }

    // ===== Karakter =====
    private fun person(x: Float, y: Float, coat: Long, hair: Long) {
        val moving = hypot(vx, vy) > 5 && coat == 0xFFD9483BL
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

    // ===== Pohon, batu, semak (varian per medan) =====
    private fun tree(t: Int, w: Float) {
        oval(3f, 9f, 13f, 4f, 0x55000000L)
        when (t) {
            1 -> { line(0f, 8f, 2f, -3f, 3.4f, 0xFF7A5230); line(2f, -3f, 5f + w * 0.4f, -14f, 2.8f, 0xFF8A6038)
                val tx = 5f + w * 0.4f
                for (a in 0..5) { val ang = a * 1.05f + sin(clock * 1.5f + a) * 0.1f
                    line(tx, -14f, tx + cos(ang) * 11f, -14f + sin(ang) * 4f + 3f, 2.4f, if (a % 2 == 0) 0xFF3F9A4A else 0xFF2A7A3A) }
                oval(tx - 1.5f, -12f, 1.4f, 1.4f, 0xFF6B4A1E); oval(tx + 1.8f, -12.5f, 1.4f, 1.4f, 0xFF6B4A1E) }
            4 -> { line(0f, 8f, 0f, -2f, 4f, 0xFF4A2E1A)
                tri(-11f + w, 2f, 11f + w, 2f, w, -14f, 0xFF1F5A44); tri(-9f + w, -5f, 9f + w, -5f, w, -20f, 0xFF2A7253)
                tri(-6f + w, -12f, 6f + w, -12f, w, -28f, 0xFF3A8C62) }
            3 -> { line(0f, 8f, 0f, -6f, 6f, 0xFF5A3A22)
                ball(-8f + w, -10f, 11f, 0xFF4E9A48, 0xFF123A22); ball(8f + w, -11f, 11f, 0xFF4E9A48, 0xFF123A22)
                ball(w, -21f, 13f, 0xFF63B056, 0xFF173F28) }
            else -> { line(0f, 7f, w / 2, -7f, 5f, 0xFF6B4226)
                ball(-6f + w, -9f, 9f, 0xFF4FA35A, 0xFF163F2A); ball(7f + w, -10f, 9f, 0xFF4FA35A, 0xFF163F2A)
                ball(w, -17f, 11f, 0xFF78C667, 0xFF1F5533) }
        }
    }
    private fun rock(t: Int) {
        if (t == 4) { oval(3f, 6f, 14f, 4f, 0x55000000L); ball(0f, -2f, 10f, 0xFFB5BBC8, 0xFF3C414D); ball(8f, 2f, 6f, 0xFF9EA5B3, 0xFF3A3F4A)
            oval(-2f, -9f, 6f, 2.2f, 0xAA6BAA55) }
        else { oval(2f, 5f, 11f, 3.5f, 0x55000000L); ball(0f, -1f, 8f, 0xFFD5DAE3, 0xFF4B505C); ball(6f, 2f, 5f, 0xFFBFC5D0, 0xFF454A55) }
    }
    private fun thing(o: Obj) {
        val x = o.x; val y = o.y
        if (o.type <= 2) {
            val s = 0.85f + h(x.toInt(), y.toInt()) * 0.4f
            val w = sin(clock * 1.3f + x) * 1.2f
            val t = tAt(x, y)
            cv.save(); cv.translate(x, y); cv.scale(s, s)
            when (o.type) {
                0 -> tree(t, w)
                1 -> rock(t)
                else -> { oval(0f, 5f, 10f, 3f, 0x55000000L); ball(-4f, 0f, 6f, 0xFF66B85C, 0xFF1D4D2E); ball(4f, -1f, 7f, 0xFF66B85C, 0xFF1D4D2E)
                    for (i in 0 until o.hp) ball(-5f + i * 5, -2f + i % 2 * 3, 2f, 0xFFFF9AA8, 0xFFB3173A) }
            }
            cv.restore()
            return
        }
        if (o.type == 3) monster(x, y, 1f)
        else { monster(x, y, 2.4f); box(x - 22, y - 42, 44f, 4f, 0xAA000000); box(x - 21, y - 41, max(0, o.hp) * 42f / (25 + day * 3), 2f, 0xFFE8364F) }
    }
    private fun prop(q: Prop) {
        val x = q.x; val y = q.y; val sw = sin(clock * 2 + x * 0.1f)
        when (q.k) {
            0 -> { val cols = longArrayOf(0xFFFF9EC4, 0xFFFFE066, 0xFFFFFFFF, 0xFFB48CFF)
                val c0 = cols[(h(x.toInt(), y.toInt()) * 4).toInt().coerceAtMost(3)]
                for (i in 0..3) { val ox = (i - 1.5f) * 3.5f; line(x + ox, y, x + ox + sw * 0.4f, y - 4f, 0.8f, 0xFF3F8A3F); oval(x + ox + sw * 0.4f, y - 5f, 1.7f, 1.7f, c0) } }
            1 -> { for (i in 0..1) { val ox = i * 5f - 2f; box(x + ox - 0.8f, y - 3f, 1.6f, 3f, 0xFFE8DCC0); oval(x + ox, y - 3.5f, 3f, 2f, 0xFFD2483B); oval(x + ox - 1f, y - 4f, 0.5f, 0.5f, 0xFFFFFFFF) } }
            2 -> { oval(x, y + 2f, 10f, 2.5f, 0x44000000L); line(x - 9f, y, x + 9f, y + 1f, 5f, 0xFF6B4226); oval(x + 9f, y + 1f, 2.5f, 2.5f, 0xFFD9B98A); line(x - 9f, y - 1.5f, x + 7f, y - 1.2f, 1f, 0x44FFFFFF) }
            3 -> { for (i in 0..3) { val ox = (i - 1.5f) * 2.6f; line(x + ox, y + 2f, x + ox + sw * 1.2f, y - 9f - i % 2 * 3f, 1f, 0xFF7FA84A); oval(x + ox + sw * 1.2f, y - 10f - i % 2 * 3f, 0.9f, 2f, 0xFF6B4A22) } }
            4 -> { oval(x, y + 3f, 8f, 2.4f, 0x44000000L); ball(x - 3f, y, 5f, 0xFF5FB052, 0xFF1D4D2E); ball(x + 3f, y - 1f, 5.5f, 0xFF5FB052, 0xFF1D4D2E) }
            else -> { oval(x, y + 2.5f, 6f, 1.8f, 0x44000000L); ball(x, y, 4f, 0xFFC4C9D4, 0xFF4B505C) }
        }
    }
    private fun logo(x: Float, y: Float, k: Float) {
        val pulse = 0.5f + 0.5f * sin(clock * 2)
        oval(x, y, 32 * k, 32 * k, 0x16FFC94A); oval(x, y, 27 * k, 27 * k, (0x20 + (pulse * 0x20).toInt()).toLong() shl 24 or 0xFFC94AL)
        cv.save()
        val clip = Path(); clip.addCircle(x, y, 22 * k, Path.Direction.CW); cv.clipPath(clip)
        grad(RectF(x - 23 * k, y - 23 * k, x + 23 * k, y + 23 * k), 0xFF141A55, 0xFF4A86B0)
        for (i in 0 until 7) oval(x + (i * 13 % 36 - 18) * k, y + (i * 7 % 20 - 20) * k, 0.7f * k, 0.7f * k, 0xCCFFFFFF)
        oval(x - 9 * k, y - 11 * k, 5.5f * k, 5.5f * k, 0xFFFFF3B0); oval(x - 7 * k, y - 12.5f * k, 4.8f * k, 4.8f * k, 0xFF1B2362)
        oval(x, y + 12 * k, 26 * k, 8 * k, 0xFF2B6F9E)
        oval(x - 3 * k, y + 8 * k, 15 * k, 5 * k, 0xFF2F7A45); oval(x - 3 * k, y + 6.5f * k, 11 * k, 3.5f * k, 0xFF4FA35A)
        line(x - 7 * k, y + 7 * k, x - 4 * k, y - 4 * k, 2.2f * k, 0xFF6B4226)
        for (a in 0..4) { val ang = -2.9f + a * 0.62f; line(x - 4 * k, y - 4 * k, x - 4 * k + cos(ang) * 8 * k, y - 4 * k + sin(ang) * 4 * k + 1.5f * k, 1.7f * k, if (a % 2 == 0) 0xFF3F9A4A else 0xFF2A7A3A) }
        val g = y - 6 * k + sin(clock * 2) * 1.6f * k; val cx2 = x + 8 * k
        oval(cx2, g, 10 * k, 10 * k, 0x44FFD060)
        tri(cx2, g - 11 * k, cx2 + 6.5f * k, g, cx2, g + 11 * k, 0xFFFF6A3D)
        tri(cx2, g - 11 * k, cx2 - 6.5f * k, g, cx2, g + 11 * k, 0xFFFFC94A)
        tri(cx2, g - 11 * k, cx2 - 3.5f * k, g - 1 * k, cx2, g + 2 * k, 0xCCFFF6BE)
        for (i in 0..2) line(x - 22 * k, y + (13 + i * 3) * k, x + 22 * k, y + (13 + i * 3) * k + sin(clock * 2 + i) * k, 0.8f * k, 0x44FFFFFF)
        cv.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * k; p.shader = LinearGradient(x, y - 22 * k, x, y + 22 * k, 0xFFFFF2A8.toInt(), 0xFFE0861E.toInt(), Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, 22 * k, p); p.shader = null; p.style = Paint.Style.FILL
    }
    private fun scenery() {
        val w = vw.toFloat()
        grad(RectF(0f, 0f, w, 180f), 0xFF0B0A26, 0xFF7A4284)
        for (i in 0 until 70) oval((i * 97 % vw).toFloat(), (i * 53 % 105).toFloat(), 0.7f, 0.7f, if (sin(clock * 2 + i) > 0) 0xFFFFFFFF else 0x55FFFFFF)
        oval(w - 50, 28f, 26f, 26f, 0x22FFF2C0); oval(w - 50, 28f, 20f, 20f, 0x22FFF2C0); ball(w - 50, 28f, 13f, 0xFFFFFBE0, 0xFFE0C878)
        for (i in 0..2) oval((i * 150f + clock * 6f) % (w + 120) - 60, 34f + i * 18f, 34f, 5f, 0x22FFD9F0)
        for (i in 0..5) oval(i * w / 5, 150f, w / 7, 25f + i % 2 * 14, 0xFF342457)
        val ix = w * 0.5f
        oval(ix, 148f, 38f, 9f, 0xFF1B1440); oval(ix - 6, 142f, 20f, 7f, 0xFF241A52)
        line(ix - 4, 146f, ix - 1, 128f, 2f, 0xFF140E30)
        for (a in 0..4) { val ang = -2.9f + a * 0.62f; line(ix - 1, 128f, ix - 1 + cos(ang) * 10, 128f + sin(ang) * 5 + 2, 1.6f, 0xFF140E30) }
        grad(RectF(0f, 145f, w, 180f), 0xFF2B6F92, 0xFF0E2747)
        for (i in 0 until 24) { val x = (i * 61 + clock * 8) % w; line(x, 150f + i % 6 * 5, x + 10, 150f + i % 6 * 5, 0.8f, 0x66BFE8FF) }
        oval(w - 50, 156f, 8f, 1.2f, 0x55FFF2C0); oval(w - 50, 163f, 14f, 1.4f, 0x33FFF2C0)
    }

    // ===== Landmark =====
    private fun wreck(x: Float, y: Float) {
        oval(x, y + 10, 34f, 8f, 0x55000000L)
        val hull = Path().apply { moveTo(x - 30, y - 2); quadTo(x - 8, y + 14, x + 30, y - 8); lineTo(x + 26, y - 17); lineTo(x - 26, y - 13); close() }
        p.color = 0xFF5A3A24.toInt(); cv.drawPath(hull, p)
        for (i in 0..2) line(x - 25 + i * 2, y - 11 + i * 4, x + 24 - i * 3, y - 14 + i * 4, 0.9f, 0xFF3B2314)
        line(x + 4, y - 14, x + 12, y - 36, 3f, 0xFF6B4226)
        val sw = sin(clock * 1.6f) * 2
        tri(x + 12, y - 35, x + 12, y - 18, x - 3 + sw, y - 20, 0xDDD8D0B8)
        box(x - 22, y - 20, 6f, 6f, 0xFF7A5230); box(x - 22, y - 20, 6f, 1.2f, 0xFFB08A5A)
    }
    private fun ruins(x: Float, y: Float) {
        val pu = 0.5f + 0.5f * sin(clock * 2)
        oval(x, y + 2, 34f, 18f, 0x22000000); oval(x, y + 1, 18f, 9f, (0x18 + (pu * 0x18).toInt()).toLong() shl 24 or 0x7FF3FFL)
        for (i in 0..5) { val a = i * 1.047f; val bx = x + cos(a) * 24; val by = y + sin(a) * 14; val hh = if (i % 2 == 0) 14f else 8f
            box(bx - 3f, by - hh, 6f, hh, 0xFF9AA0AD); box(bx - 3f, by - hh, 2f, hh, 0xFFC4C9D4); box(bx - 4f, by - hh - 1.5f, 8f, 2f, 0xFFB5BBC8) }
        box(x - 8f, y - 6f, 16f, 8f, 0xFF7C828F); box(x - 8f, y - 6f, 16f, 2f, 0xFFB5BBC8)
        oval(x, y - 2f, 3f, 1.5f, (0x66 + (pu * 0x99).toInt()).toLong() shl 24 or 0x7FF3FFL)
    }
    private fun tent(x: Float, y: Float) {
        oval(x, y + 6, 14f, 3.5f, 0x55000000L)
        tri(x - 13, y + 5, x + 13, y + 5, x, y - 14, 0xFFB8433A); tri(x, y - 14, x + 13, y + 5, x + 2, y + 5, 0xFF8A2A24)
        tri(x - 4, y + 5, x + 3, y + 5, x - 0.5f, y - 5, 0xFF2A1430)
    }

    private fun world() {
        val tx = (px - vw / 2).coerceIn(0f, max(0f, mapW - vw)); val ty = (py - vh / 2).coerceIn(0f, mapH - vh)
        if (camX < 0) { camX = tx; camY = ty }
        camX += (tx - camX) * 0.12f; camY += (ty - camY) * 0.12f
        cv.save(); cv.translate(-camX, -camY)
        val ix0 = (camX / cs).toInt().coerceAtLeast(0); val ix1 = ((camX + vw) / cs).toInt().coerceAtMost(gw - 1)
        val iy0 = (camY / cs).toInt().coerceAtLeast(0); val iy1 = ((camY + vh) / cs).toInt().coerceAtMost(gh - 1)
        p.style = Paint.Style.FILL; p.shader = null
        val e = cs + 0.6f
        for (iy in iy0..iy1) for (ix in ix0..ix1) {
            val t = tI(ix, iy); val n = h(ix, iy)
            val x = ix * cs.toFloat(); val y = iy * cs.toFloat()
            if (wet(t)) {
                val wv = sin(clock * 1.4f + ix * 0.3f + iy * 0.17f)
                val f = 0.82f + 0.3f * vn(ix * 0.04f, iy * 0.04f) + 0.06f * wv + (n - 0.5f) * 0.05f
                p.color = tint(if (t == 5) 0xFF2F8FAE.toInt() else 0xFF1D6A93.toInt(), f); cv.drawRect(x, y, x + e, y + e, p)
                if (land(ix - 1, iy) || land(ix + 1, iy) || land(ix, iy - 1) || land(ix, iy + 1)) {
                    p.color = ((0.3f + 0.25f * sin(clock * 2 + ix * 0.4f)) * 255).toInt().coerceIn(0, 255) shl 24 or 0xFFFFFF; cv.drawRect(x, y, x + e, y + e, p)
                } else if (n > 0.985f && wv > 0.6f) { p.color = 0x99FFFFFF.toInt(); cv.drawRect(x, y, x + 2f, y + 1f, p) }
            } else {
                var f = 0.9f + 0.2f * n + (vn(ix * 0.1f, iy * 0.1f) - 0.5f) * 0.3f
                if (t == 1 && (!land(ix - 1, iy) || !land(ix + 1, iy) || !land(ix, iy - 1) || !land(ix, iy + 1))) f *= 0.86f
                val base = when (t) { 1 -> 0xFFE3CC8E; 2 -> 0xFF5BAA4F; 3 -> 0xFF2F7041; else -> 0xFF8C919B }
                p.color = tint(base.toInt(), f); cv.drawRect(x, y, x + e, y + e, p)
            }
        }
        val bx0 = (camX / 12).toInt(); val bx1 = ((camX + vw) / 12).toInt() + 1
        val by0 = (camY / 12).toInt(); val by1 = ((camY + vh) / 12).toInt() + 1
        for (by in by0..by1) for (bx in bx0..bx1) {
            val hv = h(bx * 7 + 3, by * 13 + 5); if (hv > 0.5f) continue
            val x = bx * 12f + h(bx, by * 3) * 10f; val y = by * 12f + h(bx * 3, by) * 10f
            val w = sin(clock * 2 + x * 0.05f)
            when (tAt(x, y)) {
                2 -> { line(x, y, x - 2 + w, y - 4, 0.9f, 0xFF8FD46F); line(x, y, x + 2 + w, y - 3, 0.9f, 0xFF4E9A4A)
                    if (hv < 0.03f) oval(x + 4, y - 1, 1.5f, 1.5f, if (hv < 0.015f) 0xFFFFE066 else 0xFFFF9EC4) }
                3 -> { line(x, y, x - 3 + w, y - 3, 0.9f, 0xFF3E8C4A); line(x, y, x + 3 + w, y - 4, 0.9f, 0xFF245A34)
                    if (hv < 0.04f) oval(x + 3, y, 2f, 1.2f, 0x88B8782A) }
                1 -> if (hv < 0.12f) oval(x, y, 1.6f, 1f, if (hv < 0.06f) 0xFFF4E9CC else 0xFFC9B27A)
                4 -> if (hv < 0.3f) oval(x, y, 1.8f, 1.1f, 0xFFB9BEC9)
            }
        }
        for (i in 0 until 5) oval(((i * 470f + clock * 7f) % (mapW + 500f)) - 250f, 120f + (i * 190f) % mapH, 110f, 45f, 0x16000000L)
        val l = camX - 60; val r = camX + vw + 60; val tp = camY - 60; val bt = camY + vh + 60
        for (q in props) if (q.x > l && q.x < r && q.y > tp && q.y < bt) prop(q)
        if (wreckX > l && wreckX < r && wreckY > tp && wreckY < bt) wreck(wreckX, wreckY)
        if (ruinX > l && ruinX < r && ruinY > tp && ruinY < bt) ruins(ruinX, ruinY)
        if (oldX > l && oldX < r && oldY > tp && oldY < bt) tent(oldX - 28, oldY + 6)
        if (fire) {
            oval(fireX, fireY + 3, 28f, 14f, 0x33FF9A2E); line(fireX - 8, fireY + 5, fireX + 8, fireY + 1, 3.5f, 0xFF5A3825); line(fireX - 8, fireY + 1, fireX + 8, fireY + 5, 3.5f, 0xFF6B4226)
            for (n in 0..2) ball(fireX + sin(clock * 9 + n * 2) * 2, fireY - n * 4, 6f - n * 1.5f, 0xFFFFF2A8, 0xCCFF5A1A)
            if (Random.nextFloat() < 0.15f) parts.add(Part(fireX, fireY - 8, Random.nextFloat() * 14 - 7, -28f, 1f, 0xFFFFC04D))
        }
        var drawn = false
        for (o in objs.filter { it.x > camX - 50 && it.x < camX + vw + 50 && it.y > camY - 60 && it.y < camY + vh + 60 }.sortedBy { it.y }) {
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
    }

    private fun render() {
        btns.clear()
        if (screen != 1) { menu(); return }
        world()
        val t = time % 90f
        if (t in 42f..58f) { p.color = (((1f - abs(t - 50f) / 8f).coerceIn(0f, 1f) * 0x38).toInt() shl 24) or 0xFF7A30
            cv.drawRect(0f, 0f, vw.toFloat(), 180f, p) }
        val dark = min(((t - 50) / 8).coerceIn(0f, 1f), ((90 - t) / 4).coerceIn(0f, 1f))
        if (dark > 0) {
            val lit = fire && hypot(px - fireX, py - fireY) < 60
            val lx = (if (lit) fireX else px) - camX; val ly = (if (lit) fireY else py) - camY
            p.color = -1; p.alpha = (dark * 255).toInt()
            p.shader = RadialGradient(lx, ly, if (lit) 150f else 100f, if (lit) 0x10FF8020 else 0x20100830, 0xE60A0620.toInt(), Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, vw.toFloat(), 180f, p); p.shader = null; p.alpha = 255
            for (n in 0 until 14) oval((n * 71 + sin(clock + n) * 20 + vw) % vw, 40f + n * 37 % 120 + cos(clock * 1.4f + n) * 9, 1.1f, 1.1f, 0xCCE8FF7A)
        }
        p.color = -1; p.shader = RadialGradient(vw / 2f, 90f, vw * 0.65f, 0x00000000, 0x55000000, Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, vw.toFloat(), 180f, p); p.shader = null

        // HUD kiri atas
        panel(RectF(4f, 4f, 94f, 35f), 0xCC2A2150, 0xCC140E2C)
        icon(0, 11f, 10f); bar(18f, 7f, 72f, 6f, hp / 100f, 0xFFFF6A7A, 0xFFC4122E)
        icon(1, 11f, 20f); bar(18f, 17f, 72f, 6f, food / 100f, 0xFFFFC857, 0xFFE0801E)
        text("Lv$lv", 8f, 31.5f, 0xFFFFD447, 7f); bar(26f, 28f, 64f, 3f, xp / (lv * 20f), 0xFF9BF0B8, 0xFF1E9A5A)
        // minimap
        panel(RectF(4f, 38f, 64f, 76f), 0xCC2A2150, 0xCC140E2C, 5f)
        cv.drawBitmap(miniBmp, null, RectF(6f, 40f, 62f, 74f), bp)
        fun mm(x: Float, y: Float) = Pair(6f + x / mapW * 56f, 40f + y / mapH * 34f)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.6f; p.color = 0x99FFFFFF.toInt()
        val c0 = mm(camX, camY); cv.drawRect(c0.first, c0.second, c0.first + vw / mapW * 56f, c0.second + vh / mapH * 34f, p); p.style = Paint.Style.FILL
        for (o in objs) if (o.type >= 3) { val m = mm(o.x, o.y); box(m.first - 1f, m.second - 1f, 2f, 2f, 0xFFE8364F) }
        val mo = mm(oldX, oldY); box(mo.first - 1f, mo.second - 1f, 2f, 2f, 0xFFFFD447)
        if (fire) { val mf = mm(fireX, fireY); box(mf.first - 1f, mf.second - 1f, 2f, 2f, 0xFFFF8A3D) }
        val mp = mm(px, py); oval(mp.first, mp.second, if (sin(clock * 6) > 0) 1.8f else 1.2f, if (sin(clock * 6) > 0) 1.8f else 1.2f, 0xFFFFFFFF)
        // hari & waktu
        panel(RectF(67f, 38f, 108f, 50f), 0xCC2A2150, 0xCC140E2C, 5f)
        icon(if (night()) 7 else 6, 74f, 44f); text("Hari $day", 80f, 47f, size = 7.5f)
        // misi aktif
        val qs = listOf("Temui Pak Wira", "Buat api unggun, lapor", "Buat pedang, lapor", "Kalahkan makhluk $kills/5", "Kembali ke Pak Wira")[quest.coerceIn(0, 4)]
        panel(RectF(4f, 79f, 12f + qs.length * 3.5f, 90f), 0xAA2A2150, 0xAA140E2C, 5f); text(qs, 8f, 87f, 0xFFFFD447, 7f)
        // sumber daya kanan atas
        val rx = vw - 132f
        panel(RectF(rx, 4f, vw - 4f, 17f), 0xCC2A2150, 0xCC140E2C)
        val items = intArrayOf(wood, stone, berry, potion)
        for (i in 0..3) { icon(2 + i, rx + 9 + i * 32f, 10.5f); text("${items[i]}", rx + 16 + i * 32f, 13.5f, size = 8f) }
        if (noteT > 0) { val nw = note.length * 4.2f + 16
            panel(RectF(vw / 2f - nw / 2, 24f, vw / 2f + nw / 2, 38f), 0xDD3A2D6B, 0xDD1A1236, 7f)
            text(note, vw / 2f, 34f, 0xFFFFE066, 8f, Paint.Align.CENTER) }
        // joystick
        val jcx = if (joyId >= 0) jox else 42f; val jcy = if (joyId >= 0) joy0 else 142f
        p.color = 0x22FFFFFF; cv.drawCircle(jcx, jcy, 26f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x66FFFFFF; cv.drawCircle(jcx, jcy, 26f, p); p.style = Paint.Style.FILL
        ball(jcx + jx * 18, jcy + jy * 18, 10f, 0xCCFFFFFF, 0xAA9AA6D8)
        btn("AKSI", vw - 46f, 132f, 40f, 40f, 0xFFC4473AL, 20f) { action() }
        btn("MAKAN", vw - 90f, 146f, 40f, 26f) { eat() }
        btn("RAMUAN $potion", vw - 46f, 102f, 40f, 24f) { if (potion > 0) { potion--; hp = min(100f, hp + 50) } else say("Ramuan habis"); Unit }
        btn("TAS", vw - 90f, 116f, 40f, 24f) { screen = 3 }
        btn("MISI", vw - 90f, 19f, 40f, 16f) { back = 1; screen = 2 }
        btn("II", vw - 46f, 19f, 40f, 16f) { screen = 5 }
        if (talk.isNotEmpty()) {
            panel(RectF(8f, 116f, vw - 8f, 174f), 0xF02A2150, 0xF0140E2C, 8f)
            val full = talk.first(); val ci = full.indexOf(": ")
            val who = if (ci in 1..14) full.substring(0, ci) else ""; val body = if (who.isEmpty()) full else full.substring(ci + 2)
            if (who.isNotEmpty()) { panel(RectF(14f, 108f, 26f + who.length * 4.6f, 121f), 0xFFC4473A, 0xFF8A2A24, 5f); text(who, 20f, 117.5f, size = 8f) }
            p.typeface = tfB; p.textSize = 8f
            var ln = ""; var y = 135f
            for (w in body.split(" ")) {
                if (p.measureText(ln + w) > vw - 40) { text(ln, 16f, y); y += 11; ln = ""; p.typeface = tfB; p.textSize = 8f }
                ln += "$w "
            }
            text(ln, 16f, y); text("ketuk untuk lanjut", vw - 104f, 169f, 0xFF9D93C4, 7f)
        }
        if (choosing) {
            panel(RectF(8f, 40f, vw / 2f - 4, 140f), 0xF0386A94, 0xF0183450, 8f); panel(RectF(vw / 2f + 4, 40f, vw - 8f, 140f), 0xF04A8C58, 0xF01E4A2C, 8f)
            text("PULANG", vw / 4f, 92f, size = 11f, al = Paint.Align.CENTER); text("JAGA PULAU", vw * 0.75f, 92f, size = 11f, al = Paint.Align.CENTER)
            text("Rakit: 15 kayu 8 batu", vw / 4f, 106f, 0xFFD0E4F4, 7f, Paint.Align.CENTER)
        }
        if (ending.isNotEmpty()) {
            box(0f, 0f, vw.toFloat(), vh.toFloat(), 0xF0100A22)
            text(ending, vw / 2f, 85f, size = 9f, al = Paint.Align.CENTER); text("TAMAT - ketuk untuk main lagi", vw / 2f, 110f, 0xFFFFD447, 8f, Paint.Align.CENTER)
        }
    }

    private fun btn(label: String, x: Float, y: Float, w: Float, hh: Float, col: Long = 0xCC3A2D6BL, rd: Float = 6f, act: () -> Unit) {
        val r = RectF(x, y, x + w, y + hh)
        val down = flash > 0 && r == lastR
        p.color = 0x55000000; cv.drawRoundRect(RectF(x, y + 1.8f, x + w, y + hh + 1.8f), rd, rd, p)
        p.color = -1
        p.shader = LinearGradient(0f, y, 0f, y + hh, if (down) 0xFFFFD447.toInt() else tint(col.toInt(), 1.45f), col.toInt(), Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, rd, rd, p); p.shader = null
        p.color = 0x22FFFFFF; cv.drawRoundRect(RectF(x + 1, y + 1, x + w - 1, y + hh * 0.45f), rd, rd, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f; p.color = 0x77FFFFFF; cv.drawRoundRect(r, rd, rd, p); p.style = Paint.Style.FILL
        val sz = min(if (w < 50) 7f else 9f, (w - 6f) / (label.length * 0.48f))
        text(label, r.centerX(), r.centerY() + sz * 0.35f, 0xFFFFFFFF, sz, Paint.Align.CENTER)
        btns.add(Btn(r, act))
    }

    private fun newGame() {
        prefs.edit().clear().putBoolean("buzz", buzz).putInt("diff", level).apply()
        load(); spawnWorld(); started = true; ending = ""; choosing = false; time = 0f; camX = -1f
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
            logo(c, 56f, 0.5f + a * 0.8f)
            val full = "PULAU TERAKHIR"; val tx = c - titleW(full, 22f) / 2
            title(full.take((loadT * 9).toInt().coerceAtMost(14)), tx, 112f, 22f)
            text(tips[(loadT / 1.1f).toInt() % tips.size], c, 132f, 0xFFE0D6FF, 8f, Paint.Align.CENTER)
            text("Memuat pulau... ${(min(1f, loadT / 3) * 100).toInt()}%", c, 148f, size = 8f, al = Paint.Align.CENTER)
            bar(c - 80, 154f, 160f, 6f, loadT / 3, 0xFFFFE066, 0xFFFF6A3D)
            if (loadT >= 3.2f) screen = 0
            return
        }
        if (screen == 0) {
            logo(70f, 104f, 1.3f); title("PULAU TERAKHIR", 14f, 34f, 22f); text("Bertahan di pulau yang bernapas", 16f, 49f, 0xFFE0D6FF, 8.5f)
            text("v3.1", 6f, 176f, 0x99FFFFFF, 6.5f)
            val x = vw - 130f
            panel(RectF(x - 8f, 40f, vw - 6f, 170f), 0xAA2A2150, 0xAA140E2C, 10f)
            if (started) btn("LANJUTKAN", x, 46f, 110f, 20f, 0xFFC4473AL) { screen = 1 }
            btn("GAME BARU", x, 70f, 110f, 20f) { if (started) screen = 7 else newGame(); Unit }
            btn("MISI", x, 94f, 52f, 20f) { back = 0; screen = 2 }
            btn("BANTUAN", x + 58, 94f, 52f, 20f) { screen = 4 }
            btn("PENGATURAN", x, 118f, 110f, 20f) { back = 0; screen = 6 }
            btn("KELUAR", x, 142f, 110f, 20f) { (context as android.app.Activity).finish() }
            return
        }
        panel(RectF(10f, 8f, vw - 10f, 172f), 0xF23A2D6B, 0xF2150F30, 10f)
        when (screen) {
            2 -> for ((i, m) in misi.withIndex()) {
                val y = 14f + i * 17; val n = min(m.now(), m.target); val done = claimed and (1 shl i) != 0
                text("${m.nama}  $n/${m.target}", 18f, y + 8)
                bar(18f, y + 11f, vw - 92f, 3f, n / m.target.toFloat(), 0xFF9BF0B8, 0xFF1E9A5A)
                if (done) text("Selesai", vw - 62f, y + 9, 0xFF6DB559)
                else if (n >= m.target) btn("KLAIM", vw - 66f, y, 46f, 14f, 0xFFC4473AL) {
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
                btn("LANJUT", c - 55, 30f, 110f, 22f, 0xFFC4473AL) { screen = 1 }
                btn("PENGATURAN", c - 55, 58f, 110f, 22f) { back = 5; screen = 6 }
                btn("SIMPAN KE LOBI", c - 55, 86f, 110f, 22f) { save(); screen = 0 }
            }
            6 -> {
                btn("Getar: ${if (buzz) "NYALA" else "MATI"}", c - 70, 40f, 140f, 22f) { buzz = !buzz; prefs.edit().putBoolean("buzz", buzz).apply() }
                btn("Sulit: ${listOf("MUDAH", "NORMAL", "SUSAH")[level]}", c - 70, 70f, 140f, 22f) { level = (level + 1) % 3; prefs.edit().putInt("diff", level).apply() }
            }
            7 -> {
                text("Hapus progres dan mulai baru?", c, 56f, size = 9f, al = Paint.Align.CENTER)
                btn("YA, MULAI BARU", c - 60, 70f, 120f, 22f, 0xFFC4473AL) { newGame() }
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
