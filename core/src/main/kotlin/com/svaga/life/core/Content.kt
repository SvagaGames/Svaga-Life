package com.svaga.life.core

import com.svaga.life.core.Stat.AGI
import com.svaga.life.core.Stat.CHA
import com.svaga.life.core.Stat.CRA
import com.svaga.life.core.Stat.INT
import com.svaga.life.core.Stat.SPI
import com.svaga.life.core.Stat.STR

/** Text in two languages; the app picks by the phone language. */
data class Text2(val ru: String, val en: String) {
    fun get(ru: Boolean) = if (ru) this.ru else en
}

data class Quest(val id: String, val stat: Stat, val xp: Int, val emoji: String, val title: Text2)

data class Template(
    val code: String,
    val emoji: String,
    val stats: List<Stat>,
    val xp: Int,
    val title: Text2,
    val check: Check = Check.MANUAL,
    val target: Int = 0,
)

data class Title(val code: String, val emoji: String, val name: Text2, val how: Text2)

object Content {
    val QUESTS = listOf(
        Quest("pushups", STR, 40, "💪", Text2("Сделай 30 отжиманий за день", "Do 30 push-ups today")),
        Quest("plank", STR, 30, "🧱", Text2("Простой в планке 2 минуты", "Hold a plank for 2 minutes")),
        Quest("stairs", STR, 30, "🪜", Text2("Поднимись пешком на 5 этажей", "Walk up 5 floors")),
        Quest("squats", STR, 40, "🦵", Text2("Сделай 50 приседаний", "Do 50 squats")),
        Quest("walk30", AGI, 40, "🚶", Text2("Прогуляйся 30 минут", "Take a 30-minute walk")),
        Quest("stretch", AGI, 30, "🤸", Text2("10 минут растяжки", "Stretch for 10 minutes")),
        Quest("dance", AGI, 30, "🕺", Text2("Потанцуй под 3 песни", "Dance to 3 songs")),
        Quest("bike", AGI, 50, "🚲", Text2("Прокатись на велосипеде или самокате", "Go for a bike or scooter ride")),
        Quest("read20", INT, 40, "📖", Text2("Прочитай 20 страниц", "Read 20 pages")),
        Quest("learn", INT, 40, "🧠", Text2("Узнай что-то новое и запиши", "Learn something new and write it down")),
        Quest("words", INT, 30, "🔤", Text2("Выучи 10 слов на другом языке", "Learn 10 words in another language")),
        Quest("puzzle", INT, 30, "🧩", Text2("Реши головоломку или задачу", "Solve a puzzle or a problem")),
        Quest("water", SPI, 30, "💧", Text2("Выпей 6 стаканов воды", "Drink 6 glasses of water")),
        Quest("nophone", SPI, 50, "📵", Text2("Час без телефона", "An hour without your phone")),
        Quest("sleep23", SPI, 50, "🌙", Text2("Ляг спать до 23:00", "Go to bed before 11 pm")),
        Quest("breathe", SPI, 30, "🌬️", Text2("5 минут спокойного дыхания", "5 minutes of calm breathing")),
        Quest("call", CHA, 40, "📞", Text2("Позвони тому, кому давно не звонил", "Call someone you haven't called in a while")),
        Quest("thanks", CHA, 30, "💌", Text2("Поблагодари кого-нибудь лично", "Thank someone in person")),
        Quest("help", CHA, 50, "🤝", Text2("Помоги кому-нибудь с делом", "Help someone with something")),
        Quest("meet", CHA, 50, "☕", Text2("Встреться с другом", "Meet a friend")),
        Quest("tidy", CRA, 40, "🧹", Text2("Наведи порядок в одном месте", "Tidy up one place")),
        Quest("create", CRA, 50, "🎨", Text2("Нарисуй, сыграй или напиши что-нибудь", "Draw, play or write something")),
        Quest("cook", CRA, 40, "🍳", Text2("Приготовь что-нибудь сам", "Cook something yourself")),
        Quest("deepwork", CRA, 50, "🛠️", Text2("Час работы над своим проектом", "An hour on your own project")),
    )

    /** The first templates are the short list shown when a hero is created; the rest are in "New ritual". */
    const val STARTER_TEMPLATES = 23

    val TEMPLATES = listOf(
        Template("steps", "👣", listOf(AGI), 30, Text2("10 000 шагов", "10,000 steps"), Check.STEPS, 10_000),
        Template("steps6", "🚶", listOf(AGI), 20, Text2("6 000 шагов", "6,000 steps"), Check.STEPS, 6_000),
        Template("workout", "🏋️", listOf(STR), 30, Text2("Тренировка", "Workout")),
        Template("pushups", "💪", listOf(STR), 20, Text2("20 отжиманий", "20 push-ups")),
        Template("run", "🏃", listOf(AGI, STR), 30, Text2("Пробежка", "Run")),
        Template("stretch", "🤸", listOf(AGI), 15, Text2("Растяжка", "Stretching")),
        Template("read", "📖", listOf(INT), 20, Text2("Чтение 20 страниц", "Read 20 pages")),
        Template("language", "🔤", listOf(INT), 20, Text2("Иностранный язык", "Foreign language")),
        Template("study", "🎓", listOf(INT), 25, Text2("Учёба", "Study")),
        Template("sleep", "🌙", listOf(SPI), 25, Text2("Сон 7+ часов", "Sleep 7+ hours"), Check.SLEEP, 70),
        Template("bed23", "🛏️", listOf(SPI), 20, Text2("Лечь до 23:00", "Bed before 11 pm")),
        Template("water", "💧", listOf(SPI), 10, Text2("Вода", "Water")),
        Template("meditate", "🧘", listOf(SPI), 15, Text2("Медитация", "Meditation")),
        Template("journal", "📔", listOf(SPI, INT), 15, Text2("Дневник", "Journal")),
        Template("family", "📞", listOf(CHA), 20, Text2("Позвонить родным", "Call family")),
        Template("friends", "🫂", listOf(CHA), 20, Text2("Написать другу", "Message a friend")),
        Template("kindness", "🤝", listOf(CHA, SPI), 20, Text2("Доброе дело", "Good deed")),
        Template("focus", "⏱️", listOf(CRA), 30, Text2("Фокус 30 минут", "Focus 30 minutes"), Check.FOCUS, 30),
        Template("project", "🛠️", listOf(CRA, INT), 30, Text2("Свой проект", "Own project")),
        Template("draw", "🎨", listOf(CRA), 20, Text2("Рисование", "Drawing")),
        Template("music", "🎸", listOf(CRA, CHA), 20, Text2("Музыка", "Music")),
        Template("tidy", "🧹", listOf(CRA), 15, Text2("Уборка 15 минут", "Tidy up 15 minutes")),
        Template("cook", "🍳", listOf(CRA), 15, Text2("Готовка", "Cooking")),
        // Strength
        Template("squats", "🦵", listOf(STR), 20, Text2("30 приседаний", "30 squats")),
        Template("plank", "🧱", listOf(STR), 15, Text2("Планка 1 минута", "1-minute plank")),
        Template("pullups", "🧗", listOf(STR), 25, Text2("Подтягивания", "Pull-ups")),
        Template("stairs", "🪜", listOf(STR, AGI), 15, Text2("Лестница вместо лифта", "Stairs, not the lift")),
        Template("gym", "🏋️‍♀️", listOf(STR), 40, Text2("Зал", "Gym")),
        Template("swim", "🏊", listOf(STR, AGI), 35, Text2("Плавание", "Swimming")),
        // Agility
        Template("walk", "🌳", listOf(AGI, SPI), 20, Text2("Прогулка 30 минут", "30-minute walk")),
        Template("bike", "🚲", listOf(AGI), 30, Text2("Велосипед", "Cycling")),
        Template("yoga", "🧘‍♀️", listOf(AGI, SPI), 25, Text2("Йога", "Yoga")),
        Template("dance", "💃", listOf(AGI, CHA), 20, Text2("Танцы", "Dancing")),
        Template("morning_ex", "🌄", listOf(AGI, STR), 15, Text2("Зарядка", "Morning exercises")),
        Template("ski", "⛷️", listOf(AGI), 35, Text2("Лыжи или коньки", "Skiing or skating")),
        // Mind
        Template("course", "💻", listOf(INT), 30, Text2("Онлайн-курс", "Online course")),
        Template("podcast", "🎧", listOf(INT), 15, Text2("Полезный подкаст", "Useful podcast")),
        Template("chess", "♟️", listOf(INT), 20, Text2("Шахматы или задачи", "Chess or puzzles")),
        Template("words10", "🗂️", listOf(INT), 15, Text2("10 новых слов", "10 new words")),
        Template("news_free", "📰", listOf(INT, SPI), 15, Text2("Без ленты новостей", "No news feed")),
        Template("plan_day", "🗒️", listOf(INT, CRA), 10, Text2("План на день", "Plan the day")),
        // Spirit
        Template("no_sugar", "🍬", listOf(SPI), 20, Text2("Без сладкого", "No sweets")),
        Template("veggies", "🥗", listOf(SPI, STR), 15, Text2("Овощи и фрукты", "Fruit and veg")),
        Template("gratitude", "🙏", listOf(SPI, CHA), 10, Text2("3 благодарности", "3 things I'm grateful for")),
        Template("screen_off", "📵", listOf(SPI), 20, Text2("Час без экрана перед сном", "An hour screen-free before bed")),
        Template("breathe", "🌬️", listOf(SPI), 10, Text2("Дыхание 5 минут", "Breathing 5 minutes")),
        Template("early_rise", "🐦", listOf(SPI, CRA), 20, Text2("Ранний подъём", "Early rise")),
        Template("cold_shower", "🚿", listOf(SPI, STR), 15, Text2("Контрастный душ", "Contrast shower")),
        // Charm
        Template("compliment", "🌷", listOf(CHA), 10, Text2("Комплимент", "A compliment")),
        Template("meet_friend", "☕", listOf(CHA), 30, Text2("Встреча с другом", "Meet a friend")),
        Template("family_time", "🏡", listOf(CHA, SPI), 25, Text2("Время с семьёй", "Family time")),
        Template("volunteer", "🤲", listOf(CHA, SPI), 35, Text2("Волонтёрство", "Volunteering")),
        Template("pet_care", "🐕", listOf(CHA, AGI), 15, Text2("Прогулка с питомцем", "Walk the pet")),
        Template("letter", "✉️", listOf(CHA, CRA), 15, Text2("Письмо или открытка", "A letter or postcard")),
        // Mastery
        Template("write", "✍️", listOf(CRA, INT), 25, Text2("Письмо 500 слов", "Write 500 words")),
        Template("code", "⌨️", listOf(CRA, INT), 30, Text2("Программирование", "Coding")),
        Template("photo", "📷", listOf(CRA), 15, Text2("Фото дня", "Photo of the day")),
        Template("craft", "🧶", listOf(CRA), 25, Text2("Рукоделие", "Handicraft")),
        Template("garden", "🪴", listOf(CRA, SPI), 15, Text2("Растения и сад", "Plants and garden")),
        Template("budget", "💰", listOf(CRA, INT), 10, Text2("Учёт расходов", "Track spending")),
        Template("inbox0", "📥", listOf(CRA), 15, Text2("Разобрать дела и почту", "Clear tasks and mail")),
        Template("instrument", "🎹", listOf(CRA, INT), 25, Text2("Инструмент 20 минут", "Instrument 20 minutes")),
    )

    val TITLES = listOf(
        Title("first_step", "🌱", Text2("Первый шаг", "First step"), Text2("Сделай первое дело", "Do your first deed")),
        Title("founder", "❄️", Text2("Основатель", "Founder"), Text2("Создай героя до 1 марта 2027 — в первый сезон", "Create your hero before 1 March 2027, in the first season")),
        Title("first_week", "🐣", Text2("Неделя пройдена", "First week done"), Text2("Пройди все 7 дней новичка", "Finish all 7 newcomer days")),
        Title("ny2027", "🎄", Text2("Встретил 2027", "Welcomed 2027"), Text2("Забери 10 подарков под новогодней ёлкой", "Take 10 gifts from under the New Year tree")),
        Title("archive_friend", "🎮", Text2("Друг Архива", "Friend of the Archive"), Text2("Перенеси 10 пройденных игр из Svaga Archive", "Bring 10 completed games from Svaga Archive")),
        Title("lucky_find", "🪶", Text2("Счастливая находка", "Lucky find"), Text2("Получи 3 особых предмета из событий", "Get 3 special items from events")),
        Title("perfect7", "💎", Text2("Безупречный", "Flawless"), Text2("Проведи 7 идеальных дней", "Have 7 perfect days")),
        Title("lucky", "🍀", Text2("Счастливчик", "Lucky one"), Text2("Нанеси 25 критических ударов", "Land 25 critical hits")),
        Title("winter_keeper", "🎆", Text2("Хранитель огней", "Keeper of Lights"), Text2("Собери 15 снежинок в ивенте «Зимние огни»", "Collect 15 snowflakes in the Winter Lights event")),
        Title("spring_keeper", "🌸", Text2("Вестник весны", "Herald of Spring"), Text2("Собери 15 лепестков в ивенте «Весеннее пробуждение»", "Collect 15 petals in the Spring Awakening event")),
        Title("summer_keeper", "☀️", Text2("Дитя солнца", "Child of the Sun"), Text2("Собери 15 солнечных искр в ивенте «Летнее солнцестояние»", "Collect 15 sun sparks in the Summer Solstice event")),
        Title("autumn_keeper", "🍁", Text2("Хозяин ярмарки", "Master of the Fair"), Text2("Собери 15 кленовых листьев в ивенте «Осенняя ярмарка»", "Collect 15 maple leaves in the Autumn Fair event")),
        Title("awakened", "🌅", Text2("Пробудившийся", "Awakened"), Text2("Пройди Главу 1", "Finish Chapter 1")),
        Title("wanderer", "🌾", Text2("Странник степей", "Steppe Wanderer"), Text2("Пройди Главу 2", "Finish Chapter 2")),
        Title("scholar", "📚", Text2("Звёздный книжник", "Star Scholar"), Text2("Пройди Главу 3", "Finish Chapter 3")),
        Title("silent", "🍄", Text2("Хранитель тишины", "Keeper of Silence"), Text2("Пройди Главу 4", "Finish Chapter 4")),
        Title("fair_soul", "🎪", Text2("Душа ярмарки", "Soul of the Fair"), Text2("Пройди Главу 5", "Finish Chapter 5")),
        Title("fogbreaker", "☀️", Text2("Укротитель Тумана", "Fog Tamer"), Text2("Пройди Главу 6 и всю историю", "Finish Chapter 6 and the whole story")),
        Title("spring_herald", "🔥", Text2("Вестник Ярилы", "Herald of Yarilo"), Text2("Пройди Главу 7 — разбуди Весну", "Finish Chapter 7 and wake Spring")),
        Title("unbending", "🛡️", Text2("Несгибаемый", "Unbending"), Text2("Продержись 30 дней в «Держусь»", "Hold on for 30 days in Holding on")),
        Title("year_hero", "🎆", Text2("Герой года", "Hero of the year"), Text2("Сделай дела в 200 разных днях одного года", "Do deeds on 200 different days of one year")),
        Title("focused", "⏱️", Text2("Сосредоточенный", "Focused"), Text2("10 сессий фокуса", "10 focus sessions")),
        Title("early_bird", "🐦", Text2("Ранняя пташка", "Early bird"), Text2("10 дел до 7 утра", "10 deeds before 7 am")),
        Title("walker", "👣", Text2("Ходок", "Walker"), Text2("100 000 шагов в ритуалах", "100,000 steps in rituals")),
        Title("balanced", "☯️", Text2("Гармония", "Harmony"), Text2("Все 6 характеристик на 5 уровне", "All 6 stats at level 5")),
        Title("hero10", "🛡️", Text2("Герой", "Hero"), Text2("10 уровень героя", "Hero level 10")),
        Title("skilled", "🌳", Text2("Мастер навыков", "Skill master"), Text2("Изучи 10 рангов в дереве навыков", "Learn 10 ranks in the skill tree")),
        Title("eventful", "🎲", Text2("Любимец удачи", "Fortune's favourite"), Text2("Забери награды 30 случайных событий", "Take the rewards of 30 random events")),
        Title("pathfinder", "🧭", Text2("Следопыт", "Pathfinder"), Text2("Найди 10 мест в путешествиях", "Find 10 places while travelling")),
        Title("explorer", "🗺️", Text2("Исследователь шести земель", "Explorer of the Six Lands"), Text2("Найди все 30 мест", "Find all 30 places")),
    )

    /** What Svaga the fox says on the Day screen; picked by date and by how the day goes. */
    val SVAGA_MORNING = listOf(
        Text2("Новый день — новый опыт. С чего начнём?", "A new day, new experience. Where do we start?"),
        Text2("Туман Безделья сегодня жиденький. Самое время!", "The Fog of Idleness is thin today. Perfect time!"),
        Text2("Маленькое дело лучше большого «потом».", "A small deed beats a big \"later\"."),
        Text2("Я заварил чай. Ты берёшь первое задание?", "I made tea. Will you take the first quest?"),
        Text2("Даже герои начинают с первого шага.", "Even heroes start with a first step."),
    )
    val SVAGA_PROGRESS = listOf(
        Text2("Вот это темп! Туман отступает.", "What a pace! The fog is retreating."),
        Text2("Хорошо идёшь. Ещё одно — и будет сундук… шучу, будет опыт.", "Going well. One more and there's a chest… kidding, experience."),
        Text2("Чувствуешь? Это уровень подкрадывается.", "Feel it? That's a level sneaking up."),
    )
    val SVAGA_DONE = listOf(
        Text2("Всё на сегодня! Отдыхай — отдых тоже прокачка.", "All done today! Rest, it levels you up too."),
        Text2("Легенда! Завтра продолжим.", "Legendary! We'll continue tomorrow."),
    )

    /** Hero looks: race codes and palette. */
    val RACES = listOf("fox", "human", "wolf", "cat")
    val COLORS = listOf(0xFFFF8A3D, 0xFF3EE0FF, 0xFFB98BFF, 0xFF3DDC84, 0xFFFF5A6A, 0xFFFFD36A)

    /** Item names: three bases per slot, plus "of <stat>". */
    val ITEM_BASES = mapOf(
        Slot.HEAD to listOf(Text2("Шапка", "Cap"), Text2("Шлем", "Helm"), Text2("Капюшон", "Hood")),
        Slot.BODY to listOf(Text2("Куртка", "Jacket"), Text2("Доспех", "Armor"), Text2("Плащ", "Cloak")),
        Slot.WEAPON to listOf(Text2("Меч", "Sword"), Text2("Посох", "Staff"), Text2("Лук", "Bow")),
        Slot.SHIELD to listOf(Text2("Щит", "Shield"), Text2("Баклер", "Buckler"), Text2("Эгида", "Aegis")),
        Slot.AMULET to listOf(Text2("Амулет", "Amulet"), Text2("Кольцо", "Ring"), Text2("Талисман", "Charm")),
        Slot.PET to listOf(Text2("Ёжик", "Hedgehog"), Text2("Совёнок", "Owlet"), Text2("Лисёнок", "Fox kit")),
    )
    val ITEM_EMOJI = mapOf(Slot.HEAD to "🪖", Slot.BODY to "🥋", Slot.WEAPON to "🗡️", Slot.SHIELD to "🛡️", Slot.AMULET to "📿", Slot.PET to "🦔")
    val STAT_OF = mapOf(
        Stat.STR to Text2("силы", "of Strength"), Stat.AGI to Text2("ловкости", "of Agility"), Stat.INT to Text2("ума", "of Mind"),
        Stat.SPI to Text2("духа", "of Spirit"), Stat.CHA to Text2("обаяния", "of Charm"), Stat.CRA to Text2("мастерства", "of Mastery"),
    )

    /** Item bases from this number on are unique event items with their own names. */
    const val WINTER_SCARF = 100
    const val SPRING_WREATH = 101
    const val SUMMER_AMULET = 102
    const val AUTUMN_CLOAK = 103

    /** Unique items from random events (bases 110 and up). */
    data class EventItem(val base: Int, val slot: Slot, val rarity: Rarity, val stat: Stat, val name: Text2)

    val EVENT_ITEMS = listOf(
        EventItem(110, Slot.AMULET, Rarity.LEGENDARY, Stat.SPI, Text2("Перо Жар-птицы", "Firebird Feather")),
        EventItem(111, Slot.WEAPON, Rarity.EPIC, Stat.STR, Text2("Молот Боруна", "Borun's Hammer")),
        EventItem(112, Slot.AMULET, Rarity.EPIC, Stat.CHA, Text2("Подкова удачи", "Lucky Horseshoe")),
        EventItem(113, Slot.HEAD, Rarity.EPIC, Stat.INT, Text2("Шапка звездочёта", "Stargazer's Cap")),
        EventItem(114, Slot.BODY, Rarity.RARE, Stat.AGI, Text2("Сапоги-скороходы", "Seven-league Boots")),
        EventItem(115, Slot.SHIELD, Rarity.RARE, Stat.CRA, Text2("Щит из бересты", "Birch-bark Shield")),
        EventItem(116, Slot.HEAD, Rarity.LEGENDARY, Stat.AGI, Text2("Венец Ярилы", "Yarilo's Crown")),
        EventItem(117, Slot.HEAD, Rarity.EPIC, Stat.CHA, Text2("Шапка Деда Мороза", "Grandfather Frost's Hat")),
    )

    fun eventItem(base: Int) = EVENT_ITEMS.firstOrNull { it.base == base }

    fun itemName(i: Item, ru: Boolean): String =
        FESTIVALS.firstOrNull { it.itemBase == i.base }?.itemName?.get(ru)
            ?: eventItem(i.base)?.name?.get(ru)
            ?: (ITEM_BASES.getValue(i.slot)[i.base.coerceIn(0, 2)].get(ru) + " " + STAT_OF.getValue(i.stat).get(ru))

    /**
     * Seasonal festivals: each runs every year from the 20th of its first month to the 10th of the next one and turns on
     * and off by the date alone. A festival gives one extra quest a day; rituals give 1 token, its quests 3; 15 tokens
     * bring a legendary item and a title.
     */
    data class Festival(
        val code: String, val startMonth: Int, val emoji: String, val token: String, val name: Text2, val tokens: Text2,
        val quest: Text2, val itemBase: Int, val itemName: Text2, val slot: Slot, val stat: Stat, val title: String, val questPrefix: String,
        val quests: List<Quest>,
    )

    val FESTIVALS: List<Festival> by lazy {
        listOf(
            Festival("winter", 12, "❄️", "❄", Text2("Зимние огни", "Winter Lights"), Text2("снежинок", "snowflakes"),
                Text2("Зимнее задание", "Winter quest"), WINTER_SCARF, Text2("Шарф Зимних огней", "Winter Lights Scarf"),
                Slot.AMULET, Stat.CHA, "winter_keeper", "w_", WINTER_QUESTS),
            Festival("spring", 3, "🌸", "🌸", Text2("Весеннее пробуждение", "Spring Awakening"), Text2("лепестков", "petals"),
                Text2("Весеннее задание", "Spring quest"), SPRING_WREATH, Text2("Венок Весеннего пробуждения", "Spring Awakening Wreath"),
                Slot.HEAD, Stat.AGI, "spring_keeper", "sp_", SPRING_QUESTS),
            Festival("summer", 6, "☀️", "☀", Text2("Летнее солнцестояние", "Summer Solstice"), Text2("солнечных искр", "sun sparks"),
                Text2("Летнее задание", "Summer quest"), SUMMER_AMULET, Text2("Амулет Солнцестояния", "Solstice Amulet"),
                Slot.AMULET, Stat.STR, "summer_keeper", "su_", SUMMER_QUESTS),
            Festival("autumn", 9, "🍁", "🍁", Text2("Осенняя ярмарка", "Autumn Fair"), Text2("кленовых листьев", "maple leaves"),
                Text2("Осеннее задание", "Autumn quest"), AUTUMN_CLOAK, Text2("Плащ Листопада", "Leaf-fall Cloak"),
                Slot.BODY, Stat.INT, "autumn_keeper", "au_", AUTUMN_QUESTS),
        )
    }

    /** "Winter Lights": one extra quest a day from 20 December to 10 January. */
    val WINTER_QUESTS = listOf(
        Quest("w_walk", AGI, 50, "⛄", Text2("Прогуляйся по зимней улице 20 минут", "Take a 20-minute winter walk")),
        Quest("w_card", CHA, 50, "💌", Text2("Поздравь того, с кем давно не говорил", "Greet someone you haven't talked to in a while")),
        Quest("w_tidy", CRA, 50, "🎄", Text2("Наведи порядок в одном углу дома", "Tidy up one corner of your home")),
        Quest("w_plan", INT, 50, "📜", Text2("Запиши три цели на новый год", "Write down three goals for the new year")),
        Quest("w_tea", SPI, 50, "🍵", Text2("Выпей чай без телефона, 10 минут тишины", "Have tea without your phone: 10 quiet minutes")),
        Quest("w_snow", STR, 50, "❄️", Text2("Сделай 40 приседаний или почисти снег", "Do 40 squats or shovel some snow")),
        Quest("w_gift", CHA, 50, "🎁", Text2("Сделай кому-то маленький подарок", "Give someone a small gift")),
        Quest("w_learn", INT, 50, "✨", Text2("Узнай что-то новое о зимних традициях", "Learn something new about winter traditions")),
    )

    val SPRING_QUESTS = listOf(
        Quest("sp_walk", AGI, 50, "🌱", Text2("Пройди 30 минут пешком и найди первые цветы", "Walk for 30 minutes and find the first flowers")),
        Quest("sp_clean", CRA, 50, "🧹", Text2("Весенняя уборка: разбери один шкаф или полку", "Spring cleaning: sort out one wardrobe or shelf")),
        Quest("sp_plant", CRA, 50, "🪴", Text2("Посади что-нибудь или пересади растение", "Plant something or repot a plant")),
        Quest("sp_run", STR, 50, "🏃", Text2("Пробежка или 15 минут зарядки на свежем воздухе", "A run or 15 minutes of exercise outdoors")),
        Quest("sp_learn", INT, 50, "📖", Text2("Начни новую книгу или курс", "Start a new book or course")),
        Quest("sp_call", CHA, 50, "📞", Text2("Позвони родным просто так", "Call your family just because")),
        Quest("sp_air", SPI, 50, "🌤️", Text2("10 минут у открытого окна без телефона", "10 minutes by an open window without your phone")),
        Quest("sp_bike", AGI, 50, "🚲", Text2("Достань велосипед или ролики — первый выезд", "Get the bike or skates out — the first ride")),
    )

    val SUMMER_QUESTS = listOf(
        Quest("su_swim", STR, 50, "🏊", Text2("Поплавай или сделай 50 приседаний", "Go for a swim or do 50 squats")),
        Quest("su_sunrise", SPI, 50, "🌅", Text2("Встреть рассвет или закат", "Watch a sunrise or a sunset")),
        Quest("su_hike", AGI, 50, "🥾", Text2("Прогулка на природе — 5000 шагов", "A walk in nature — 5,000 steps")),
        Quest("su_fruit", SPI, 50, "🍓", Text2("Съешь ягоды или фрукты вместо сладкого", "Eat berries or fruit instead of sweets")),
        Quest("su_picnic", CHA, 50, "🧺", Text2("Позови друзей на пикник или прогулку", "Invite friends for a picnic or a walk")),
        Quest("su_photo", CRA, 50, "📷", Text2("Сделай три летних фото", "Take three summer photos")),
        Quest("su_read", INT, 50, "📚", Text2("Почитай 30 минут на свежем воздухе", "Read for 30 minutes outdoors")),
        Quest("su_water", STR, 50, "💧", Text2("Выпей 2 литра воды за день", "Drink 2 litres of water today")),
    )

    val AUTUMN_QUESTS = listOf(
        Quest("au_leaves", AGI, 50, "🍂", Text2("Прогулка по осеннему парку 20 минут", "A 20-minute walk in an autumn park")),
        Quest("au_learn", INT, 50, "🎓", Text2("Час учёбы: курс, язык или новая тема", "An hour of study: a course, a language or a new topic")),
        Quest("au_harvest", CRA, 50, "🥧", Text2("Приготовь блюдо из сезонных продуктов", "Cook a dish from seasonal produce")),
        Quest("au_plan", INT, 50, "🗂️", Text2("Разбери дела и составь план на месяц", "Sort your tasks and plan the month")),
        Quest("au_tea", SPI, 50, "☕", Text2("Тёплый напиток и 15 минут тишины", "A warm drink and 15 minutes of quiet")),
        Quest("au_help", CHA, 50, "🤝", Text2("Помоги кому-нибудь с делом", "Help someone with a task")),
        Quest("au_gym", STR, 50, "🏋️", Text2("Силовая тренировка 20 минут", "A 20-minute strength workout")),
        Quest("au_craft", CRA, 50, "🧶", Text2("Смастери или почини что-нибудь своими руками", "Make or fix something with your hands")),
    )

    /** Ready-made bosses: big goals with a picture. */
    data class BossTemplate(val code: String, val emoji: String, val stat: Stat?, val hp: Int, val title: Text2)

    val BOSSES = listOf(
        BossTemplate("troll", "🧌", Stat.STR, 1500, Text2("Каменный тролль Лени: месяц тренировок", "Stone Troll of Sloth: a month of workouts")),
        BossTemplate("whirl", "🌪️", Stat.AGI, 2000, Text2("Вихрь-Сидень: 300 000 шагов", "The Couch Whirl: 300,000 steps")),
        BossTemplate("sphinx", "🦁", Stat.INT, 1500, Text2("Сфинкс Отвлечения: прочитать книгу", "Sphinx of Distraction: read a book")),
        BossTemplate("shadow", "🌑", Stat.SPI, 1000, Text2("Тень Бессонницы: режим сна", "Shadow of Insomnia: a sleep routine")),
        BossTemplate("gargoyle", "🗿", Stat.CHA, 800, Text2("Горгулья Одиночества: чаще видеться с друзьями", "Gargoyle of Loneliness: see friends more")),
        BossTemplate("dragon", "🐉", Stat.CRA, 5000, Text2("Дракон Прокрастинации: закончить проект", "Dragon of Procrastination: finish a project")),
    )
}
