package com.svaga.life.core

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.min

enum class ChallengeStatus(val code: String, val label: String) {
    UPCOMING("upcoming", "Предстоит"),
    ACTIVE("active", "Активен"),
    COMPLETED("completed", "Выполнен"),
    FAILED("failed", "Не выполнен");

    companion object {
        fun of(code: String): ChallengeStatus = entries.firstOrNull { it.code == code } ?: UPCOMING
    }
}

enum class LifeBadge(val code: String, val title: String, val condition: String) {
    CHALLENGE_DONE("challenge_done", "Вызов выполнен", "Успешное прохождение отдельного вызова"),
    MONTH_MAX("month_max", "Месяц на максимум", "Выполнение всех вызовов месяца"),
    ALMOST_THERE("almost_there", "Почти взял!", "Достижение не менее 90% цели"),
    MULTI_WALKER("multi_walker", "Мульти-ходок", "Выполнение двух или более вызовов за месяц");

    companion object {
        fun of(code: String): LifeBadge? = entries.firstOrNull { it.code == code }
    }
}

data class ChallengeDef(
    val id: String,
    val number: Int,
    val title: String,
    val description: String,
    val start: LocalDate,
    val end: LocalDate,
    val targetSteps: Int,
)

data class ChallengeView(
    val def: ChallengeDef,
    val joined: Boolean,
    val steps: Int,
    val progressPercent: Int,
    val status: ChallengeStatus,
    val rewardClaimed: Boolean,
)

data class MonthlyStepsRecord(
    val month: YearMonth,
    val totalSteps: Int,
    val completedChallengeIds: List<String>,
    val earnedBadges: List<LifeBadge>,
    val rewardCount: Int,
)

object StepChallenges {
    fun maxActiveSlots(completedCount: Int): Int = when {
        completedCount >= 25 -> 5
        completedCount >= 10 -> 4
        else -> 3
    }

    fun stepsInRange(dailySteps: Map<LocalDate, Int>, start: LocalDate, end: LocalDate): Int =
        dailySteps.entries.sumOf { (d, n) -> if (!d.isBefore(start) && !d.isAfter(end) && n > 0) n else 0 }

    fun evaluate(
        def: ChallengeDef,
        today: LocalDate,
        joined: Boolean,
        dailySteps: Map<LocalDate, Int>,
        claimedChallengeIds: Set<String>,
    ): ChallengeView {
        val endCap = if (today.isBefore(def.end)) today else def.end
        val steps = if (joined) stepsInRange(dailySteps, def.start, endCap) else 0
        val pct = if (def.targetSteps > 0) min(100, (steps * 100L / def.targetSteps).toInt()) else 0
        val claimed = def.id in claimedChallengeIds
        val status = when {
            claimed || (joined && steps >= def.targetSteps && !today.isBefore(def.start)) -> ChallengeStatus.COMPLETED
            today.isBefore(def.start) -> ChallengeStatus.UPCOMING
            today.isAfter(def.end) -> if (joined && steps >= def.targetSteps) ChallengeStatus.COMPLETED else ChallengeStatus.FAILED
            else -> ChallengeStatus.ACTIVE
        }
        return ChallengeView(def, joined, steps, pct, status, claimed)
    }

    fun buildMonthlyRecord(
        month: YearMonth,
        dailySteps: Map<LocalDate, Int>,
        joinedChallengeIds: Set<String>,
        claimedChallengeIds: Set<String>,
        asOfDate: LocalDate,
    ): MonthlyStepsRecord {
        val mStart = month.atDay(1)
        val mEnd = month.atEndOfMonth()
        val totalSteps = stepsInRange(dailySteps, mStart, mEnd)
        val views = REGISTRY.filter { !it.end.isBefore(mStart) && !it.start.isAfter(mEnd) }
            .map { evaluate(it, asOfDate, it.id in joinedChallengeIds, dailySteps, claimedChallengeIds) }
        val completed = views.filter { it.status == ChallengeStatus.COMPLETED && YearMonth.from(it.def.end) == month }.map { it.def.id }
        val ending = views.filter { YearMonth.from(it.def.end) == month }
        val badges = buildList {
            if (completed.isNotEmpty()) add(LifeBadge.CHALLENGE_DONE)
            if (completed.size >= 2) add(LifeBadge.MULTI_WALKER)
            if (views.any { it.joined && it.progressPercent >= 90 }) add(LifeBadge.ALMOST_THERE)
            if (ending.isNotEmpty() && ending.all { it.status == ChallengeStatus.COMPLETED }) add(LifeBadge.MONTH_MAX)
        }
        return MonthlyStepsRecord(month, totalSteps, completed, badges, completed.size + badges.size)
    }

    private fun c(n: Int, id: String, title: String, s: String, e: String, target: Int, desc: String) =
        ChallengeDef(id, n, title, desc, LocalDate.parse(s), LocalDate.parse(e), target)

    val REGISTRY: List<ChallengeDef> = listOf(
        c(1, "2026_12_december", "Декабрь '26", "2026-12-01", "2026-12-31", 200_000, "Пройдите 200 000 шагов с 1 по 31 декабря и получите виртуальную награду."),
        c(2, "2026_12_gifts", "Хожу за подарками", "2026-12-15", "2026-12-30", 88_000, "Пройдите 88 000 шагов по 30 декабря в поисках подарков."),
        c(3, "2026_12_nye_rush", "Новогодняя суета", "2026-12-20", "2026-12-31", 80_000, "Пройдите 80 000 шагов с 20 по 31 декабря и закройте год с наградой."),
        c(4, "2027_01_holidays", "Каникулы на ногах", "2027-01-01", "2027-01-10", 100_000, "100 000 шагов за 10 дней — и первый вызов года ваш!"),
        c(5, "2027_01_old_new_year", "Старый Новый год", "2027-01-10", "2027-01-14", 40_000, "Четыре дня — 40 000 шагов. Праздник продолжается!"),
        c(6, "2027_02_love_steps", "Шаги любви", "2027-02-07", "2027-02-14", 60_000, "Пройдите 60 000 шагов за неделю к 14 февраля."),
        c(7, "2027_02_soon_spring", "Скоро весна...", "2027-02-15", "2027-02-28", 90_000, "Пройдите с 15 по 28 февраля 90 000 шагов."),
        c(8, "2027_02_defender", "Защитный шаг", "2027-02-18", "2027-02-23", 50_000, "К 23 февраля: 50 000 шагов за 6 дней."),
        c(9, "2027_02_two_by_three", "Два по три", "2027-02-23", "2027-03-10", 125_000, "Пройти 125 000 шагов с 23 февраля по 10 марта."),
        c(10, "2027_03_eight_steps", "8 шагов для неё", "2027-03-01", "2027-03-08", 70_000, "К 8 марта — 70 000 шагов за 8 дней."),
        c(11, "2027_03_dentist", "Всё по зубам", "2027-03-06", "2027-03-22", 120_000, "Пройдите 120 000 шагов с 6 по 22 марта."),
        c(12, "2027_03_maslenitsa", "Масленичная неделя", "2027-03-08", "2027-03-14", 75_000, "75 000 шагов за неделю. Блины потом!"),
        c(13, "2027_03_no_hat", "Долой шапку", "2027-03-19", "2027-04-05", 110_000, "Пройдите с 19 марта по 5 апреля 110 000 шагов."),
        c(14, "2027_04_april_fools", "Первоапрельский обман", "2027-04-01", "2027-04-03", 25_000, "Пройди 25 000 шагов за три дня — и получи награду!"),
        c(15, "2027_04_coffee_walk", "С кофейком на прогулку", "2027-04-04", "2027-04-18", 90_000, "Пройдите с 4 по 18 апреля 90 000 шагов."),
        c(16, "2027_04_poehali", "Поехали!", "2027-04-07", "2027-04-12", 55_000, "12 апреля — День космонавтики. 55 000 шагов за 6 дней."),
        c(17, "2027_04_banana", "Банановый движ", "2027-04-10", "2027-04-24", 95_000, "С 10 по 24 апреля пройдите 95 000 шагов."),
        c(18, "2027_04_flight", "В полёт!", "2027-04-15", "2027-04-25", 105_000, "Пройти 105 000 шагов до 25 апреля."),
        c(19, "2027_04_may_aromas", "Ароматы майских праздников", "2027-04-28", "2027-05-12", 165_000, "Объединённый вызов: 165 000 шагов с 28 апреля по 12 мая."),
        c(20, "2027_05_radio", "На радиоволне", "2027-05-07", "2027-05-23", 129_000, "7 мая — День радио! Пройдите 129 000 шагов по 23 мая."),
        c(21, "2027_05_childhood", "Как в детстве", "2027-05-08", "2027-05-24", 90_000, "С 8 по 24 мая пройдите 90 000 шагов."),
        c(22, "2027_05_where_summer", "Где там лето?", "2027-05-17", "2027-05-31", 90_000, "90 000 шагов с 17 по 31 мая."),
        c(23, "2027_05_potato", "Картофельный сезон", "2027-05-23", "2027-06-07", 74_000, "Пройдите с 23 мая по 7 июня 74 000 шагов."),
        c(24, "2027_06_picnic", "Все на пикник!", "2027-06-05", "2027-06-20", 80_000, "С 5 по 20 июня пройдите 80 000 шагов."),
        c(25, "2027_06_russia_day", "День России на ногах", "2027-06-07", "2027-06-12", 55_000, "12 июня — День России. 55 000 шагов за 6 дней."),
        c(26, "2027_06_breathe", "Вдох-выдох", "2027-06-15", "2027-06-28", 88_000, "Пройдите 88 000 шагов с 15 по 28 июня."),
        c(27, "2027_06_clouds", "Облачные фантазии", "2027-06-20", "2027-07-07", 99_000, "С 20 июня по 7 июля ходим 99 000 шагов."),
        c(28, "2027_06_summer_started", "Лето началось!", "2027-06-25", "2027-06-30", 50_000, "50 000 шагов за 6 дней в конце июня."),
        c(29, "2027_07_fields", "По полям, по полям!", "2027-07-05", "2027-07-19", 98_000, "98 000 шагов с 5 по 19 июля."),
        c(30, "2027_07_chess", "Сыграем партию?", "2027-07-15", "2027-07-28", 84_000, "К Дню шахмат: 84 000 шагов с 15 по 28 июля."),
        c(31, "2027_07_summer_vibe", "Летний вайб", "2027-07-23", "2027-08-06", 105_000, "Шагайте с 23 июля по 6 августа и пройдите 105 000 шагов."),
        c(32, "2027_07_marathon", "Июльский марафон", "2027-07-01", "2027-07-31", 220_000, "Самый длинный вызов лета: 220 000 шагов за 31 день."),
        c(33, "2027_08_watermelon", "Арбузное время", "2027-08-15", "2027-08-29", 87_000, "Пройдите 87 000 шагов с 15 по 29 августа."),
        c(34, "2027_08_last_summer", "Последний месяц лета", "2027-08-01", "2027-08-31", 210_000, "210 000 шагов за август."),
        c(35, "2027_08_knowledge", "Знание — сила, ходьба — здоровье", "2027-08-25", "2027-08-31", 50_000, "50 000 шагов за последнюю неделю лета."),
        c(36, "2027_09_mighty_path", "Мощный путь", "2027-08-26", "2027-09-04", 100_000, "100 000 шагов за 10 дней, с 26 августа по 4 сентября."),
        c(37, "2027_09_zucchini", "Спасаемся от кабачков", "2027-09-05", "2027-09-19", 95_000, "Пройти 95 000 шагов с 5 по 19 сентября."),
        c(38, "2027_09_umbrellas", "Под зонтиками", "2027-09-17", "2027-09-28", 70_000, "Пройдите 70 000 шагов с 17 по 28 сентября."),
        c(39, "2027_09_tourism_day", "За День туризма", "2027-09-27", "2027-10-10", 91_000, "91 000 шагов с 27 сентября по 10 октября."),
        c(40, "2027_10_leaves", "Октябрьский листопровод", "2027-10-01", "2027-10-15", 100_000, "100 000 шагов за 15 дней золотой осени."),
        c(41, "2027_10_scary_walk", "Страшная ходьба", "2027-10-25", "2027-10-31", 60_000, "60 000 шагов за 7 дней к Хэллоуину."),
        c(42, "2027_11_sprint", "Ноябрьский рывок", "2027-11-01", "2027-11-30", 190_000, "190 000 шагов за 30 дней ноября."),
        c(43, "2027_11_mothers_day", "День матери", "2027-11-20", "2027-11-28", 65_000, "65 000 шагов за 9 дней ко Дню матери."),
        c(44, "2027_11_halloween", "Это Хеллоуин!", "2027-10-30", "2027-11-10", 77_000, "Пройдите 77 000 шагов за 11 дней."),
        c(45, "2027_11_accountants", "Всё сходится", "2027-11-10", "2027-11-23", 99_099, "99 099 шагов за 14 дней к Дню бухгалтера."),
        c(46, "2027_11_infosec", "Максимальная безопасность", "2027-11-30", "2027-12-13", 60_000, "60 000 шагов с 30 ноября по 13 декабря."),
        c(47, "2027_12_tango", "Да будет танго", "2027-12-05", "2027-12-18", 95_000, "С 5 по 18 декабря пройдите 95 000 шагов."),
        c(48, "2027_12_december", "Декабрь '27", "2027-12-01", "2027-12-31", 200_000, "Пройдите 200 000 шагов с 1 по 31 декабря."),
        c(49, "2027_12_gifts", "Хожу за подарками", "2027-12-15", "2027-12-30", 88_000, "Пройдите 88 000 шагов по 30 декабря."),
        c(50, "2027_12_nye_rush", "Новогодняя суета", "2027-12-20", "2027-12-31", 80_000, "Пройдите 80 000 шагов с 20 по 31 декабря.")
    )
}
