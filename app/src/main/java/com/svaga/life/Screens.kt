package com.svaga.life

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.svaga.life.core.Content
import com.svaga.life.core.HeroClass
import com.svaga.life.core.Rules
import com.svaga.life.core.Stat
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter

fun classLook(c: HeroClass) = when (c) {
    HeroClass.WARRIOR -> tr("+20% опыта · красный плащ", "+20% XP · a red cape")
    HeroClass.SAGE -> tr("+20% опыта · остроконечная шляпа", "+20% XP · a pointed hat")
    HeroClass.MASTER -> tr("+20% опыта · пояс с инструментами", "+20% XP · a tool belt")
    HeroClass.BARD -> tr("+20% опыта · перо на голове", "+20% XP · a feather")
    HeroClass.WANDERER -> tr("+20% опыта · скатка за спиной", "+20% XP · a bedroll")
    HeroClass.KEEPER -> tr("+20% опыта · сияние над головой", "+20% XP · a halo")
}

fun className(c: HeroClass) = when (c) {
    HeroClass.WARRIOR -> tr("Воин", "Warrior")
    HeroClass.SAGE -> tr("Мудрец", "Sage")
    HeroClass.MASTER -> tr("Мастер", "Master")
    HeroClass.BARD -> tr("Бард", "Bard")
    HeroClass.WANDERER -> tr("Странник", "Wanderer")
    HeroClass.KEEPER -> tr("Хранитель", "Keeper")
}

// ======================= Hero =======================

@Composable
fun HeroScreen(vm: Vm, onSettings: () -> Unit, onChronicle: () -> Unit = {}, onYear: () -> Unit = {}, onSkills: () -> Unit = {}) {
    val s = vm.state
    val h = s.hero ?: return
    val lv = Rules.heroLevel(s)
    val stats = Rules.statLevels(s)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ГЕРОЙ", "HERO"), Modifier.weight(1f))
            Text("🌳", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onSkills).padding(8.dp))
            Text("🎆", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onYear).padding(8.dp))
            Text("📜", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onChronicle).padding(8.dp))
            Icon(Icons.Filled.Settings, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onSettings).padding(8.dp))
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val bob by rememberInfiniteTransition(label = "bob").animateFloat(0f, -6f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "b")
            Box(contentAlignment = Alignment.Center) {
                Sprite(h.race, h.color, Modifier.size(128.dp).graphicsLayer { translationY = bob })
                // worn gear on the hero, coloured by rarity
                val gear = s.equipped.mapNotNull { (slot, id) -> s.items.firstOrNull { it.id == id }?.let { slot to rarityColor(it.rarity) } }.toMap()
                GearOverlay(gear, Modifier.size(128.dp).graphicsLayer { translationY = bob })
                // the class is seen on the hero too
                ClassOverlay(h.heroClass, Modifier.size(128.dp).graphicsLayer { translationY = bob })
                if (Festive.on(vm.today) && com.svaga.life.core.Slot.HEAD !in gear) SantaHat(Modifier.size(128.dp).graphicsLayer { translationY = bob })
                // the companion pet sits next to the hero
                com.svaga.life.core.Home.active(s)?.let { p ->
                    val st = com.svaga.life.core.Home.STAGES.indexOf(com.svaga.life.core.Home.stage(s, p))
                    Text(com.svaga.life.core.Home.kind(p.kind).emoji, fontSize = (26 + st * 4).sp,
                        modifier = Modifier.align(Alignment.BottomEnd).offset(x = 52.dp).graphicsLayer { translationY = -bob })
                }
            }
            Spacer(Modifier.height(8.dp))
            H2(h.name)
            Small(tr("Уровень ${lv.level}", "Level ${lv.level}") + (h.heroClass?.let { " · " + classEmoji(it) + " " + className(it) } ?: ""))
            val titles = Rules.titles(s)
            if ("founder" in titles) {
                Spacer(Modifier.height(4.dp))
                Text(
                    tr("❄️ ОСНОВАТЕЛЬ", "❄️ FOUNDER"), color = Color(0xFF9FDBFF), fontSize = 9.sp, fontFamily = Pixel,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, Color(0xFF9FDBFF).copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
            if (titles.isNotEmpty()) {
                val t = Content.TITLES.first { it.code == titles.last() }
                Spacer(Modifier.height(4.dp))
                Body("${t.emoji} ${t.name.get(RU)}", color = Gold, size = 14.sp)
            }
        }
        StatRadar(stats.mapValues { it.value.level }, Modifier.fillMaxWidth().height(240.dp).padding(16.dp))

        Section(tr("Характеристики", "Stats"))
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 14.dp) {
            Stat.entries.forEach { st ->
                val p = stats.getValue(st)
                val lk = look(st)
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(lk.emoji, fontSize = 20.sp, modifier = Modifier.width(32.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Body(lk.name, Modifier.weight(1f), weight = FontWeight.SemiBold, size = 14.sp)
                            Text("${p.level}", color = lk.color, fontSize = 12.sp, fontFamily = Pixel)
                        }
                        Spacer(Modifier.height(4.dp))
                        Bar(p.fraction, lk.color, height = 6.dp)
                    }
                }
            }
        }

        val freePoints = Stat.entries.sumOf { com.svaga.life.core.Skills.points(s, it).coerceAtLeast(0) }
        if (freePoints > 0) {
            Spacer(Modifier.height(10.dp))
            PixelButton(tr("🌳 ОЧКИ НАВЫКОВ: $freePoints", "🌳 SKILL POINTS: $freePoints"), onSkills, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = Green)
        }

        GearSection(vm)

        FriendsSection(vm)

        AllPeopleSection(vm)

        // ---------- class ----------
        Section(tr("Класс", "Class"))
        if (lv.level < HeroClass.UNLOCK_LEVEL) {
            Small(tr("Класс открывается на ${HeroClass.UNLOCK_LEVEL} уровне: +20% опыта в двух характеристиках.", "Classes open at level ${HeroClass.UNLOCK_LEVEL}: +20% XP in two stats."), Modifier.padding(horizontal = 20.dp))
        } else {
            val can = vm.canChangeClass()
            HeroClass.entries.forEach { c ->
                val on = h.heroClass == c
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp).clip(shape)
                        .background(if (on) Cyan.copy(alpha = 0.12f) else Panel).border(1.dp, if (on) Cyan else Line, shape)
                        .clickable(enabled = can && !on) { vm.pickClass(c) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(classEmoji(c), fontSize = 18.sp, modifier = Modifier.width(30.dp))
                    Column(Modifier.weight(1f)) {
                        Body(className(c), weight = FontWeight.SemiBold)
                        Small(classLook(c))
                    }
                    Small("${look(c.a).emoji} ${look(c.a).name} + ${look(c.b).emoji} ${look(c.b).name}")
                }
            }
            Small(
                if (can) tr("Класс можно сменить раз в сезон.", "You can change class once a season.")
                else tr("В этом сезоне класс уже выбран.", "Class already chosen this season."),
                Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        BonusCard(vm)

        // ---------- titles ----------
        Section(tr("Титулы", "Titles"))
        val got = Rules.titles(s).toSet()
        Content.TITLES.forEach { t ->
            val on = t.code in got
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (on) t.emoji else "🔒", fontSize = 20.sp, modifier = Modifier.width(34.dp))
                Column {
                    Body(t.name.get(RU), color = if (on) Ink else Muted, weight = FontWeight.SemiBold, size = 14.sp)
                    Small(t.how.get(RU))
                }
            }
        }

        // ---------- history ----------
        Section(tr("Последние дела", "Recent deeds"))
        val fmt = DateTimeFormatter.ofPattern("d MMM")
        s.events.takeLast(15).reversed().forEach { e ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Small(e.day.format(fmt), Modifier.width(56.dp))
                Body(e.title, Modifier.weight(1f), size = 14.sp)
                Text("+${e.totalXp}", color = Cyan, fontSize = 10.sp, fontFamily = Pixel)
            }
        }
        if (s.events.isEmpty()) Small(tr("Пока пусто — сделай первое дело на вкладке «День».", "Nothing yet — do your first deed on the Day tab."), Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(24.dp))
    }
}

// ======================= Map =======================

private data class Land(val stat: Stat, val emoji: String, val ru: String, val en: String, val bossRu: String, val bossEn: String)

private val LANDS = listOf(
    Land(Stat.STR, "⛰️", "Кузничные горы", "Forge Mountains", "Каменный тролль Лени", "Stone Troll of Sloth"),
    Land(Stat.AGI, "🌾", "Ветреные степи", "Windy Steppes", "Вихрь-Сидень", "The Couch Whirl"),
    Land(Stat.INT, "📚", "Звёздная библиотека", "Star Library", "Сфинкс Отвлечения", "Sphinx of Distraction"),
    Land(Stat.SPI, "🌲", "Тихая роща", "Quiet Grove", "Тень Бессонницы", "Shadow of Insomnia"),
    Land(Stat.CHA, "🎪", "Ярмарочный город", "Fair Town", "Горгулья Одиночества", "Gargoyle of Loneliness"),
    Land(Stat.CRA, "⚙️", "Мастерские Туле", "Workshops of Thule", "Дракон Прокрастинации", "Dragon of Procrastination"),
)

private fun stepName(code: String) = when (code) {
    "rituals3" -> tr("Выполни 3 ритуала", "Do 3 rituals")
    "level3" -> tr("Дойди до 3 уровня", "Reach level 3")
    "focus25" -> tr("Фокус-сессия 25 минут", "A 25-minute focus session")
    "steps7000" -> tr("7 000 шагов за день (ритуал шагов)", "7,000 steps in a day (steps ritual)")
    "quests3" -> tr("Все 3 задания дня за один день", "All 3 daily quests in one day")
    "streak3" -> tr("Серия 3 дня подряд по одному ритуалу", "A 3-day streak on one ritual")
    "walk50k" -> tr("Пройди 50 000 шагов (ритуал шагов)", "Walk 50,000 steps (steps ritual)")
    "agi3" -> tr("Ловкость 3 уровня", "Agility level 3")
    "boss1" -> tr("Победи первого босса", "Defeat your first boss")
    "level6" -> tr("Дойди до 6 уровня", "Reach level 6")
    "focus5x25" -> tr("5 фокус-сессий по 25+ минут", "5 focus sessions of 25+ minutes")
    "int4" -> tr("Интеллект 4 уровня", "Intellect level 4")
    "streak7" -> tr("Серия 7 дней подряд", "A 7-day streak")
    "gear2" -> tr("Надень 2 предмета снаряжения", "Wear 2 pieces of gear")
    "level9" -> tr("Дойди до 9 уровня", "Reach level 9")
    "spi4" -> tr("Дух 4 уровня", "Spirit level 4")
    "rest10" -> tr("10 раз выполни ритуал Духа или сна", "Do a Spirit or sleep ritual 10 times")
    "streak10" -> tr("Серия 10 дней подряд", "A 10-day streak")
    "perfect3" -> tr("3 идеальных дня", "3 perfect days")
    "level12" -> tr("Дойди до 12 уровня", "Reach level 12")
    "cha5" -> tr("Обаяние 5 уровня", "Charisma level 5")
    "quests30" -> tr("Выполни 30 заданий дня", "Complete 30 daily quests")
    "rewards3" -> tr("Купи себе 3 награды в лавке", "Buy yourself 3 rewards in the shop")
    "titles6" -> tr("Получи 6 титулов", "Earn 6 titles")
    "level15" -> tr("Дойди до 15 уровня", "Reach level 15")
    "cra5" -> tr("Мастерство 5 уровня", "Craft level 5")
    "bosses3" -> tr("Победи 3 боссов", "Defeat 3 bosses")
    "streak21" -> tr("Серия 21 день подряд", "A 21-day streak")
    "gear5" -> tr("Надень 5 предметов снаряжения", "Wear 5 pieces of gear")
    "level18" -> tr("Дойди до 18 уровня", "Reach level 18")
    "all6" -> tr("Все шесть характеристик 6 уровня", "All six stats at level 6")
    "streak14" -> tr("Серия 14 дней подряд", "A 14-day streak")
    "events10" -> tr("Прими 10 случайных событий", "Take 10 random events")
    "spring10" -> tr("10 дел этой весной", "10 deeds this spring")
    "level22" -> tr("Дойди до 22 уровня", "Reach level 22")
    else -> code
}

private fun chapterName(n: Int) = (tr("ГЛАВА $n · ", "CHAPTER $n · ") + chapterTitle(n)).uppercase()

@Composable
fun MapScreen(vm: Vm, onBook: () -> Unit = {}) {
    val s = vm.state
    // the first land whose chapter is not claimed yet is the one in play
    val current = (1..Rules.CHAPTERS).firstOrNull { "chapter$it" !in s.granted }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("КАРТА", "MAP"), Modifier.weight(1f))
            Text(
                tr("📖 Книга историй", "📖 Stories"), color = Gold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, Gold.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).clickable(onClick = onBook).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Dialogue(when (current) {
            1 -> tr("Туман Безделья накрыл шесть земель. Каждая глава освобождает одну — начнём с гор.",
                "The Fog of Idleness covers six lands. Each chapter frees one — let's start with the mountains.")
            2 -> tr("Горы свободны! Дальше Ветреные степи: там нужны ноги и первая победа над боссом.",
                "The mountains are free! Next, the Windy Steppes: you'll need your legs and a first boss win.")
            3 -> tr("Степи дышат! Звёздная библиотека ждёт тех, кто умеет сосредоточиться.",
                "The steppes breathe again! The Star Library awaits those who can focus.")
            4 -> tr("Совень нашёл след: Туман рождается в Мастерских Туле. Но сначала — Тихая роща, где никто не может уснуть.",
                "Soven found the trail: the Fog is born in the Workshops of Thule. But first, the Quiet Grove, where nobody can sleep.")
            5 -> tr("Роща спит. Теперь Ярмарочный город: против Горгульи Одиночества один не справится.",
                "The grove sleeps. Now Fair Town: nobody beats the Gargoyle of Loneliness alone.")
            6 -> tr("Последняя земля. Мастерские Туле и Дракон Прокрастинации на горе «начну с понедельника».",
                "The last land. The Workshops of Thule and the Dragon of Procrastination on its pile of \"I'll start on Monday\".")
            7 -> if (Rules.chapterOpen(7, s, vm.today)) tr("Весна пришла! За краем карты — Тридевятое царство. Там ждёт Жар-птица и Марена-Зима.",
                "Spring is here! Beyond the map lies the Thrice-Nine Kingdom, with the Firebird and Marena the Winter.")
            else tr("Шесть земель свободны! За краем карты горит огонёк — дорога туда откроется 20 марта, с Весенним пробуждением. А пока можно путешествовать.",
                "All six lands are free! A light glows beyond the map — the road there opens on 20 March with Spring Awakening. Meanwhile, you can travel.")
            else -> tr("Шесть земель свободны, а Туман стал маленьким облачком. Теперь можно путешествовать: в землях ещё много тайных мест!",
                "All six lands are free, and the Fog became a little cloud. Now you can travel: the lands still hide many secret places!")
        }, Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(12.dp))
        LANDS.forEachIndexed { i, land ->
            val n = i + 1
            val hasChapter = n <= Rules.CHAPTERS
            val claimed = "chapter$n" in s.granted
            val open = hasChapter && Rules.chapterOpen(n, s)
            val lk = look(land.stat)
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).clip(shape)
                    .background(Brush.linearGradient(listOf(lk.color.copy(alpha = if (open) 0.28f else 0.08f), Panel)))
                    .border(1.dp, if (open && !claimed) lk.color else Line, shape).padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(land.emoji, fontSize = 28.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Body(tr(land.ru, land.en), weight = FontWeight.Bold, color = if (open) Ink else Muted)
                        Small(lk.emoji + " " + lk.name + " · " + tr("босс: ", "boss: ") + tr(land.bossRu, land.bossEn))
                    }
                    if (!open) Icon(Icons.Filled.Lock, null, tint = Muted)
                    else if (claimed) Text("✅", fontSize = 20.sp)
                }
                if (open && !claimed) {
                    val steps = Rules.chapter(n, s)
                    Spacer(Modifier.height(10.dp))
                    Text(chapterName(n), color = Gold, fontSize = 9.sp, fontFamily = Pixel)
                    Spacer(Modifier.height(8.dp))
                    steps.forEach { st ->
                        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (st.done) "✅" else "⬜", fontSize = 15.sp)
                            Spacer(Modifier.width(8.dp))
                            Body(stepName(st.code), size = 14.sp, color = if (st.done) Muted else Ink)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val chest = if (n > 1) tr(" · 🎁", " · 🎁") else ""
                    PixelButton(
                        tr("ЗАБРАТЬ НАГРАДУ · +${Rules.chapterXp(n)}$chest", "CLAIM REWARD · +${Rules.chapterXp(n)}$chest"), { vm.claimChapter(n) },
                        Modifier.fillMaxWidth(), color = Gold, enabled = steps.all { it.done },
                    )
                } else if (claimed) {
                    Spacer(Modifier.height(6.dp))
                    Small(tr("Земля свободна от тумана.", "This land is free of fog."), color = Green)
                } else {
                    Spacer(Modifier.height(6.dp))
                    Small(
                        if (hasChapter) tr("Откроется после предыдущей главы.", "Opens after the previous chapter.")
                        else tr("Скрыто туманом.", "Hidden in fog."),
                    )
                }
            }
        }
        Chapter7Card(vm) { stepName(it) }
        TravelSection(vm, LANDS.map { it.emoji to tr(it.ru, it.en) })
        Spacer(Modifier.height(24.dp))
    }
}

// ======================= Shop =======================

@Composable
fun ShopScreen(vm: Vm, onOpen: (Tab) -> Unit = {}) {
    val s = vm.state
    var adding by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ЛАВКА", "SHOP"), Modifier.weight(1f))
            Text("🪙 ${Rules.gold(s)}", color = Gold, fontSize = 14.sp, fontFamily = Pixel)
        }
        Dialogue(tr(
            "Золото — за твои дела. Трать его на награды, которые назначил себе сам, или на героя: питомцев, дом и мебель.",
            "Gold comes from your deeds. Spend it on rewards you set yourself, or on your hero: pets, the home and furniture.",
        ), Modifier.padding(horizontal = 16.dp))
        Section(tr("Мои награды", "My rewards"))
        if (s.rewards.isEmpty()) {
            Small(tr("Например: «Вечер в Mega Drive» — 300 🪙, «Пицца» — 800 🪙.", "For example: \"Evening with Mega Drive\" — 300 🪙, \"Pizza\" — 800 🪙."), Modifier.padding(horizontal = 20.dp))
        }
        s.rewards.forEach { r ->
            val can = Rules.gold(s) >= r.cost
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(shape).background(Panel).border(1.dp, Line, shape).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(r.emoji, fontSize = 24.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Body(r.title, weight = FontWeight.SemiBold)
                    Small("🪙 ${r.cost}")
                }
                PixelButton(tr("ВЗЯТЬ", "GET"), { vm.buy(r) }, color = Gold, enabled = can)
                Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.padding(start = 6.dp).clip(CircleShape).clickable { vm.removeReward(r) }.padding(6.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        PixelButton(tr("+ НОВАЯ НАГРАДА", "+ NEW REWARD"), { adding = true }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), filled = false)
        if (s.purchases.isNotEmpty()) {
            Section(tr("Покупки", "Purchases"))
            s.purchases.takeLast(10).reversed().forEach { p ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Body(p.title, Modifier.weight(1f), size = 14.sp)
                    Small("−${p.cost} 🪙")
                }
            }
        }
        Section(tr("Для героя", "For the hero"))
        val home = com.svaga.life.core.Home
        val lvl = home.level(s)
        val next = home.LEVELS.getOrNull(s.homeLevel + 1)
        HeroGood("🥚", tr("Яйцо питомца", "Pet egg"),
            tr("Из него вылупится спутник: дракончик, зайка, совёнок, черепашка, котик или бобрёнок.", "A companion hatches from it: a dragon, bunny, owlet, turtle, kitten or beaver."),
            "🪙 ${home.EGG_PRICE}", tr("КУПИТЬ", "BUY"), Rules.gold(s) >= home.EGG_PRICE) { vm.buyEgg() }
        HeroGood(lvl.emoji, tr("Дом: ", "Home: ") + lvl.name.get(RU),
            if (next != null) tr("Следующий — ${next.name.ru.lowercase()} за ${next.cost} 🪙, мест для вещей: ${next.slots}.", "Next: ${next.name.en.lowercase()} for ${next.cost} 🪙, ${next.slots} item slots.")
            else tr("Это замок — выше некуда!", "It's a castle — as high as it gets!"),
            null, tr("В ДОМ", "HOME"), true) { onOpen(Tab.HOME) }
        HeroGood("🛋️", tr("Мебельная лавка", "Furniture"),
            tr("Вещи дают бонусы к характеристикам и золоту. В доме ${s.furniture.size} из ${home.slots(s)}.", "Items boost stats and gold. ${s.furniture.size} of ${home.slots(s)} placed at home."),
            null, tr("В ДОМ", "HOME"), true) { onOpen(Tab.HOME) }
        HeroGood("🎁", tr("Сундуки и кузница", "Chests and forge"),
            if (s.chests > 0) tr("Неоткрытых сундуков: ${s.chests}. Открой их и надень снаряжение.", "Unopened chests: ${s.chests}. Open them and wear your gear.")
            else tr("Сундуки дают уровни, боссы и идеальные дни. Три вещи одной редкости переплавь в одну получше.", "Chests come from levels, bosses and perfect days. Melt three items of a rarity into a better one."),
            null, tr("ГЕРОЙ", "HERO"), true) { onOpen(Tab.HERO) }
        Spacer(Modifier.height(24.dp))
    }
    if (adding) {
        var title by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf("🎁") }
        var cost by remember { mutableStateOf("300") }
        AlertDialog(
            onDismissRequest = { adding = false },
            containerColor = Bg,
            title = { Text(tr("Новая награда", "New reward"), color = Ink) },
            text = {
                Column {
                    SvField(title, { title = it.take(40) }, tr("Награда", "Reward"))
                    Spacer(Modifier.height(8.dp))
                    SvField(emoji, { emoji = it.take(2) }, tr("Значок (эмодзи)", "Icon (emoji)"))
                    Spacer(Modifier.height(8.dp))
                    SvField(cost, { v -> cost = v.filter { it.isDigit() }.take(5) }, tr("Цена в золоте", "Price in gold"))
                }
            },
            confirmButton = {
                TextButton({ vm.addReward(title, emoji, cost.toIntOrNull() ?: 0); adding = false }, enabled = title.isNotBlank() && (cost.toIntOrNull() ?: 0) > 0) {
                    Text(tr("Добавить", "Add"), color = Cyan)
                }
            },
            dismissButton = { TextButton({ adding = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
        )
    }
}

@Composable
private fun HeroGood(emoji: String, title: String, hint: String, price: String?, action: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(shape).background(Panel).border(1.dp, Line, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Body(title, weight = FontWeight.SemiBold)
            Small(hint)
            if (price != null) Small(price, color = Gold)
        }
        Spacer(Modifier.width(8.dp))
        PixelButton(action, onClick, color = Gold, enabled = enabled, filled = price != null)
    }
}

// ======================= Focus =======================

@Composable
fun FocusScreen(vm: Vm, onClose: () -> Unit) {
    var stat by rememberSaveable { mutableStateOf(Stat.CRA) }
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val activity = LocalContext.current as? ComponentActivity
    // keep the screen on while the session runs
    DisposableEffect(startedAt) {
        if (startedAt > 0) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(startedAt) {
        while (startedAt > 0) {
            now = System.currentTimeMillis()
            if (now - startedAt >= minutes * 60_000L) {
                vm.finishFocus(stat, minutes)
                startedAt = 0
                onClose()
            }
            delay(500)
        }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ФОКУС", "FOCUS"), Modifier.weight(1f))
            if (startedAt == 0L) Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Spacer(Modifier.height(20.dp))
        val h = vm.state.hero
        val hammer by rememberInfiniteTransition(label = "work").animateFloat(0f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "w")
        Box(Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color(0xFF2A1A0E), Panel))), contentAlignment = Alignment.Center) {
            if (h != null) Sprite(h.race, h.color, Modifier.size(110.dp).graphicsLayer { translationY = if (startedAt > 0) -6f * hammer else 0f })
            if (startedAt > 0) Text("✨", fontSize = 22.sp, modifier = Modifier.align(Alignment.TopEnd).padding(14.dp).graphicsLayer { alpha = hammer })
        }
        Spacer(Modifier.height(24.dp))
        if (startedAt == 0L) {
            Small(tr("Что прокачиваем:", "What we level up:"))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Stat.CRA, Stat.INT, Stat.SPI).forEach { st -> Chip(look(st).emoji + " " + look(st).name, stat == st, { stat = st }, look(st).color) }
            }
            Spacer(Modifier.height(16.dp))
            Small(tr("Сколько минут:", "How many minutes:"))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 25, 45, 60).forEach { m -> Chip("$m", minutes == m, { minutes = m }) }
            }
            Spacer(Modifier.height(24.dp))
            Body(tr("+${minutes * 2} опыта за сессию", "+${minutes * 2} XP for the session"), color = Gold)
            Spacer(Modifier.height(16.dp))
            PixelButton(tr("НАЧАТЬ", "START"), { startedAt = System.currentTimeMillis() }, Modifier.fillMaxWidth(), color = Color(0xFFFFB547))
        } else {
            val left = (minutes * 60_000L - (now - startedAt)).coerceAtLeast(0) / 1000
            Text("%02d:%02d".format(left / 60, left % 60), color = Ink, fontSize = 40.sp, fontFamily = Pixel)
            Spacer(Modifier.height(12.dp))
            Bar(1f - left / (minutes * 60f), Color(0xFFFFB547), Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(20.dp))
            Body(tr("Телефон в сторону — герой работает в мастерской.", "Phone aside — your hero is working in the workshop."), color = Muted, align = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            val done = ((now - startedAt) / 60_000L).toInt()
            PixelButton(
                if (done >= Rules.FOCUS_MIN_MINUTES) tr("ЗАКОНЧИТЬ · +${done * 2}", "FINISH · +${done * 2}") else tr("СДАТЬСЯ", "GIVE UP"),
                {
                    if (done >= Rules.FOCUS_MIN_MINUTES) vm.finishFocus(stat, done)
                    startedAt = 0
                    onClose()
                },
                Modifier.fillMaxWidth(), filled = false, color = if (done >= Rules.FOCUS_MIN_MINUTES) Green else Red,
            )
            if (done < Rules.FOCUS_MIN_MINUTES) Small(tr("Опыт даётся от 15 минут.", "XP starts at 15 minutes."), Modifier.padding(top = 8.dp))
        }
    }
}

// ======================= Settings =======================

@Composable
fun SettingsScreen(vm: Vm, onClose: () -> Unit) {
    val h = vm.state.hero ?: return
    var name by remember { mutableStateOf(h.name) }
    var race by remember { mutableStateOf(h.race) }
    var color by remember { mutableIntStateOf(h.color) }
    var reset by remember { mutableStateOf(false) }
    var privacy by remember { mutableStateOf(false) }
    if (privacy) {
        androidx.activity.compose.BackHandler { privacy = false }
        PrivacyScreen { privacy = false }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            H1(tr("НАСТРОЙКИ", "SETTINGS"), Modifier.weight(1f))
            Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Spacer(Modifier.height(16.dp))
        SvField(name, { name = it.take(20) }, tr("Имя героя", "Hero name"))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Content.RACES.forEach { r -> Chip(raceName(r), race == r, { race = r }) } }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Content.COLORS.indices.forEach { i ->
                Box(Modifier.size(32.dp).clip(CircleShape).background(heroColor(i)).border(3.dp, if (i == color) Ink else Bg, CircleShape).clickable { color = i })
            }
        }
        Spacer(Modifier.height(16.dp))
        PixelButton(tr("СОХРАНИТЬ", "SAVE"), { vm.rename(name); vm.restyle(race, color); onClose() }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
        SvagaIdCard(vm)
        Spacer(Modifier.height(24.dp))
        ReminderSettings()
        Spacer(Modifier.height(10.dp))
        FestiveSettings()
        Spacer(Modifier.height(24.dp))
        FeedbackCard(vm)
        Spacer(Modifier.height(24.dp))
        AboutCard(onPrivacy = { privacy = true })
        Spacer(Modifier.height(20.dp))
        PixelButton(tr("НАЧАТЬ ЗАНОВО", "START OVER"), { reset = true }, Modifier.fillMaxWidth(), color = Red, filled = false)
    }
    if (reset) AlertDialog(
        onDismissRequest = { reset = false },
        containerColor = Bg,
        title = { Text(tr("Начать заново?", "Start over?"), color = Ink) },
        text = { Text(tr("Герой, опыт, ритуалы и награды удалятся с телефона и из облака Svaga ID.", "Your hero, XP, rituals and rewards will be deleted from this phone and the Svaga ID cloud."), color = Muted) },
        confirmButton = { TextButton({ reset = false; vm.resetGame(); onClose() }) { Text(tr("Удалить", "Delete"), color = Red) } },
        dismissButton = { TextButton({ reset = false }) { Text(tr("Отмена", "Cancel"), color = Muted) } },
    )
}

@Composable
private fun ReminderSettings() {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Reminders.enabled(ctx)) }
    var hour by remember { mutableIntStateOf(Reminders.hour(ctx)) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        on = ok
        Reminders.set(ctx, ok, hour)
    }
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Body(tr("Напоминание о ритуалах", "Ritual reminder"), weight = FontWeight.SemiBold)
                Small(tr("Раз в день, только если что-то осталось", "Once a day, only if something is left"))
            }
            androidx.compose.material3.Switch(
                checked = on,
                onCheckedChange = { v ->
                    if (v && !Reminders.canNotify(ctx) && android.os.Build.VERSION.SDK_INT >= 33) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else { on = v; Reminders.set(ctx, v, hour) }
                },
            )
        }
        if (on) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(9, 13, 19, 21).forEach { h -> Chip("$h:00", hour == h, { hour = h; Reminders.set(ctx, true, h) }) }
            }
        }
    }
}


/** A bug report or an idea straight to the creator of Svaga Life. */
@Composable
fun FeedbackCard(vm: Vm) {
    val ctx = LocalContext.current
    var kind by remember { mutableStateOf("bug") }
    var text by remember { mutableStateOf("") }
    var withLog by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    Section(tr("ОШИБКА ИЛИ ИДЕЯ", "BUG OR IDEA"))
    Card(Modifier.fillMaxWidth()) {
        Small(tr("Нашёл ошибку или есть идея? Напиши — создатель читает каждое сообщение.", "Found a bug or have an idea? Write it — the creator reads every message."))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("bug" to tr("Ошибка", "Bug"), "idea" to tr("Идея", "Idea"), "other" to tr("Другое", "Other")).forEach { (k, l) -> Chip(l, kind == k, { kind = k }) }
        }
        Spacer(Modifier.height(10.dp))
        SvField(text, { text = it.take(3000) }, tr("Что случилось или что предлагаешь", "What happened or what you suggest"), lines = 4)
        if (kind == "bug") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                androidx.compose.material3.Checkbox(withLog, { withLog = it })
                Small(tr("Приложить отчёт о последнем сбое", "Attach the last crash report"))
            }
        }
        msg?.let { Spacer(Modifier.height(6.dp)); Small(it) }
        Spacer(Modifier.height(10.dp))
        PixelButton(tr("ОТПРАВИТЬ", "SEND"), {
            busy = true
            vm.sendFeedback(kind, text.trim(), if (withLog && kind == "bug") CrashNote.read(ctx) else null) { err ->
                busy = false
                msg = err ?: tr("Спасибо! Сообщение отправлено.", "Thank you! The message is sent.")
                if (err == null) text = ""
            }
        }, Modifier.fillMaxWidth(), enabled = !busy && text.trim().length >= 5)
    }
}
