package com.svaga.life

import android.app.Activity
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** The same text as on the web page; Health Connect opens this screen from its permission settings. */
const val PRIVACY_URL = "https://svagagames.github.io/svaga-archive/life/privacy.html"
const val DOWNLOAD_URL = "https://svagagames.github.io/svaga-archive/life/"

private fun privacyParts(): List<Pair<String, String>> = listOf(
    tr("Что хранится на телефоне", "What is kept on the phone") to tr(
        "Герой, ритуалы, отметки, награды, боссы и снаряжение лежат в одном файле внутри приложения. Без входа в Svaga ID никуда не отправляются.",
        "Your hero, rituals, ticks, rewards, bosses and gear live in one file inside the app. Without Svaga ID they are not sent anywhere.",
    ),
    tr("Шаги и сон", "Steps and sleep") to tr(
        "С твоего разрешения приложение читает из Health Connect число шагов за сегодня и длительность сна за прошлую ночь — только чтобы засчитать ритуалы «Шаги» и «Сон». Пульс, вес, места и прочие данные не читаются. Число шагов или часов сна сохраняется в отметке ритуала. Разрешение можно отозвать в настройках Health Connect.",
        "With your permission the app reads today's step count and last night's sleep length from Health Connect — only to count the Steps and Sleep rituals. Heart rate, weight, locations and other data are not read. The step or sleep amount is saved in the ritual's tick. You can revoke the permission in Health Connect settings.",
    ),
    tr("Svaga ID (по желанию)", "Svaga ID (optional)") to tr(
        "Если войти в Svaga ID, копия сохранения героя (включая отметки ритуалов с числом шагов и сна) хранится на сервере Svaga Games, чтобы герой переезжал на новый телефон. Друзья из Svaga ID видят имя героя, уровень, класс и серию. Почта и пароль — те же, что в Svaga Archive.",
        "If you sign in to Svaga ID, a copy of your hero's save (including ritual ticks with step and sleep amounts) is kept on the Svaga Games server so the hero can move to a new phone. Friends from Svaga ID see your hero's name, level, class and streak. Email and password are the same as in Svaga Archive.",
    ),
    tr("Что не делается", "What we don't do") to tr(
        "Нет рекламы, трекеров и продажи данных. Данные о здоровье не передаются третьим лицам и не используются для рекламы.",
        "No ads, no trackers, no selling of data. Health data is never shared with third parties or used for advertising.",
    ),
    tr("Как удалить", "How to delete") to tr(
        "«Начать заново» в настройках удаляет героя с телефона и из облака. «Выйти» отключает синхронизацию. Аккаунт Svaga ID удаляется в Svaga Archive.",
        "\"Start over\" in settings deletes the hero from the phone and the cloud. \"Sign out\" stops syncing. The Svaga ID account itself is deleted in Svaga Archive.",
    ),
)

@Composable
fun PrivacyScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(Bg).systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            H1(tr("ПРИВАТНОСТЬ", "PRIVACY"), Modifier.weight(1f))
            Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        }
        Spacer(Modifier.height(12.dp))
        privacyParts().forEach { (h, t) ->
            Body(h, weight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Small(t)
            Spacer(Modifier.height(16.dp))
        }
        Text(
            tr("Полная версия на сайте", "Full version on the web"), color = Cyan, fontSize = 14.sp,
            modifier = Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) } }.padding(vertical = 8.dp),
        )
    }
}

/** A thin bar above the tabs when a newer build is on GitHub. */
@Composable
fun UpdateBanner() {
    val o = Updater.offer ?: return
    val act = LocalContext.current as? Activity ?: return
    val scope = rememberCoroutineScope()
    var hidden by remember { mutableStateOf(false) }
    if (hidden) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(Panel2)
            .border(1.dp, Gold, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Body(tr("Вышло обновление", "Update available"), weight = FontWeight.SemiBold, size = 14.sp)
            Small(
                Updater.progress?.let { if (it < 1f) tr("Скачиваю… ${(it * 100).toInt()}%", "Downloading… ${(it * 100).toInt()}%") else tr("Готово к установке", "Ready to install") }
                    ?: tr("Версия ${o.version}", "Version ${o.version}"),
            )
        }
        Text(
            if (Updater.ready) tr("УСТАНОВИТЬ", "INSTALL") else tr("ОБНОВИТЬ", "UPDATE"), color = Gold, fontSize = 13.sp, fontFamily = Pixel,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = Updater.progress == null || Updater.ready) {
                if (Updater.ready) Updater.install(act) else scope.launch { Updater.download(act) }
            }.padding(8.dp),
        )
        Icon(Icons.Filled.Close, null, tint = Muted, modifier = Modifier.size(28.dp).clip(CircleShape).clickable { hidden = true }.padding(4.dp))
    }
}

/** Settings card: version, a manual update check and the privacy text. */
@Composable
fun AboutCard(onPrivacy: () -> Unit) {
    val ctx = LocalContext.current
    val act = ctx as? Activity
    val scope = rememberCoroutineScope()
    Card(Modifier.fillMaxWidth()) {
        Body("Svaga Life ${BuildConfig.VERSION_NAME}", weight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Small(tr(
            "Ретро-RPG, где герой растёт от твоих настоящих дел. Игра Svaga Games. Шрифт Press Start 2P (SIL OFL).",
            "A retro RPG where your hero grows from your real deeds. A Svaga Games game. Font: Press Start 2P (SIL OFL).",
        ))
        if (!Updater.selfUpdating) {
            Spacer(Modifier.height(10.dp))
            PixelButton(tr("ПРИВАТНОСТЬ", "PRIVACY"), onPrivacy, Modifier.fillMaxWidth(), color = Muted, filled = false)
            return@Card
        }
        Spacer(Modifier.height(10.dp))
        Small(
            when {
                Updater.checking -> tr("Проверяю обновления…", "Checking for updates…")
                Updater.failed -> tr("Не удалось проверить обновления", "Couldn't check for updates")
                Updater.offer != null -> tr("Вышло обновление ${Updater.offer!!.version}", "Update ${Updater.offer!!.version} is out")
                Updater.upToDate -> tr("Установлена последняя версия", "You have the latest version")
                else -> ""
            },
            color = if (Updater.offer != null) Gold else Muted,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (Updater.offer != null && act != null) PixelButton(tr("ОБНОВИТЬ", "UPDATE"), { scope.launch { Updater.download(act) } }, Modifier.weight(1f), color = Gold, enabled = Updater.progress == null)
            else PixelButton(tr("ПРОВЕРИТЬ", "CHECK"), { scope.launch { Updater.check(ctx, manual = true) } }, Modifier.weight(1f), enabled = !Updater.checking)
            PixelButton(tr("ПРИВАТНОСТЬ", "PRIVACY"), onPrivacy, Modifier.weight(1f), color = Muted, filled = false)
        }
    }
}
