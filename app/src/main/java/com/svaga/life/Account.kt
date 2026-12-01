package com.svaga.life

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Email + password form for Svaga ID (the same account as in Svaga Archive). */
@Composable
fun SignInForm(vm: Vm, onDone: () -> Unit = {}) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    SvField(email, { email = it.take(120) }, tr("Почта", "Email"))
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        pass, { pass = it.take(100) }, Modifier.fillMaxWidth(), label = { Text(tr("Пароль", "Password"), fontFamily = BodyFont) },
        singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink, unfocusedTextColor = Ink, focusedBorderColor = Cyan, unfocusedBorderColor = Line,
            focusedLabelColor = Cyan, unfocusedLabelColor = Muted, cursorColor = Cyan,
        ),
    )
    error?.let { Spacer(Modifier.height(8.dp)); Small(it, color = Red) }
    Spacer(Modifier.height(12.dp))
    if (busy) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Cyan) }
    else PixelButton(tr("ВОЙТИ", "SIGN IN"), {
        busy = true
        error = null
        scope.launch {
            error = vm.signIn(email, pass)
            busy = false
            if (error == null) onDone()
        }
    }, Modifier.fillMaxWidth(), enabled = email.contains('@') && pass.isNotEmpty())
    Spacer(Modifier.height(6.dp))
    Small(tr(
        "Нет аккаунта? Создай его в Svaga Archive — он общий для всех приложений Svaga Games.",
        "No account? Create one in Svaga Archive — it's shared by all Svaga Games apps.",
    ))
}

/** Settings card: who is signed in, when the hero was last saved to the cloud. */
@Composable
fun SvagaIdCard(vm: Vm) {
    Card(Modifier.fillMaxWidth()) {
        Body("Svaga ID", weight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        if (!vm.signedIn) {
            Small(tr(
                "Войди, чтобы герой хранился в облаке, переезжал на новый телефон и был виден друзьям.",
                "Sign in to keep your hero in the cloud, move it to a new phone and show it to friends.",
            ))
            Spacer(Modifier.height(12.dp))
            SignInForm(vm)
        } else {
            Small(vm.sync.displayName?.let { "$it · ${vm.sync.email}" } ?: (vm.sync.email ?: ""))
            Spacer(Modifier.height(4.dp))
            val last = vm.sync.lastSync
            Small(
                when {
                    vm.syncing -> tr("Сохраняю…", "Saving…")
                    vm.syncError == "offline" -> tr("Нет связи — сохраню, когда появится сеть", "Offline — will save when back online")
                    vm.syncError != null -> tr("Ошибка: ${vm.syncError}", "Error: ${vm.syncError}")
                    last > 0 -> tr("Сохранено в облаке: ", "Saved to the cloud: ") + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(last))
                    else -> tr("Ещё не сохранялось", "Not saved yet")
                },
                color = if (vm.syncError != null && vm.syncError != "offline") Red else Muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton(tr("СОХРАНИТЬ", "SYNC"), { vm.syncNow(loadFriends = true) }, Modifier.weight(1f), enabled = !vm.syncing)
                PixelButton(tr("ВЫЙТИ", "SIGN OUT"), { vm.signOut() }, Modifier.weight(1f), color = Muted, filled = false)
            }
        }
    }
}

/** Hero screen: friends from Svaga ID who also play Life, by level. */
@Composable
fun FriendsSection(vm: Vm) {
    Section(tr("Друзья", "Friends"))
    Column(Modifier.padding(horizontal = 20.dp)) {
        when {
            !vm.signedIn -> Small(tr(
                "Войди в Svaga ID в настройках — здесь появятся друзья и их герои.",
                "Sign in to Svaga ID in settings to see your friends and their heroes here.",
            ))
            vm.friends.isEmpty() -> Small(tr(
                "Пока никого. Добавляй друзей в Svaga Archive — те, кто играет в Life, появятся здесь.",
                "Nobody yet. Add friends in Svaga Archive — those who play Life will show up here.",
            ))
            else -> vm.friends.forEach { f ->
                Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).clickable { vm.openFriend(f) }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Sprite(f.race ?: "fox", f.color, Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Body(f.heroName, weight = FontWeight.SemiBold)
                            Small(f.displayName + (if (f.streak > 1) tr(" · серия ${f.streak} дн.", " · ${f.streak}-day streak") else ""))
                        }
                        Body(tr("УР. ${f.level}", "LV ${f.level}"), color = Gold, weight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
