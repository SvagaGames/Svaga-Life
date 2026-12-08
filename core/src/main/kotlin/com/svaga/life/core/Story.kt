package com.svaga.life.core

import java.time.LocalDate

/**
 * The story of Svaga Life: the Fog of Idleness, six lands and their keepers.
 * Scenes are short dialogues; each plays once when its moment comes and stays in the Book of Stories.
 * "{name}" is replaced with the hero's name.
 */
enum class Speaker(val code: String, val emoji: String, val title: Text2) {
    SVAGA("svaga", "🦊", Text2("Свага", "Svaga")),
    HERO("hero", "⭐", Text2("{name}", "{name}")),
    FOG("fog", "🌫️", Text2("Шёпот Тумана", "Whisper of the Fog")),
    BORUN("borun", "⚒️", Text2("Кузнец Борун", "Borun the Smith")),
    AILA("aila", "🌾", Text2("Пастушка Айла", "Aila the Herder")),
    SOVEN("soven", "🦉", Text2("Совень, хранитель книг", "Soven, Keeper of Books")),
    MOH("moh", "🍄", Text2("Старый Мох", "Old Moss")),
    MIRA("mira", "🎪", Text2("Мира-зазывала", "Mira the Barker")),
    ISKRA("iskra", "⚙️", Text2("Механик Искра", "Iskra the Mechanic")),
    DRAGON("dragon", "🐉", Text2("Дракон Прокрастинации", "Dragon of Procrastination")),
    YAGA("yaga", "🧹", Text2("Баба-Яга", "Baba Yaga")),
    LESHY("leshy", "🌲", Text2("Леший", "The Leshy")),
    FIREBIRD("firebird", "🪶", Text2("Жар-птица", "The Firebird")),
    MARENA("marena", "🥶", Text2("Марена-Зима", "Marena the Winter")),
    YARILO("yarilo", "🌞", Text2("Ярило", "Yarilo")),
}

data class Line(val who: Speaker, val text: Text2)

data class Scene(val code: String, val title: Text2, val land: Int, val lines: List<Line>, val trigger: (GameState, LocalDate) -> Boolean)

private fun l(who: Speaker, ru: String, en: String) = Line(who, Text2(ru, en))

object Story {
    private val S = Speaker.SVAGA
    private val H = Speaker.HERO
    private val F = Speaker.FOG

    private fun lvl(s: GameState) = Rules.heroLevel(s).level
    private fun ch(n: Int) = { s: GameState, _: LocalDate -> "chapter$n" in s.granted }

    /** In story order; when several are due, the first one plays first. */
    val SCENES: List<Scene> = listOf(
        Scene("prologue", Text2("Пролог. Туман", "Prologue. The Fog"), 0, listOf(
            l(S, "Ой! Ты меня видишь? Значит, Туман ещё не добрался до тебя. Я Свага, лисёнок-проводник.", "Oh! You can see me? Then the Fog hasn't got you yet. I'm Svaga, a fox guide."),
            l(S, "Раньше шесть земель гудели от дел. Кузницы звенели, по степям бегали, в библиотеке спорили до утра.", "The six lands used to hum with deeds. Forges rang, people ran across the steppes, the library argued till dawn."),
            l(F, "…зачем стараться… завтра… потом… можно и полежать…", "…why bother… tomorrow… later… let's just lie down…"),
            l(S, "Слышишь? Это Шёпот Тумана Безделья. Каждое «потом» делает его гуще. Земли уснули одна за другой.", "Hear that? The Whisper of the Fog of Idleness. Every \"later\" makes it thicker. The lands fell asleep one by one."),
            l(S, "Но у Тумана есть слабость: настоящие дела. Самые маленькие. Стакан воды, десять минут книги, прогулка.", "But the Fog has a weakness: real deeds. The smallest ones. A glass of water, ten minutes of reading, a walk."),
            l(H, "И что, я смогу его разогнать?", "And I can drive it away?"),
            l(S, "Ты уже начал, {name}: ты здесь. Пойдём к Кузничным горам, там живёт мой старый друг. Только сначала — одно дело. Любое.", "You already have, {name}: you're here. Let's go to the Forge Mountains, an old friend of mine lives there. But first — one deed. Any one."),
        )) { s, _ -> s.hero != null },

        Scene("first_deed", Text2("Первая искра", "The first spark"), 1, listOf(
            l(S, "Видел?! Туман на краю дороги дрогнул и отполз!", "Did you see?! The Fog at the roadside flinched and crawled away!"),
            l(S, "Вот так это и работает. Не подвиг, а дело. Сегодня одно, завтра ещё одно.", "That's how it works. Not a feat — a deed. One today, another tomorrow."),
            l(F, "…одно дело — ерунда… ничего не изменится…", "…one deed is nothing… nothing will change…"),
            l(S, "Не слушай. Туман всегда говорит, что мелочи не считаются. Потому что именно они его и разгоняют.", "Don't listen. The Fog always says small things don't count. Because they're exactly what drives it off."),
        )) { s, _ -> s.events.any { it.ritualId != null || it.questId != null } },

        Scene("first_crit", Text2("Удар с огоньком", "A blow with a spark"), 1, listOf(
            l(S, "Ого, вот это удар! Иногда дело выходит с таким огоньком, что считается за два.", "Whoa, what a hit! Sometimes a deed comes out with such a spark that it counts twice."),
            l(S, "Никто не знает, когда это случится. Поэтому старый Борун говорит: «Бей каждый раз, как в последний».", "Nobody knows when it'll happen. That's why old Borun says: \"Strike every time like it's the last.\""),
        )) { s, _ -> s.events.any { it.crit } },

        Scene("ch1_end", Text2("Глава 1. Огонь в горне", "Chapter 1. Fire in the forge"), 1, listOf(
            l(Speaker.BORUN, "Кха-кха… Кто раздул мой горн? Я спал так долго, что борода приросла к наковальне!", "Cough… Who fanned my forge? I slept so long my beard grew into the anvil!"),
            l(S, "Борун! Это {name}. Мы прогнали Каменного тролля Лени!", "Borun! This is {name}. We chased off the Stone Troll of Sloth!"),
            l(Speaker.BORUN, "Тролля? Его не мечом гонят, а привычкой. Каждое утро — один удар молота, и камень трескается.", "The troll? You don't chase him with a sword but with a habit. One hammer blow each morning and the stone cracks."),
            l(Speaker.BORUN, "Сила, {name}, это не «много сразу». Это «понемногу, но всегда». Запомни, пригодится в степях.", "Strength, {name}, isn't \"a lot at once\". It's \"a little, but always\". Remember that, it'll help in the steppes."),
            l(S, "В степях? Там же Вихрь-Сидень! Он закручивает всех в диван и не отпускает.", "The steppes? That's where the Couch Whirl lives! It spins everyone into a couch and won't let go."),
            l(Speaker.BORUN, "Значит, надо идти. Ногами. Держи, на дорогу — и не забывай про горн.", "Then you'd better walk. On your feet. Here's something for the road — and don't forget the forge."),
        ), ch(1)),

        Scene("ch2_intro", Text2("Глава 2. Ветер перемен", "Chapter 2. Wind of change"), 2, listOf(
            l(S, "Ветреные степи… Раньше тут ветер пел, а теперь трава лежит, будто её придавило одеялом.", "The Windy Steppes… The wind used to sing here, now the grass lies flat as if under a blanket."),
            l(Speaker.AILA, "Тсс! Не разбудите Вихрь. Он кружит над степью и всех, кто остановится, усаживает навсегда.", "Shh! Don't wake the Whirl. It circles the steppe and seats anyone who stops — forever."),
            l(Speaker.AILA, "Я Айла. Мои кони разучились бегать. Стоят и смотрят в одну точку, как в экран.", "I'm Aila. My horses forgot how to run. They just stand staring at one spot, like at a screen."),
            l(S, "Как же его победить?", "How do we beat it?"),
            l(Speaker.AILA, "Двигаться. Шаг за шагом, день за днём. Вихрь не любит тех, кто не сдаётся три дня подряд.", "Keep moving. Step by step, day by day. The Whirl hates those who don't give up three days in a row."),
        ), ch(1)),

        Scene("level5", Text2("Развилка путей", "The fork in the road"), 0, listOf(
            l(S, "{name}, смотри: у тебя появилась своя походка. Герои на пятом уровне выбирают путь.", "{name}, look: you've got your own stride now. At level five heroes choose a path."),
            l(S, "Воин, Мудрец, Мастер, Бард, Странник, Хранитель… Это не клетка, а попутный ветер для двух сторон жизни.", "Warrior, Sage, Master, Bard, Wanderer, Keeper… It's not a cage — it's a tailwind for two sides of life."),
            l(S, "Загляни во вкладку «Герой». А поменять путь можно раз в сезон — Туман не любит, когда мы растём, но не запрещает меняться.", "Check the Hero tab. You can change your path once a season — the Fog hates growth, but it can't stop change."),
        )) { s, _ -> lvl(s) >= 5 },

        Scene("whisper1", Text2("Шёпот в ночи", "A whisper at night"), 0, listOf(
            l(F, "…ты устал, {name}… все эти ритуалы… никто же не смотрит… можно пропустить…", "…you're tired, {name}… all these rituals… nobody's watching… you could skip…"),
            l(S, "Он снова шепчет? Знаешь, в чём его хитрость? Он прав наполовину.", "Is it whispering again? You know its trick? It's half right."),
            l(S, "Пропустить можно. Для этого у тебя есть щиты отдыха — два в месяц на каждый ритуал. Отдых — не поражение.", "You can skip. That's what your rest shields are for — two a month per ritual. Rest isn't defeat."),
            l(S, "Поражение — это когда «пропущу» превращается в «брошу». Вот тут мы Туману не уступим.", "Defeat is when \"I'll skip\" turns into \"I'll quit\". That's where we don't give the Fog an inch."),
        )) { s, _ -> lvl(s) >= 7 },

        Scene("first_boss", Text2("Первый поверженный", "The first one down"), 2, listOf(
            l(S, "Он рухнул! Твоя большая цель стала маленькой кучкой тумана, а потом — ничем!", "It fell! Your big goal became a small heap of fog, and then — nothing!"),
            l(Speaker.AILA, "Слышишь? Кони заржали! Каждый поверженный босс возвращает степи немного ветра.", "Hear that? The horses neighed! Every boss you beat brings a bit of wind back to the steppe."),
            l(S, "Большие цели страшные, пока они целиком. По кусочку — бьются.", "Big goals are scary while they're whole. Piece by piece, they fall."),
        )) { s, _ -> s.bosses.any { it.defeatedAt != null } },

        Scene("first_perfect", Text2("Идеальный день", "A perfect day"), 0, listOf(
            l(S, "{name}… Сегодня ни одного «потом». Ни одного! Смотри на небо.", "{name}… Not a single \"later\" today. Not one! Look at the sky."),
            l(S, "Туман над тобой разошёлся до самых звёзд. Такие дни в старых книгах называли «днями без тени».", "The Fog above you parted all the way to the stars. Old books called these \"days without a shadow\"."),
            l(F, "…повезло… завтра не выйдет…", "…lucky… won't happen tomorrow…"),
            l(S, "Пусть не выйдет. Не обязано. Один такой день уже навсегда твой.", "Maybe it won't. It doesn't have to. One day like this is already yours forever."),
        )) { s, _ -> Rules.perfectDays(s) >= 1 },

        Scene("streak7", Text2("Семь рассветов", "Seven sunrises"), 0, listOf(
            l(S, "Семь дней подряд! Знаешь, что происходит на седьмой день? Дело перестаёт быть делом и становится тобой.", "Seven days in a row! Know what happens on day seven? A deed stops being a deed and becomes you."),
            l(Speaker.BORUN, "Хе! Слышу отсюда, как звенит. Это привычка куётся, {name}. Не остужай.", "Heh! I can hear it ringing from here. That's a habit being forged, {name}. Don't let it cool."),
        )) { s, _ -> Rules.longestStreak(s) >= 7 },

        Scene("ch2_end", Text2("Глава 2. Степь задышала", "Chapter 2. The steppe breathes"), 2, listOf(
            l(Speaker.AILA, "Ветер! Настоящий ветер! Вихрь-Сидень рассыпался, как пыль с ковра!", "Wind! Real wind! The Couch Whirl crumbled like dust off a rug!"),
            l(Speaker.AILA, "Кони понеслись к горизонту. Знаешь, куда? К Звёздной библиотеке. Там последний раз видели Совеня.", "The horses ran for the horizon. You know where? To the Star Library. That's where Soven was last seen."),
            l(S, "Совень — самый умный филин на свете. Если он уснул, значит, Туман добрался до мыслей.", "Soven is the wisest owl in the world. If he's asleep, the Fog has reached thoughts themselves."),
            l(Speaker.AILA, "Тогда бегите. И помни, {name}: быстрые ноги — хорошо, а быстрая голова — ещё лучше.", "Then run. And remember, {name}: quick feet are good, a quick mind is better."),
        ), ch(2)),

        Scene("ch3_intro", Text2("Глава 3. Свет знаний", "Chapter 3. Light of knowledge"), 3, listOf(
            l(S, "Звёздная библиотека… Тут было светло даже ночью. Каждая прочитанная страница зажигала звезду под куполом.", "The Star Library… It was bright here even at night. Every page read lit a star under the dome."),
            l(Speaker.SOVEN, "Угу… Кто… кто посмел открыть книгу? Я пытался читать уже тысячу лет, но каждый раз…", "Hoo… Who… who dared open a book? I've been trying to read for a thousand years, but every time…"),
            l(Speaker.SOVEN, "…прилетает Сфинкс Отвлечения и загадывает загадку: «А что там нового?» И я иду смотреть. И забываю, что читал.", "…the Sphinx of Distraction flies in and asks a riddle: \"What's new out there?\" And I go look. And forget what I was reading."),
            l(S, "Знакомо… Как с ним справиться?", "Sounds familiar… How do we deal with it?"),
            l(Speaker.SOVEN, "Таймер, юный герой. Двадцать пять минут, когда ты принадлежишь одной мысли. Сфинкс не выносит тишины.", "A timer, young hero. Twenty-five minutes when you belong to a single thought. The Sphinx can't stand silence."),
        ), ch(2)),

        Scene("level10", Text2("Десятая ступень", "The tenth step"), 0, listOf(
            l(S, "Десятый уровень! Помнишь, как ты в первый день боялся, что одно дело ничего не изменит?", "Level ten! Remember on the first day you were afraid one deed wouldn't change anything?"),
            l(S, "Сотни дел спустя. Сходи на карту — там, где ты прошёл, туман стал прозрачным, как утренняя дымка.", "Hundreds of deeds later. Check the map — where you've walked the fog is thin as morning mist."),
            l(F, "…ты всё равно не дойдёшь до конца…", "…you'll never reach the end anyway…"),
            l(S, "Он всегда говорит это громче, когда боится.", "It always says that louder when it's scared."),
        )) { s, _ -> lvl(s) >= 10 },

        Scene("ch3_end", Text2("Глава 3. Купол звёзд", "Chapter 3. The dome of stars"), 3, listOf(
            l(Speaker.SOVEN, "Угу-у! Сфинкс загадал мне свою загадку, а я… не стал смотреть! И он лопнул, как мыльный пузырь!", "Hoo-oo! The Sphinx asked its riddle, and I… didn't look! And it popped like a soap bubble!"),
            l(Speaker.SOVEN, "Под куполом снова звёзды. Каждая — твоя фокус-сессия, {name}. Видишь вон ту, яркую?", "There are stars under the dome again. Each is one of your focus sessions, {name}. See that bright one?"),
            l(Speaker.SOVEN, "А теперь важное. Я нашёл в старой книге, откуда взялся Туман. Он рождается в Мастерских Туле — из невыполненного.", "Now the important part. I found in an old book where the Fog comes from. It's born in the Workshops of Thule — from the undone."),
            l(Speaker.SOVEN, "Но путь туда лежит через Тихую рощу и Ярмарочный город. Сначала — роща. Там живёт Мох. Он поймёт тебя без слов.", "But the road goes through the Quiet Grove and Fair Town. The grove first. Moss lives there. He'll understand you without words."),
        ), ch(3)),

        Scene("ch4_intro", Text2("Глава 4. Тишина", "Chapter 4. Silence"), 4, listOf(
            l(S, "Тихая роща… Тут не туман, а какая-то серая тревога. Деревья не спят — они не могут уснуть.", "The Quiet Grove… It isn't fog here but a grey worry. The trees aren't asleep — they can't fall asleep."),
            l(Speaker.MOH, "Ш-ш-ш. Я Мох. Мне триста лет, и последние сто я не сплю. Тень Бессонницы сидит в каждом дупле.", "Shh-shh. I'm Moss. I'm three hundred years old, and I haven't slept for the last hundred. The Shadow of Insomnia sits in every hollow."),
            l(Speaker.MOH, "Знаешь, герой, почему Туман так силён? Он кормится усталостью. Кто не отдыхает, тот потом лежит без сил — и говорит «потом».", "Do you know, hero, why the Fog is so strong? It feeds on tiredness. Whoever doesn't rest lies drained later — and says \"later\"."),
            l(H, "То есть, чтобы победить Туман, надо… отдыхать?", "So to beat the Fog I have to… rest?"),
            l(Speaker.MOH, "Надо спать, дышать и не гнать. Дух крепнет в тишине. Пойдём, я покажу тебе, как растёт мох: медленно, но навсегда.", "You have to sleep, breathe and not rush. Spirit grows in silence. Come, I'll show you how moss grows: slowly, but forever."),
        ), ch(3)),

        Scene("whisper2", Text2("Голос из глубины", "A voice from the deep"), 0, listOf(
            l(F, "…{name}… ты думаешь, я враг?… я просто хочу, чтобы ты отдохнул…", "…{name}… you think I'm the enemy?… I just want you to rest…"),
            l(F, "…они все заставляли меня работать… работать… а потом я стал туманом…", "…they all made me work… work… and then I became fog…"),
            l(S, "Странно. Раньше он только пугал. А сейчас… будто жалуется.", "Strange. It used to only scare. Now it's… almost complaining."),
            l(Speaker.MOH, "Туман тоже когда-то был чьей-то усталостью, лисёнок. Слушай внимательно — ответ где-то здесь.", "The Fog was once someone's tiredness too, little fox. Listen carefully — the answer is in there somewhere."),
        )) { s, _ -> lvl(s) >= 12 && "chapter3" in s.granted },

        Scene("ch4_end", Text2("Глава 4. Первый сон", "Chapter 4. The first sleep"), 4, listOf(
            l(Speaker.MOH, "Хр-р… Ой. Я… я уснул? Впервые за сто лет! Тень ушла, как только ты перестал её бояться.", "Zzz… Oh. I… fell asleep? For the first time in a hundred years! The Shadow left the moment you stopped fearing it."),
            l(Speaker.MOH, "Роща шумит. Слышишь? Это не ветер — это деревья храпят. Самый мирный звук на свете.", "The grove is rustling. Hear it? That's not wind — it's the trees snoring. The most peaceful sound in the world."),
            l(Speaker.MOH, "Дальше — Ярмарочный город. Там Горгулья Одиночества. Она шепчет каждому: «Никому ты не нужен, сиди дома».", "Next is Fair Town. The Gargoyle of Loneliness is there. It whispers to everyone: \"Nobody needs you, stay home\"."),
            l(S, "Против неё один в поле не воин… Нам понадобятся друзья.", "Against her you can't go alone… We'll need friends."),
        ), ch(4)),

        Scene("ch5_intro", Text2("Глава 5. Ярмарка", "Chapter 5. The fair"), 5, listOf(
            l(S, "Ярмарочный город! Карусели стоят, флажки обвисли, а люди… сидят по домам и смотрят в окна.", "Fair Town! The carousels stand still, the flags droop, and the people… sit at home staring out of windows."),
            l(Speaker.MIRA, "Па-а-адходи, не стесняйся! …Ох. Ты правда подошёл? Я кричу это уже год, и никто не выходит.", "Step right up, don't be shy! …Oh. You actually came? I've been shouting that for a year and nobody comes out."),
            l(Speaker.MIRA, "Я Мира. Горгулья сидит на ратуше и шепчет: «Позвонишь — помешаешь. Напишешь — не ответят».", "I'm Mira. The Gargoyle sits on the town hall whispering: \"Call and you'll bother them. Write and they won't reply\"."),
            l(Speaker.MIRA, "А на деле всем так же одиноко. Кому-то просто надо постучать первым. Постучишь, {name}?", "But really everyone's just as lonely. Someone just has to knock first. Will you knock, {name}?"),
        ), ch(4)),

        Scene("first_party", Text2("Своя компания", "A party of your own"), 5, listOf(
            l(Speaker.MIRA, "Ты привёл друзей! Смотри, Горгулья заёрзала. Ей ничего не страшно так, как компании.", "You brought friends! Look, the Gargoyle is squirming. Nothing scares her like a crowd."),
            l(S, "Когда бьёшь вместе, каждый удар считается за всех. Даже в плохой день кто-то держит щит.", "When you fight together, every blow counts for everyone. Even on a bad day someone holds the shield."),
        )) { s, _ -> s.granted.any { it.startsWith("party:") } },

        Scene("ch5_end", Text2("Глава 5. Огни ярмарки", "Chapter 5. Fair lights"), 5, listOf(
            l(Speaker.MIRA, "Карусель! Она крутится! Горгулья сорвалась с ратуши и улетела, крича «так нечестно, вас много»!", "The carousel! It's spinning! The Gargoyle tore off the town hall and flew away screaming \"not fair, there are too many of you\"!"),
            l(Speaker.MIRA, "Держи, {name}, — билет на любую карусель. Пожизненный. И приходи с друзьями, слышишь?", "Here, {name} — a ticket to any carousel. For life. And come with friends, you hear?"),
            l(S, "Осталась последняя земля. Мастерские Туле. Сердце Тумана.", "One land left. The Workshops of Thule. The heart of the Fog."),
            l(F, "…приходи… я жду… я всегда жду… я — всё, что ты отложил…", "…come… I'm waiting… I'm always waiting… I am everything you put off…"),
        ), ch(5)),

        Scene("ch6_intro", Text2("Глава 6. Мастерские Туле", "Chapter 6. The Workshops of Thule"), 6, listOf(
            l(S, "Мастерские… Здесь всё недоделано. Полкареты, треть корабля, часы без стрелок. Горы незаконченного.", "The Workshops… Everything here is half-done. Half a carriage, a third of a ship, clocks without hands. Mountains of the unfinished."),
            l(Speaker.ISKRA, "Стой! Не трогай чертежи! Каждый из них Дракон уже съел наполовину.", "Stop! Don't touch the blueprints! The Dragon's already eaten half of each one."),
            l(Speaker.ISKRA, "Я Искра, последний механик. Дракон Прокрастинации спит на куче «начну с понедельника». Чем больше куча — тем он больше.", "I'm Iskra, the last mechanic. The Dragon of Procrastination sleeps on a pile of \"I'll start on Monday\". The bigger the pile, the bigger he gets."),
            l(H, "Как его победить?", "How do I beat him?"),
            l(Speaker.ISKRA, "Доделывать. Не начинать новое — а заканчивать начатое. Каждая законченная вещь — минус чешуйка.", "Finish things. Not start new ones — finish what's begun. Every finished thing is one scale off."),
        ), ch(5)),

        Scene("level20", Text2("Двадцать уровней пути", "Twenty levels of the road"), 0, listOf(
            l(S, "Двадцатый! Я помню, как ты не знал, что такое ритуал. А теперь Борун присылает тебе привет из гор, а Айла — из степей.", "Twenty! I remember when you didn't know what a ritual was. Now Borun sends greetings from the mountains, and Aila from the steppes."),
            l(S, "Мне иногда кажется, что ты прокачиваешь не героя. Героя прокачивают для вида. Ты прокачиваешь себя.", "Sometimes I think you're not levelling a hero. Heroes are for show. You're levelling yourself."),
        )) { s, _ -> lvl(s) >= 20 },

        Scene("ch6_end", Text2("Глава 6. Сердце Тумана", "Chapter 6. The heart of the Fog"), 6, listOf(
            l(Speaker.DRAGON, "КТО… доделал мой понедельник?! Кто закончил мою кучу?! Мне нечем дышать!", "WHO… finished my Monday?! Who completed my pile?! I can't breathe!"),
            l(H, "Я. Не за один день. По одному делу.", "Me. Not in one day. One deed at a time."),
            l(Speaker.DRAGON, "Тогда… тогда бей. Я — всё, что ты отложил. Без меня ты станешь лучше.", "Then… then strike. I'm everything you put off. Without me you'll be better."),
            l(F, "…нет… подожди… {name}…", "…no… wait… {name}…"),
            l(S, "Стой, {name}! Слышишь? Это не Дракон говорит. Это Туман. Он внутри Дракона… и он плачет.", "Wait, {name}! Hear that? That's not the Dragon. It's the Fog. It's inside the Dragon… and it's crying."),
            l(F, "…я был отдыхом… меня никто не брал… все работали и работали… а потом падали… и называли меня ленью…", "…I was rest… nobody took me… everyone worked and worked… then collapsed… and called me idleness…"),
            l(Speaker.MOH, "Вот и ответ, лисёнок. Туман — это отдых, который никто не взял вовремя. Он прокис и стал «потом».", "There's the answer, little fox. The Fog is rest nobody took in time. It went sour and became \"later\"."),
        ), ch(6)),

        Scene("epilogue", Text2("Эпилог. Маленькое облачко", "Epilogue. A little cloud"), 6, listOf(
            l(H, "Я не буду тебя уничтожать. Пойдёшь со мной? Будешь моим отдыхом. Настоящим. По расписанию.", "I won't destroy you. Will you come with me? Be my rest. Real rest. On schedule."),
            l(F, "…правда?… можно?…", "…really?… may I?…"),
            l(S, "Смотри! Туман сжимается… сжимается… и становится облачком. Маленьким, тёплым облачком!", "Look! The Fog is shrinking… shrinking… and becoming a cloud. A little, warm cloud!"),
            l(Speaker.ISKRA, "А Дракон… это же просто ящерка! Пошла доделывать часы. Ха, у них снова есть стрелки!", "And the Dragon… it's just a little lizard! Off to finish the clocks. Ha, they've got hands again!"),
            l(Speaker.BORUN, "Горн горит. Степь скачет. Звёзды светят. Роща храпит. Карусели крутятся. Мастерские стучат. Хорошая работа, герой.", "The forge burns. The steppe gallops. The stars shine. The grove snores. The carousels spin. The workshops clatter. Good work, hero."),
            l(S, "Шесть земель свободны, {name}. Но знаешь что? Туман будет возвращаться — каждый раз, когда забудешь отдохнуть или решишь «потом».", "Six lands are free, {name}. But you know what? The Fog will come back — every time you forget to rest or decide \"later\"."),
            l(S, "И каждый раз ты будешь знать, что делать. Одно дело. Потом ещё одно. А я буду рядом. Всегда.", "And every time you'll know what to do. One deed. Then another. And I'll be right here. Always."),
            l(S, "…Хм. А это что там, за краем карты? Огонёк? Ладно. Это история на потом. На хорошее «потом».", "…Hm. What's that beyond the edge of the map? A light? Never mind. That's a story for later. A good kind of \"later\"."),
        )) { s, _ -> "chapter6" in s.granted },

        Scene("ch7_tease", Text2("Огонёк за краем карты", "A light beyond the map"), 7, listOf(
            l(S, "{name}, помнишь огонёк за краем карты? Я сбегал посмотреть. Это перо! Горячее, как уголёк.", "{name}, remember the light beyond the map? I ran to look. It's a feather! Hot as an ember."),
            l(Speaker.MOH, "Перо Жар-птицы. Она живёт в Тридевятом царстве. Но туда не пройти, пока лежит снег: дорогу сторожит Марена-Зима.", "A Firebird feather. She lives in the Thrice-Nine Kingdom. But you can't get there while the snow lies: Marena the Winter guards the road."),
            l(S, "Значит, ждём весны. Двадцатого марта, на Весеннее пробуждение, пойдём. А пока — копи силы!", "Then we wait for spring. On the twentieth of March, at Spring Awakening, we go. Until then — gather your strength!"),
        )) { s, d -> "chapter6" in s.granted && d.isBefore(Rules.CHAPTER7_OPENS) },

        Scene("ch7_intro", Text2("Глава 7. Тридевятое царство", "Chapter 7. The Thrice-Nine Kingdom"), 7, listOf(
            l(S, "Снег осел, ручьи звенят! Сегодня Весеннее пробуждение, {name}. Дорога за край карты открыта!", "The snow is sinking, the streams are ringing! It's Spring Awakening, {name}. The road beyond the map is open!"),
            l(Speaker.LESHY, "Стой, кто идёт по моему лесу? Ау-у… Тропинки тут путаются у тех, кто ходит без дела.", "Halt, who walks in my forest? Ah-oo… Paths get tangled here for those who walk without purpose."),
            l(H, "Я ищу Жар-птицу. Её перо прилетело к нам.", "I'm looking for the Firebird. Her feather flew to us."),
            l(Speaker.LESHY, "Хе. Жар-птица в плену у Марены. Зима не хочет уходить и держит Ярило-солнце в ледяной клетке.", "Heh. The Firebird is Marena's prisoner. Winter doesn't want to leave and keeps Yarilo the sun in an icy cage."),
            l(Speaker.LESHY, "Иди к избушке на курьих ножках. Только не спорь с хозяйкой — она добрая, хоть и ворчит.", "Go to the hut on chicken legs. Just don't argue with its mistress — she's kind, though she grumbles."),
        )) { s, d -> Rules.chapterOpen(7, s, d) },

        Scene("ch7_yaga", Text2("Избушка на курьих ножках", "The hut on chicken legs"), 7, listOf(
            l(Speaker.YAGA, "Фу-фу, человечьим духом пахнет… Да не пугайся, я просто так говорю. Чаю будешь?", "Fee-fo, I smell a human… Oh, don't be scared, it's just a saying. Tea?"),
            l(Speaker.YAGA, "Марену мечом не возьмёшь. Зима сильна там, где всё замерло. А где жизнь кипит — там она тает.", "You can't take Marena with a sword. Winter is strong where everything stands still. Where life bubbles, it melts."),
            l(Speaker.YAGA, "Все шесть сторон жизни должны зазвенеть разом: и сила, и ум, и дух, и дружба. Тогда клетка треснет.", "All six sides of life must ring at once: strength, mind, spirit and friendship. Then the cage will crack."),
            l(S, "Как в шести землях, только всё вместе. Мы справимся, {name}!", "Like the six lands, but all together. We can do it, {name}!"),
        )) { s, _ -> "scene:ch7_intro" in s.granted && Rules.chapter7(s).count { it.done } >= 2 },

        Scene("ch7_end", Text2("Глава 7. Ярило проснулся", "Chapter 7. Yarilo awakens"), 7, listOf(
            l(Speaker.MARENA, "Что это за звон?! Кругом капель, ручьи… Мне холодно от вашего тепла!", "What's that ringing?! Thaw all around, streams… Your warmth makes me cold!"),
            l(H, "Это дела. Каждый день по чуть-чуть. Твоя клетка не выдержала.", "Those are deeds. A little every day. Your cage couldn't hold."),
            l(Speaker.FIREBIRD, "Свобода! Спасибо, {name}. Моё перо пусть останется у тебя — оно греет того, кто не сдаётся.", "Freedom! Thank you, {name}. Keep my feather — it warms those who don't give up."),
            l(Speaker.YARILO, "Долго я спал во льду. Держи мой венец, герой. Пусть в твоём году всегда будет весна.", "I slept long in the ice. Take my crown, hero. May there always be spring in your year."),
            l(Speaker.MARENA, "…я вернусь в декабре. Как всегда. Но… может, тогда ты угостишь меня чаем?", "…I'll come back in December. As always. But… maybe you'll pour me some tea then?"),
            l(S, "Видишь, {name}? Даже зима — не враг. Просто у всего своё время. Пойдём дальше — Тридевятое царство большое!", "See, {name}? Even winter isn't an enemy. Everything just has its time. Let's go on — the Thrice-Nine Kingdom is big!"),
        )) { s, _ -> "chapter7" in s.granted },

        Scene("first_pet", Text2("Новый друг", "A new friend"), 0, listOf(
            l(S, "Ой-ой, кто это у нас вылупился?! Привет, малыш!", "Oh my, who just hatched?! Hello, little one!"),
            l(S, "Питомцы растут от тех же дел, что и ты. Ты делаешь — он крепнет. А он помогает тебе в своей характеристике.", "Pets grow from the same deeds you do. You act — it gets stronger. And it helps you in its stat."),
            l(Speaker.MOH, "Хорошо, когда рядом кто-то живой. Даже Туман отступает от тёплого гнезда.", "It's good to have someone alive beside you. Even the Fog backs away from a warm nest."),
        )) { s, _ -> s.pets.isNotEmpty() },

        Scene("new_home", Text2("Новоселье", "Housewarming"), 0, listOf(
            l(S, "Своя крыша над головой! Теперь есть куда возвращаться после дальних походов.", "A roof of your own! Now there's somewhere to come back to after long journeys."),
            l(Speaker.ISKRA, "Дом, {name}, — это тоже мастерская. Каждая вещь в нём помогает тебе расти. Обустраивай с умом!", "A home, {name}, is a workshop too. Everything in it helps you grow. Furnish it wisely!"),
        )) { s, _ -> s.homeLevel >= 1 },

        Scene("winter", Text2("Зимние огни", "Winter Lights"), 0, listOf(
            l(S, "{name}, смотри — снег! В шести землях наступили Зимние огни.", "{name}, look — snow! Winter Lights have come to the six lands."),
            l(S, "Раз в год на каждом доме зажигают фонарь за каждое сделанное дело. Туман зимой особенно густой, а огни — особенно яркие.", "Once a year a lantern is lit on every house for every deed done. The Fog is thickest in winter, and the lights are brightest."),
            l(Speaker.MIRA, "А на ярмарке шьют шарфы из снежинок! Принеси пятнадцать — и тебе свяжут самый тёплый.", "And at the fair they knit scarves from snowflakes! Bring fifteen and you'll get the warmest one."),
        )) { s, d -> s.hero != null && Rules.winterOn(d) },
    )

    fun seen(s: GameState, code: String) = "scene:$code" in s.granted

    /** The next scene to play, if any. */
    fun next(s: GameState, today: LocalDate): Scene? = SCENES.firstOrNull { !seen(s, it.code) && it.trigger(s, today) }

    fun markSeen(s: GameState, code: String): GameState = s.copy(granted = s.granted + "scene:$code")

    /** "Welcome back": after three or more quiet days, once per return. */
    fun returnScene(s: GameState, today: LocalDate): Scene? {
        val last = s.events.filter { it.ritualId != null || it.questId != null }.maxOfOrNull { it.day } ?: return null
        if (last.plusDays(3).isAfter(today) || "return:$today" in s.granted) return null
        return Scene("return:$today", Text2("Возвращение", "The return"), 0, listOf(
            l(S, "{name}! Ты вернулся! Я сидел на пороге и ждал.", "{name}! You're back! I sat on the doorstep and waited."),
            l(F, "…ну вот… опять начнёт… а потом снова бросит…", "…here we go… starting again… and then quitting again…"),
            l(S, "Не слушай. Перерыв — это не конец пути, а привал. Начнём с одного маленького дела, хорошо?", "Don't listen. A break isn't the end of the road — it's a rest stop. Let's start with one small deed, okay?"),
        )) { _, _ -> true }
    }

    fun markReturn(s: GameState, today: LocalDate): GameState = s.copy(granted = s.granted + "return:$today")
}
