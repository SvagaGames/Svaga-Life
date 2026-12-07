package com.svaga.life

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.svaga.life.core.ChallengeStatus
import com.svaga.life.core.StepChallenges
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StepsScreen(vm: Vm, onBack: () -> Unit) {
    val s = vm.state
    val today = LocalDate.now()
    val currentMonth = YearMonth.from(today)
    val months = (listOf(currentMonth) + s.dailySteps.keys.map { YearMonth.from(it) }).distinct().sortedDescending()
    val views = StepChallenges.REGISTRY.map { def ->
        StepChallenges.evaluate(def, today, def.id in s.joinedChallenges, s.dailySteps, s.claimedChallenges)
    }
    val activeJoined = views.count { it.joined && it.status == ChallengeStatus.ACTIVE }
    val maxSlots = StepChallenges.maxActiveSlots(s.claimedChallenges.size)
    val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Шаги") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Месячная статистика", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(months, key = { it.toString() }) { month ->
                val rec = StepChallenges.buildMonthlyRecord(month, s.dailySteps, s.joinedChallenges, s.claimedChallenges, today)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${month.monthValue.toString().padStart(2, '0')}.${month.year}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Всего шагов: ${rec.totalSteps}")
                        Text("Выполнено вызовов: ${rec.completedChallengeIds.size}")
                        Text("Получено наград: ${rec.rewardCount}")
                        if (rec.earnedBadges.isNotEmpty()) Text("Бейджи: ${rec.earnedBadges.joinToString { it.title }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Вызовы (2026–2027)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Слоты: $activeJoined / $maxSlots", style = MaterialTheme.typography.labelLarge)
                }
            }
            items(views, key = { it.def.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("№${item.def.number} · ${item.def.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(item.status.label, style = MaterialTheme.typography.labelMedium)
                        }
                        Text("${item.def.start.format(dateFmt)} – ${item.def.end.format(dateFmt)} · Цель: ${item.def.targetSteps}", style = MaterialTheme.typography.bodySmall)
                        Text(item.def.description, style = MaterialTheme.typography.bodySmall)
                        if (item.joined) {
                            LinearProgressIndicator(progress = { item.progressPercent / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("${item.steps} / ${item.def.targetSteps} (${item.progressPercent}%)", style = MaterialTheme.typography.labelSmall)
                        }
                        if (item.status == ChallengeStatus.ACTIVE || item.status == ChallengeStatus.UPCOMING) {
                            if (item.joined) {
                                OutlinedButton(onClick = { vm.joinOrLeaveChallenge(item.def.id) }, enabled = !item.rewardClaimed) { Text("Выйти из вызова") }
                            } else {
                                Button(onClick = { vm.joinOrLeaveChallenge(item.def.id) }, enabled = activeJoined < maxSlots) { Text("Участвовать") }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
