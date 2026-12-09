package com.svaga.life

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashNote.install(applicationContext)
        enableEdgeToEdge()
        // Health Connect opens the app to show why it reads steps and sleep: show only the privacy text then
        val privacyOnly = intent?.action in setOf("androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE", "android.intent.action.VIEW_PERMISSION_USAGE")
        setContent { if (privacyOnly) PrivacyScreen { finish() } else App() }
    }
}

enum class Tab(val icon: ImageVector, val ru: String, val en: String) {
    DAY(Icons.Filled.WbSunny, "День", "Day"),
    HERO(Icons.Filled.Person, "Герой", "Hero"),
    HOME(Icons.Filled.Home, "Дом", "Home"),
    BOSSES(Icons.Filled.Whatshot, "Боссы", "Bosses"),
    MAP(Icons.Filled.Map, "Карта", "Map"),
    SHOP(Icons.Filled.Storefront, "Лавка", "Shop"),
}

@Composable
fun App(vm: Vm = viewModel()) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.onResume() }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { Updater.check(ctx); Festive.load(ctx) }
    Box(Modifier.fillMaxSize().background(Bg).systemBarsPadding()) {
        if (vm.state.hero == null) {
            Onboarding(vm)
        } else {
            var tab by rememberSaveable { mutableStateOf(Tab.DAY) }
            var focus by rememberSaveable { mutableStateOf(false) }
            var settings by rememberSaveable { mutableStateOf(false) }
            var chronicle by rememberSaveable { mutableStateOf(false) }
            var yearOpen by rememberSaveable { mutableStateOf(false) }
            var book by rememberSaveable { mutableStateOf(false) }
            var skills by rememberSaveable { mutableStateOf(false) }
            when {
                focus -> FocusScreen(vm) { focus = false }
                settings -> SettingsScreen(vm) { settings = false }
                chronicle -> ChronicleScreen(vm) { chronicle = false }
                yearOpen -> YearScreen(vm) { yearOpen = false }
                book -> StoryBookScreen(vm) { book = false }
                skills -> SkillsScreen(vm) { skills = false }
                else -> Column(Modifier.fillMaxSize()) {
                    if (Festive.on(vm.today)) Garland()
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            Tab.DAY -> DayScreen(vm, onFocus = { focus = true })
                            Tab.HERO -> HeroScreen(vm, onSettings = { settings = true }, onChronicle = { chronicle = true }, onYear = { yearOpen = true }, onSkills = { skills = true })
                            Tab.BOSSES -> BossesScreen(vm)
                            Tab.MAP -> MapScreen(vm, onBook = { book = true })
                            Tab.HOME -> HomeScreen(vm)
                            Tab.SHOP -> ShopScreen(vm, onOpen = { tab = it })
                        }
                    }
                    UpdateBanner()
                    BottomBar(tab) { tab = it }
                }
            }
            if (focus || settings || chronicle || yearOpen || book || skills) BackHandler { focus = false; settings = false; chronicle = false; yearOpen = false; book = false; skills = false }
        }
        // New Year snow over everything (touches pass through a Canvas)
        if (Festive.on(vm.today) && Festive.snow) Snowfall(Modifier.fillMaxSize())
        FriendDialog(vm)
        vm.levelUp?.let { LevelUpDialog(vm, it) }
        if (vm.perfectDay && vm.levelUp == null) PerfectDayDialog(vm)
        val sc = vm.scene
        if (sc != null && vm.levelUp == null && !vm.perfectDay) StoryDialog(vm, sc) { vm.sceneDone() }
        vm.toast?.let { t ->
            LaunchedEffect(t) {
                delay(2600)
                vm.toast = null
            }
            Box(Modifier.fillMaxSize().padding(bottom = 96.dp, start = 16.dp, end = 16.dp), contentAlignment = Alignment.BottomCenter) {
                Text(
                    t, color = Ink, fontSize = 14.sp, textAlign = TextAlign.Center, fontFamily = BodyFont,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Panel2).border(1.dp, Line, RoundedCornerShape(14.dp))
                        .clickable { vm.toast = null }.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun BottomBar(tab: Tab, onTab: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Panel).border(1.dp, Line).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Tab.entries.forEach { t ->
            val on = t == tab
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { onTab(t) }.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(t.icon, null, tint = if (on) Cyan else Muted, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(3.dp))
                Text(tr(t.ru, t.en), color = if (on) Cyan else Muted, fontSize = 12.sp, fontFamily = BodyFont)
            }
        }
    }
}

@Composable
private fun LevelUpDialog(vm: Vm, level: Int) {
    LaunchedEffect(level) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
            for (t in listOf(ToneGenerator.TONE_DTMF_5, ToneGenerator.TONE_DTMF_8, ToneGenerator.TONE_DTMF_D)) {
                tg.startTone(t, 120)
                delay(140)
            }
            delay(200)
            tg.release()
        }
    }
    val jump by rememberInfiniteTransition(label = "jump").animateFloat(0f, -14f, infiniteRepeatable(tween(380), RepeatMode.Reverse), label = "y")
    Dialog(onDismissRequest = { vm.dismissLevelUp() }) {
        Column(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF0E1A3A)).border(2.dp, Gold, RoundedCornerShape(22.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("НОВЫЙ УРОВЕНЬ!", "LEVEL UP!"), color = Gold, fontSize = 16.sp, fontFamily = Pixel)
            Spacer(Modifier.height(18.dp))
            val h = vm.state.hero
            if (h != null) Sprite(h.race, h.color, Modifier.size(96.dp).graphicsLayer { translationY = jump })
            Spacer(Modifier.height(12.dp))
            Text("$level", color = Ink, fontSize = 36.sp, fontFamily = Pixel)
            Spacer(Modifier.height(12.dp))
            Body(
                if (level == 5) tr("Теперь можно выбрать класс — загляни во вкладку «Герой».", "You can pick a class now — open the Hero tab.")
                else tr("Туман отступает. Так держать!", "The fog is retreating. Keep it up!"),
                color = Muted, align = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            PixelButton(tr("УРА!", "HOORAY!"), { vm.dismissLevelUp() }, color = Gold)
        }
    }
}

@Composable
private fun PerfectDayDialog(vm: Vm) {
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
    Dialog(onDismissRequest = { vm.perfectDay = false }) {
        Column(
            Modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xFF0B2230)).border(2.dp, Cyan, RoundedCornerShape(22.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("💎", fontSize = 56.sp, modifier = Modifier.graphicsLayer { scaleX = glow; scaleY = glow })
            Spacer(Modifier.height(12.dp))
            Text(tr("ИДЕАЛЬНЫЙ ДЕНЬ!", "PERFECT DAY!"), color = Cyan, fontSize = 15.sp, fontFamily = Pixel, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Body(
                tr("Все ритуалы и задания дня выполнены. Награда: +${com.svaga.life.core.Rules.PERFECT_GOLD} 🪙 и сундук.",
                    "Every ritual and quest of the day is done. Reward: +${com.svaga.life.core.Rules.PERFECT_GOLD} 🪙 and a chest."),
                color = Muted, align = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Small(tr("Идеальных дней: ${com.svaga.life.core.Rules.perfectDays(vm.state)}", "Perfect days: ${com.svaga.life.core.Rules.perfectDays(vm.state)}"))
            Spacer(Modifier.height(18.dp))
            PixelButton(tr("ЛЕГЕНДА!", "LEGENDARY!"), { vm.perfectDay = false }, color = Cyan)
        }
    }
}


/** The last crash, kept so a bug report can carry it (the player chooses to attach it). */
object CrashNote {
    fun install(ctx: android.content.Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { java.io.File(ctx.filesDir, "crash.txt").writeText(e.stackTraceToString().take(4000)) }
            previous?.uncaughtException(t, e)
        }
    }
    fun read(ctx: android.content.Context): String? =
        runCatching { java.io.File(ctx.filesDir, "crash.txt").takeIf { it.exists() }?.readText() }.getOrNull()
}
