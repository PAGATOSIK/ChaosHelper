package com.chaoshelper.all.main.module.modules.impl.chat;

import com.chaoshelper.all.main.module.modules.Category;
import com.chaoshelper.all.main.module.modules.Module;
import com.chaoshelper.all.main.module.modules.impl.moderation.AutoBan;
import com.chaoshelper.all.main.module.settings.impl.checkbox.CheckBox;
import com.chaoshelper.all.main.module.settings.impl.text.TextSetting;
import com.chaoshelper.all.utils.other.ActionLog;
import com.chaoshelper.api.configs.Configs;
import com.chaoshelper.api.events.list.EventChatMessage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatChecker extends Module {
    public static final ChatChecker INSTANCE = new ChatChecker();

    private CheckBox chatCheckerSpam;
    private CheckBox chatCheckerInsult;
    private CheckBox chatCheckerFamily;
    private TextSetting lmStudioUrl;

    /**
     * Реальный формат чата сервера:
     *   [Молн.] dine4ik [Завоеватель] (1) → текст
     *   [Боец] nick [Гладиатор] (X) → текст
     * Стрелки: ➔ ➜ → » ▸ ▶ >
     */
    private static final String ARROWS = "\\u2794\\u279C\\u2192\\u00BB\\u25B8\\u25B6>";
    // Основной: Nick [ранг]? (что-то)? <любой разделитель> message
    // Разделитель — стрелка или любой одиночный не-буквенный символ (кастомные шрифты сервера)
    private static final Pattern SERVER_CHAT_PATTERN = Pattern.compile(
            "(?:^|\\s)([A-Za-z0-9_]{3,16})\\s*(?:\\[[^\\]]{0,40}\\])?\\s*(?:\\([^)]{0,16}\\))?\\s*(?:[" + ARROWS + "])\\s*(.{1,256})$");
    private static final Pattern SERVER_CHAT_LOOSE = Pattern.compile(
            "\\]\\s+([A-Za-z0-9_]{3,16})\\s+\\[[^\\]]*\\].{0,20}?[" + ARROWS + "]\\s*(.+)$");
    private static final Pattern VANILLA_ANGLE = Pattern.compile(
            "^<\\s*([A-Za-z0-9_]{3,16})\\s*>\\s*(.+)$");
    private static final Pattern COLON_CHAT = Pattern.compile(
            "(?:^|\\s)([A-Za-z0-9_]{3,16})\\s*:\\s*(.+)$");

    private static final long MUTE_REPEAT_COOLDOWN_MS = 90_000; // 1.5 мин на игрока после мута
    private static final long MIN_MUTE_INTERVAL_MS = 2_500;
    private static final long DEDUP_WINDOW_MS = 2_000;
    private static final int SPAM_REPEAT_COUNT = 4; // было 3 — меньше ложных
    private static final int SPAM_REPEAT_COUNT_LONG = 3; // для длинных одинаковых
    private static final int SPAM_MIN_MSG_LEN = 4;
    private static final long SPAM_WINDOW_MS = 25_000;

    private static final Map<String, Long> playerCooldownUntil = new ConcurrentHashMap<>();
    private static final Map<String, Long> recentSeen = new HashMap<>();
    private static final Map<String, Deque<String>> recentMessages = new ConcurrentHashMap<>();
    private static long lastMuteSentAt = 0;

    // --- Family insults (оск родных / упоминание родных) ---
    // Строится из составных частей: родственник + глагол / сказуемое / угроза / «твоя». Регистр не важен
    // (всё приводится к нижнему), ё = е, знаки между буквами игнорируются. Транслит перечислен вручную.
    // Одиночные маты и междометия (сука, бля, пиздец, нахуй...) сами по себе здесь ничего не значат: нужен родственник.
    // «Моя мама...» / «my mom...» не считается: перед или после родственника стоит «мой/my».

    // Родственники, именительный падеж (твоя мать шлюха / your mom is a whore)
    private static final String[] FAMILY_REL_NOM = {
            "мать", "матерь", "мама", "мамка", "мамаша", "мамочка",
            "матушка", "маманя", "мамуля", "отец", "батя", "батька",
            "папа", "папка", "папаша", "сестра", "сеструха", "сестренка",
            "сестричка", "брат", "бабка", "бабушка", "бабуля", "бабуся",
            "дед", "дедушка", "дедуля", "тетка", "тетя", "дядя",
            "семья", "родители", "родня", "родные", "предки", "жена",
            "дочь", "дочка", "дочурка", "mat", "mater", "mama",
            "mamka", "mamasha", "mamochka", "matushka", "mamanya", "mamulya",
            "otec", "otets", "batya", "batka", "papa", "papka",
            "papasha", "sestra", "sestruha", "sestrenka", "sestrichka", "brat",
            "babka", "babushka", "babulya", "babusya", "ded", "dedushka",
            "dedulya", "tetka", "tetya", "dyadya", "semya", "semia",
            "roditeli", "rodnya", "rodnye", "predki", "zhena", "doch",
            "dochka", "dochurka", "mom", "mum", "mother", "mamma",
            "momma", "mommy", "mommie", "dad", "daddy", "father",
            "sister", "brother", "grandma", "grandmother", "grandpa", "grandfather",
            "parents",
    };
    // Родственники, винительный падеж (ебал мать, убью отца, твою сестру)
    private static final String[] FAMILY_REL_ACC = {
            "мать", "матерь", "маму", "мамку", "мамашу", "мамочку",
            "матушку", "маманю", "мамулю", "отца", "батю", "батьку",
            "папу", "папку", "папашу", "сестру", "сеструху", "сестренку",
            "сестричку", "брата", "бабку", "бабушку", "бабулю", "бабусю",
            "деда", "дедушку", "дедулю", "тетку", "тетю", "дядю",
            "семью", "родителей", "родню", "родных", "предков", "жену",
            "дочь", "дочку", "дочурку", "сына", "mat", "mater",
            "mamu", "mamku", "mamashu", "mamochku", "matushku", "mamanyu",
            "mamulyu", "otca", "otsa", "batyu", "batku", "papu",
            "papku", "papashu", "sestru", "sestruhu", "sestrenku", "sestrichku",
            "brata", "babku", "babushku", "babulyu", "babusyu", "deda",
            "dedushku", "dedulyu", "tetku", "tetyu", "dyadyu", "semyu",
            "semiu", "roditeley", "roditelei", "rodnyu", "rodnyh", "rodnyx",
            "predkov", "zhenu", "doch", "dochku", "dochurku", "syna",
            "mom", "mum", "mother", "mama", "mamma", "momma",
            "mommy", "mommie", "dad", "daddy", "father", "sister",
            "brother", "grandma", "grandmother", "grandpa", "grandfather", "parents",
    };
    // Остальные падежи (у твоей матери..., о твоей маме...)
    private static final String[] FAMILY_REL_OTHER = {
            "матери", "матерью", "маме", "мамы", "мамой", "мамки",
            "мамке", "мамкой", "мамаши", "мамаше", "мамашей", "мамочки",
            "мамочке", "мамочкой", "матушки", "матушке", "матушкой", "мамани",
            "мамане", "маманей", "мамули", "мамуле", "мамулей", "отцу",
            "отцом", "отце", "бати", "бате", "батей", "батьки",
            "батьке", "батькой", "папы", "папе", "папой", "папки",
            "папке", "папкой", "папаши", "папаше", "папашей", "сестры",
            "сестре", "сестрой", "сеструхи", "сеструхе", "сеструхой", "сестренки",
            "сестренке", "сестрички", "брату", "братом", "брате", "бабки",
            "бабке", "бабкой", "бабушки", "бабушке", "бабушкой", "бабули",
            "бабуле", "бабулей", "бабуси", "деду", "дедом", "деде",
            "дедушки", "дедушке", "дедушкой", "дедули", "тетки", "тетке",
            "теткой", "тети", "тете", "тетей", "дяди", "дяде",
            "дядей", "семьи", "семье", "семьей", "родителям", "родителями",
            "родителях", "родни", "родне", "родней", "родным", "родными",
            "предкам", "предками", "жены", "жене", "женой", "дочери",
            "дочерью", "дочки", "дочке", "дочкой", "дочурки", "сыну",
            "сыном", "materi", "materyu", "mame", "mamy", "mamoy",
            "mamki", "mamke", "mamkoy", "mamashi", "mamashe", "mamashey",
            "mamochki", "mamochke", "matushki", "matushke", "otcu", "otsu",
            "otcom", "otsom", "bati", "batke", "batkoy", "batki",
            "papy", "pape", "papoy", "papki", "papke", "papashi",
            "papashe", "sestry", "sestre", "sestroy", "sestruhi", "sestruhe",
            "sestrenki", "sestrenke", "sestrichki", "bratu", "bratom", "brate",
            "babki", "babke", "babkoy", "babushki", "babushke", "babushkoy",
            "babuli", "babule", "babusi", "dedu", "dedom", "dede",
            "dedushki", "dedushke", "dedushkoy", "deduli", "tetki", "tetke",
            "tetkoy", "teti", "tete", "tetey", "dyadi", "dyade",
            "dyadey", "semi", "seme", "semey", "roditelyam", "roditelyami",
            "roditelyah", "rodni", "rodne", "rodney", "rodnym", "rodnymi",
            "predkam", "predkami", "zheny", "zhene", "zhenoy", "docheri",
            "docheryu", "dochki", "dochke", "dochkoy", "dochurki", "synu",
            "synom",
    };
    // «твой / твоя / ваш / your», а также «тебя / тебе» («у тебя мать шлюха»)
    private static final String[] FAMILY_POSS = {
            "твоя", "твою", "твой", "твои", "твоих", "твоей", "твоего", "твоему",
            "твоим", "твоими", "твое", "твоем", "ваша", "вашу", "ваш", "ваши",
            "ваших", "вашей", "вашего", "вашему", "вашим", "вашими", "ваше", "тебя",
            "тебе", "tvoya", "tvoyu", "tvoy", "tvoi", "tvoih", "tvoey", "tvoego",
            "tvoemu", "tvoim", "tvoimi", "tvoe", "tvoyo", "tvoem", "vasha", "vashu",
            "vash", "vashi", "vashih", "vashey", "vashego", "vashemu", "vashim", "vashimi",
            "vashe", "tebya", "tebe", "tvoja", "tvoju", "tvoj", "tvou", "your",
            "ur", "yo",
    };
    // «мой / наш / my»: «моя мама» оскорблением не считается
    private static final String[] FAMILY_MY = {
            "моя", "мою", "мой", "мои", "моих", "моей", "моего", "моему",
            "моим", "моими", "мое", "моем", "наша", "нашу", "наш", "наши",
            "наших", "нашей", "нашего", "moya", "moyu", "moy", "moi", "moih",
            "moey", "moego", "moyo", "moem", "nasha", "nashu", "nash", "nashi",
            "my", "our",
    };
    // Глаголы-оскорбления: «ебал мать», «твою маму трахал». Достаточно винительного падежа рядом или «твоя».
    private static final String[] FAMILY_VERB_STRONG = {
            "ебал", "ебала", "ебали", "ебу", "ебем", "ебет",
            "ебут", "ебать", "выебал", "выебала", "выебали", "выебу",
            "выебем", "выебет", "выебут", "выебать", "трахал", "трахала",
            "трахали", "трахаю", "трахаем", "трахнул", "трахнули", "трахну",
            "трахнем", "трахнет", "трахнуть", "трахать", "оттрахал", "оттрахала",
            "оттрахали", "оттрахаю", "оттрахаем", "поимел", "поимела", "поимели",
            "поимею", "поимеем", "поимеет", "поиметь", "отымел", "отымели",
            "отымею", "отымеем", "отодрал", "отодрали", "отодру", "отодрать",
            "изнасиловал", "изнасиловали", "изнасилую", "изнасилуем", "насиловал", "насилую",
            "ибал", "ибала", "ибали", "ибу", "иба", "ибать",
            "ибем", "ebal", "ebala", "ebali", "ebu", "ebem",
            "ebet", "ebut", "ebat", "vyebal", "vyebala", "vyebali",
            "vyebu", "vyebem", "vyebet", "vyebut", "vyebat", "trahal",
            "trahala", "trahali", "trahayu", "trahaem", "trahnul", "trahnuli",
            "trahnu", "trahnem", "trahnet", "trahnut", "trahat", "ottrahal",
            "ottrahala", "ottrahali", "ottrahayu", "poimel", "poimela", "poimeli",
            "poimeyu", "poimeem", "poimet", "otymel", "otymeli", "otymeyu",
            "otodral", "otodrali", "otodru", "otodrat", "iznasiloval", "iznasilovali",
            "iznasiluyu", "nasiloval", "nasilyayu", "ibal", "ibala", "ibali",
            "ibu", "iba", "ibat", "ibem", "yebal", "yebala",
            "yebali", "yebu", "yebat",
    };
    // Родственник - объект, нужен «твой» рядом: «убью твою мать», «имел твою маму», «fuck your mom»
    private static final String[] FAMILY_VERB_OBJECT = {
            "имел", "имела", "имели", "имею", "имеем", "драл",
            "драла", "драли", "драть", "убью", "убьем", "убил",
            "убила", "убили", "зарежу", "зарезал", "вырежу", "вырезал",
            "перережу", "расстреляю", "расстрелял", "придушу", "задушу", "повешу",
            "сожгу", "взорву", "imel", "imela", "imeli", "imeyu",
            "imeem", "dral", "drala", "drali", "drat", "ubyu",
            "ubiyu", "ubiem", "ubyem", "ubil", "ubila", "ubili",
            "zarezhu", "zarezal", "vyrezhu", "vyrezal", "perezhu", "pererezhu",
            "rasstrelyayu", "rasstrelyal", "pridushu", "zadushu", "povesyu", "sozhgu",
            "vzorvu", "fuck", "fucked", "fucking", "fucks", "bang",
            "banged", "screw", "screwed", "rape", "raped", "raping",
            "kill", "killed", "murder", "murdered", "burn", "burned",
            "stab", "stabbed", "shoot", "shot",
    };
    // Родственник - подлежащее, нужен «твой» рядом: «твоя мать сдохла», «твоя мамка сосёт»
    private static final String[] FAMILY_VERB_SUBJECT = {
            "сосет", "сосала", "сосали", "сосут", "отсосала", "отсосет",
            "отсосали", "сдохла", "сдохнет", "сдох", "сдохли", "подохла",
            "подохнет", "подох", "подохли", "сгнила", "сгниет", "сгнил",
            "сгнили", "гниет", "гробу", "могиле", "sosyet", "sosyot",
            "sosala", "sosali", "sosut", "otsosala", "otsosyet", "otsosyot",
            "otsosali", "sdohla", "sdohnet", "sdoh", "sdohli", "podohla",
            "podohnet", "podoh", "podohli", "sgnila", "sgniet", "sgnil",
            "sgnili", "gnilet", "grobu", "mogile", "sucks", "sucked",
            "sucking",
    };
    // Сказуемое-оскорбление, срабатывает и без «твой»: «мамаша шлюха»
    private static final String[] FAMILY_LOW_NOM = {
            "шлюха", "шалава", "проститутка", "подстилка", "давалка", "блядина",
            "потаскуха", "шмара", "курва", "шлюшка", "shlyuha", "shalava",
            "prostitutka", "podstilka", "davalka", "blyadina", "potaskuha", "shmara",
            "kurva", "shlyushka",
    };
    // Сказуемое-оскорбление, нужен «твой»: «твоя мать блядь», «мать твоя мразь», «у тебя отец пидор»
    private static final String[] FAMILY_PRED_NOM = {
            "блядь", "сука", "сучка", "мразь", "мразота", "тварь",
            "гнида", "падла", "шваль", "чмо", "уродина", "урод",
            "дура", "тупица", "тупая", "ебанутая", "конченая", "ебливая",
            "пидор", "пидорас", "пидарас", "педик", "гомосек", "хуесос",
            "лох", "уебок", "мудак", "ублюдок", "гандон", "дебил",
            "придурок", "алкаш", "алкашка", "наркоман", "наркоманка", "наркоша",
            "зэк", "быдло", "ничтожество", "blyad", "suka", "suchka",
            "mraz", "mrazota", "tvar", "gnida", "padla", "shval",
            "chmo", "urodina", "urod", "dura", "tupica", "tupaya",
            "ebanutaya", "konchenaya", "ebliva", "pidor", "pidoras", "pidaras",
            "pedik", "gomosek", "huesos", "loh", "uebok", "mudak",
            "ublyudok", "gandon", "debil", "pridurok", "alkash", "alkashka",
            "narkoman", "narkomanka", "narkosha", "zek", "bydlo", "nichtozhestvo",
            "whore", "slut", "bitch", "hoe", "thot", "tramp",
            "prostitute", "hooker", "cunt", "gay", "ugly", "fat",
            "trash", "garbage", "dead", "junkie", "drunk", "bastard",
    };
    // Слова, которые могут стоять между родственником и сказуемым: «твоя мать ЕСТЬ шлюха», «mom is a whore»
    private static final String[] FAMILY_SKIP = {
            "is", "was", "are", "a", "an", "the",
            "такая", "такой", "просто", "вообще", "еще", "есть",
            "была", "был", "тоже", "ваще", "реально", "настоящая",
    };
    // Упоминание родных: «твою мать», «мать твою», «твоих родителей», «семью твою»
    private static final String[] FAMILY_MENTION_REL = {
            "мать", "матерь", "маму", "мамку", "мамашу", "мамочку",
            "матушку", "маманю", "мамулю", "родителей", "родню", "семью",
            "предков", "mat", "mater", "mamu", "mamku", "mamashu",
            "mamochku", "matushku", "mamanyu", "mamulyu", "roditeley", "rodnyu",
            "semyu", "predkov",
    };
    private static final String[] FAMILY_MENTION_POSS = {
            "твою", "твоих", "вашу", "ваших", "tvoyu", "tvoih",
            "vashu", "vashih", "tvoju", "tvou",
    };
    // Готовые фразы
    private static final String[] FAMILY_PHRASES = {
            "сын шлюхи", "сын бляди", "сын проститутки",
            "сын шалавы", "сын подстилки", "сын давалки",
            "сын суки", "сын хуйни", "сын блядский",
            "сын блядины", "сын шмары", "сын курвы",
            "сын потаскухи", "сын ебаной", "сын шлюшки",
            "сынок шлюхи", "сынок бляди", "сынок шалавы",
            "сынок суки", "сынок хуйни", "сынок проститутки",
            "сынишка шлюхи", "сынишка бляди", "сынишка хуйни",
            "шлюхин сын", "блядин сын", "шалавин сын",
            "сукин сын", "хуйнин сын",
            "шлюхины дети", "блядины дети", "дети шлюхи",
            "дети бляди", "дети хуйни", "шлюхино отродье",
            "блядское отродье", "отродье шлюхи", "отродье хуйни",
            "выблядок", "syn shlyuhi", "syn blyadi",
            "syn prostitutki", "syn shalavy", "syn podstilki",
            "syn davalki", "syn suki", "syn huyni", "syn huyini",
            "synok shlyuhi", "synok blyadi", "synok huyni",
            "shlyuhin syn", "blyadin syn", "sokin syn",
            "shlyuhiny deti", "blyadiny deti", "deti shlyuhi",
            "deti blyadi", "otrodye shlyuhi", "son of a bitch",
            "son of a whore", "son of a slut", "son of a hoe",
    };
    // «сын/сынок + оскорбление» — второе слово (хуйня, блядь, мразь…)
    private static final String[] FAMILY_SON_SECOND = {
            "шлюхи", "бляди", "проститутки", "шалавы", "подстилки",
            "давалки", "суки", "хуйни", "хуины", "блядины",
            "шмары", "курвы", "потаскухи", "шлюшки", "ебаной",
            "ебаная", "мрази", "твари", "падали", "шлюхины",
            "блядский", "блядская", "shlyuhi", "blyadi", "huyni",
            "huyini", "suki", "shalavy", "whore", "bitch", "slut",
    };
    // Слитно написанные: «мамуебал», «ебитвоюмать»
    private static final String[] FAMILY_STEMS = {
            "выблядок", "выблядк", "vyblyadok", "vyblyadk", "мамоеб", "мамаеб",
            "мамуеб", "мамкуеб", "мамкаеб", "мамкоеб", "матереб", "матьеб",
            "ебалмат", "ебалмам", "ебалмамк", "ебумат", "ебумам", "ебатьмат",
            "ебатьмам", "выебалмат", "выебалмам", "ебитвою", "ибитвою", "твоюматьеб",
            "матьтвоюеб", "твоюмамуеб", "мамутвоюеб", "мамкутвоюеб", "твоюмамкуеб", "мазафака",
            "мазафакер", "мазерфакер", "mamoeb", "mamaeb", "mamueb", "mamkueb",
            "mamkaeb", "materieb", "matyeb", "ebalmat", "ebalmam", "ebumat",
            "ebumam", "ebatmat", "ebatmam", "vyebalmat", "vyebalmam", "ebitvoyu",
            "ibitvoyu", "tvoyumateb", "mattvoyueb", "tvoyumamueb", "mamutvoyueb", "motherfucker",
            "mutherfucker",
    };

    private static final Set<String> FAM_REL = new HashSet<>();
    private static final Set<String> FAM_REL_NOM = new HashSet<>();
    private static final Set<String> FAM_REL_ACC = new HashSet<>();
    private static final Set<String> FAM_POSS = new HashSet<>();
    private static final Set<String> FAM_MY = new HashSet<>();
    private static final Set<String> FAM_VERB_STRONG = new HashSet<>();
    private static final Set<String> FAM_VERB_OBJECT = new HashSet<>();
    private static final Set<String> FAM_VERB_SUBJECT = new HashSet<>();
    private static final Set<String> FAM_LOW_NOM = new HashSet<>();
    private static final Set<String> FAM_PRED_NOM = new HashSet<>();
    private static final Set<String> FAM_SKIP = new HashSet<>();
    private static final Set<String> FAM_SON_SECOND = new HashSet<>();
    private static final Set<String> FAMILY_PHRASE_SET = new HashSet<>();
    private static final String[] FAMILY_STEM_NORM;
    private static final int FAMILY_PHRASE_MAX;
    static {
        addNormalized(FAM_REL_NOM, FAMILY_REL_NOM);
        addNormalized(FAM_REL_ACC, FAMILY_REL_ACC);
        addNormalized(FAM_REL, FAMILY_REL_NOM);
        addNormalized(FAM_REL, FAMILY_REL_ACC);
        addNormalized(FAM_REL, FAMILY_REL_OTHER);
        addNormalized(FAM_POSS, FAMILY_POSS);
        addNormalized(FAM_MY, FAMILY_MY);
        addNormalized(FAM_VERB_STRONG, FAMILY_VERB_STRONG);
        addNormalized(FAM_VERB_OBJECT, FAMILY_VERB_OBJECT);
        addNormalized(FAM_VERB_SUBJECT, FAMILY_VERB_SUBJECT);
        addNormalized(FAM_LOW_NOM, FAMILY_LOW_NOM);
        addNormalized(FAM_PRED_NOM, FAMILY_PRED_NOM);
        addNormalized(FAM_SKIP, FAMILY_SKIP);
        addNormalized(FAM_SKIP, FAMILY_POSS);
        addNormalized(FAM_SON_SECOND, FAMILY_SON_SECOND);

        int max = 1;
        for (String p : FAMILY_PHRASES) {
            String[] parts = p.split(" ");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                sb.append(i == 0 ? "" : " ").append(normalize(parts[i]));
            }
            FAMILY_PHRASE_SET.add(sb.toString());
            max = Math.max(max, parts.length);
        }
        for (String rel : FAMILY_MENTION_REL) {
            for (String poss : FAMILY_MENTION_POSS) {
                FAMILY_PHRASE_SET.add(normalize(poss) + " " + normalize(rel));
                FAMILY_PHRASE_SET.add(normalize(rel) + " " + normalize(poss));
            }
        }
        FAMILY_PHRASE_MAX = Math.max(max, 2);

        FAMILY_STEM_NORM = new String[FAMILY_STEMS.length];
        for (int i = 0; i < FAMILY_STEMS.length; i++) {
            FAMILY_STEM_NORM[i] = normalize(FAMILY_STEMS[i]);
        }
    }

    private static void addNormalized(Set<String> target, String[] source) {
        for (String s : source) {
            target.add(normalize(s));
        }
    }

    // --- Normal insults (оск) ---
    // Формат списков как в файле-образце: exact / stem / phrase.
    //   INSULT_EXACT   - слово целиком (после normalize: нижний регистр, ё -> е, без знаков препинания).
    //   INSULT_STEMS   - основа внутри слова; только длинные однозначные основы.
    //   INSULT_PHRASES - несколько слов подряд; так задано оскорбление собеседника («иди нахуй» и т.п.).
    // Обычные маты и междометия (сука, бля, блять, пиздец, ебать, нахуй, нихуя и т.п.) сюда не входят.
    // Регистр (КАПС, сЫн, Сын) отдельно перечислять не нужно: всё приводится к нижнему регистру.
    // Транслит автоматически не определяется, поэтому латиница перечислена вручную.
    private static final String[] INSULT_EXACT = {
            // --- кириллица ---
            "хуйло", "хуйла", "хуйлу", "хуйлом", "хуйлы", "хуйлами",
            "хуйлан", "уебок", "уебка", "уебки", "уебку", "уебком",
            "уебков", "уебками", "уебище", "еблан", "еблана", "еблане",
            "ебланы", "еблану", "ебланом", "ебланов", "ебланами", "ебанат",
            "ебанаты", "ебаната", "чмо", "чмошник", "чмошники", "чмошница",
            "лох", "лохи", "лоха", "лоху", "лохом", "лохов",
            "лошара", "лошары", "лошарой", "даун", "дауны", "дауна",
            "дауну", "дауном", "даунов", "аутист", "аутисты", "аутиста",
            "ретард", "ретарды", "урод", "уроды", "урода", "уроду",
            "уродом", "уродов", "уродина", "шваль", "быдло", "падла",
            "падлы", "падлюка", "выродок", "выродки", "ушлепок", "ушлепки",
            "ничтожество", "ничтожества", "подонок", "подонки", "сволочь", "сволочи",
            "сволота", "скотина", "скотины", "курва", "курвы", "курву",
            "курвой", "тупица", "тупицы", "тупицу", "тупицей", "гнида",
            "гниды", "гниде", "гниду", "гнидой", "гнид", "мразь",
            "мрази", "мразью", "мразей", "мразота", "мразина", "мразину",
            "мразиной", "пидр", "пидры", "пидрила", "педик", "педики",
            "педрила", "отсоси", "идинахуй", "пошелнахуй", "пошланахуй", "сосихуй",
            "завалиебало", "закройебало",
            // --- транслит ---
            "huylo", "huilo", "khuylo", "khuilo", "huyla", "huylu",
            "huylom", "uebok", "uebka", "uebki", "uebku", "uebkom",
            "uyobok", "uyobki", "uebishche", "uyobishche", "eblan", "eblana",
            "eblany", "eblanu", "eblanom", "ebanat", "ebanaty", "ebanata",
            "chmo", "chmoshnik", "chmoshniki", "chmoshnica", "loh", "lohi",
            "loha", "lohu", "lohom", "loshara", "loshary", "daun",
            "dauny", "dauna", "daunu", "daunom", "autist", "autisty",
            "autista", "retard", "retardy", "urod", "urody", "uroda",
            "urodu", "urodom", "urodina", "shval", "bydlo", "padla",
            "padly", "padlyuka", "vyrodok", "vyrodki", "ushlepok", "ushlepki",
            "nichtozhestvo", "podonok", "podonki", "svoloch", "svolochi", "skotina",
            "kurva", "kurvy", "tupica", "tupitsa", "gnida", "gnidy",
            "gnidoy", "mraz", "mrazi", "mrazot", "mrazota", "pidr",
            "pidry", "pidrila", "pedik", "pediki", "debil", "debily",
            "debila", "debilka", "debiloid", "kretin", "kretiny", "imbecil",
            "degenerat", "degeneraty", "otsosi", "idinahuy", "poshelnahuy", "poshlanahuy",
            "sosihuy", "zavalieblo", "zakroyeblo", "shlyuha", "shlyuhi", "shlyuhoy",
            "shlyushka",
    };

    private static final String[] INSULT_STEMS = {
            // --- кириллица ---
            "пидор", "пидар", "долбоеб", "долбаеб", "хуесос", "хуил",
            "хуеплет", "хуеглот", "мудак", "мудач", "мудил", "мудозвон",
            "гандон", "гондон", "ублюд", "придур", "дебил", "идиот",
            "кретин", "имбецил", "дегенерат", "олигофрен", "шлюх", "пиздабол",
            "пиздобол", "пиздюк", "говнюк", "говноед", "мразот",
            // --- транслит ---
            "pidor", "pidar", "dolboeb", "dolbaeb", "dolboyob", "dolbayob",
            "huesos", "khuesos", "huyesos", "khuyesos", "mudak", "mudach",
            "mudil", "mudozvon", "gandon", "gondon", "ublyud", "pridur",
            "oligofren", "pizdabol", "pizdobol", "pizdyuk", "govnyuk", "govnoed",
    };

    private static final String[] INSULT_PHRASES = {
            // --- кириллица ---
            "иди нахуй", "иди на хуй", "иди нахер",
            "иди на хер", "идите нахуй", "идите на хуй",
            "идите нахер", "идите на хер", "иди ты нахуй",
            "иди ты на хуй", "иди ты нахер", "иди ты на хер",
            "идите вы нахуй", "идите вы на хуй", "идите вы нахер",
            "идите вы на хер", "пошел нахуй", "пошел на хуй",
            "пошел нахер", "пошел на хер", "пошла нахуй",
            "пошла на хуй", "пошла нахер", "пошла на хер",
            "пошел ты нахуй", "пошел ты на хуй", "пошел ты нахер",
            "пошел ты на хер", "пошла ты нахуй", "пошла ты на хуй",
            "пошла ты нахер", "пошла ты на хер", "нахуй иди",
            "нахуй идите", "нахуй пошел", "нахуй пошла",
            "на хуй иди", "на хуй идите", "на хуй пошел",
            "на хуй пошла", "нахер иди", "нахер идите",
            "нахер пошел", "нахер пошла", "на хер иди",
            "на хер идите", "на хер пошел", "на хер пошла",
            "иди в жопу", "идите в жопу", "пошел в жопу",
            "пошла в жопу", "закрой ебало", "закрой пасть",
            "закрой хлебало", "закрой хавальник", "завали ебало",
            "завали пасть", "завали хлебало", "завали хавальник",
            "заткни ебало", "заткни пасть", "заткни хлебало",
            "заткни хавальник", "завали нахуй", "соси хуй",
            "соси хуй нахуй", "соси хер", "пососи хуй",
            "хуй с маслом", "ты хуй с маслом", "хуй в жопу",
            "хуй в жопе", "сукин сын", "сукины дети",
            "сукин кот", "сукин потолок", "иди сдохни",
            "чтоб ты сдох", "чтобы ты сдох", "чтоб ты сдохла",
            "чтобы ты сдохла", "чтоб вы сдохли", "чтобы вы сдохли",
            "убейся", "убей себя", "убивай себя",
            "повесься", "покончи с собой", "вскройся",
            "иди убейся", "иди повесься", "ты тварь",
            "вы твари", "ты ебанутый", "ты ебанутая",
            "вы ебанутые", "ты конченый", "ты конченая",
            "вы конченые",
            // --- транслит ---
            "idi nahuy", "idi nahui", "idi nakhuy",
            "idi nakhui", "idi na huy", "idi na hui",
            "idi na khuy", "idi na khui", "idite nahuy",
            "idite nahui", "idite nakhuy", "idite nakhui",
            "idite na huy", "idite na hui", "idite na khuy",
            "idite na khui", "idi ty nahuy", "idi ty nahui",
            "idi ty nakhuy", "idi ty nakhui", "idi ty na huy",
            "idi ty na hui", "idi ty na khuy", "idi ty na khui",
            "poshel nahuy", "poshel nahui", "poshel nakhuy",
            "poshel nakhui", "poshel na huy", "poshel na hui",
            "poshel na khuy", "poshel na khui", "poshla nahuy",
            "poshla nahui", "poshla nakhuy", "poshla nakhui",
            "poshla na huy", "poshla na hui", "poshla na khuy",
            "poshla na khui", "poshel ty nahuy", "poshel ty nahui",
            "poshel ty nakhuy", "poshel ty nakhui", "poshel ty na huy",
            "poshel ty na hui", "poshel ty na khuy", "poshel ty na khui",
            "poshla ty nahuy", "poshla ty nahui", "poshla ty nakhuy",
            "poshla ty nakhui", "poshla ty na huy", "poshla ty na hui",
            "poshla ty na khuy", "poshla ty na khui", "nahuy idi",
            "nahuy poshel", "nahui idi", "nahui poshel",
            "nakhuy idi", "nakhuy poshel", "nakhui idi",
            "nakhui poshel", "na huy idi", "na huy poshel",
            "na hui idi", "na hui poshel", "na khuy idi",
            "na khuy poshel", "na khui idi", "na khui poshel",
            "idi v zhopu", "idite v zhopu", "poshel v zhopu",
            "poshla v zhopu", "zakroy ebalo", "zakroy hlebalo",
            "zavali ebalo", "zavali hlebalo", "zatkni ebalo",
            "zatkni hlebalo", "sosi huy", "sosi khuy",
            "sosi huy nahuy", "huy s maslom", "khuy s maslom",
            "ty huy s maslom", "huy v zhopu", "khuy v zhopu",
            "sukin syn", "sukiny deti", "sukin kot",
            "idi sdohni", "chtob ty sdoh", "chtoby ty sdoh",
            "ubeysya", "ubeisya", "ubey sebya",
            "ubivay sebya", "povesysya", "povesisya",
            "pokonchi s soboy", "vskroysya", "ty tvar",
            "vy tvari",
    };

    private static final Set<String> INSULT_EXACT_SET = new HashSet<>();
    private static final String[] INSULT_STEM_NORM;
    private static final String[][] INSULT_PHRASE_TOKENS;
    static {
        for (String w : INSULT_EXACT) {
            INSULT_EXACT_SET.add(normalize(w));
        }
        INSULT_STEM_NORM = new String[INSULT_STEMS.length];
        for (int i = 0; i < INSULT_STEMS.length; i++) {
            INSULT_STEM_NORM[i] = normalize(INSULT_STEMS[i]);
        }
        INSULT_PHRASE_TOKENS = new String[INSULT_PHRASES.length][];
        for (int i = 0; i < INSULT_PHRASES.length; i++) {
            String[] parts = INSULT_PHRASES[i].split(" ");
            for (int j = 0; j < parts.length; j++) {
                parts[j] = normalize(parts[j]);
            }
            INSULT_PHRASE_TOKENS[i] = parts;
        }
    }

    /** Слова сообщения: нижний регистр, ё -> е, без знаков. Буквы вразбивку («п.и.д.о.р») склеиваются в одно слово. */
    private static java.util.List<String> insultTokens(String message) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String cleaned = message.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replaceAll("[^a-zа-я0-9]+", " ")
                .trim();
        if (cleaned.isEmpty()) {
            return out;
        }
        java.util.List<String> singles = new java.util.ArrayList<>();
        for (String t : cleaned.split(" ")) {
            if (t.length() == 1) {
                singles.add(t);
                continue;
            }
            flushSingles(out, singles);
            out.add(foldToken(t));
        }
        flushSingles(out, singles);
        return out;
    }

    private static void flushSingles(java.util.List<String> out, java.util.List<String> singles) {
        if (singles.size() >= 3) {
            out.add(foldToken(String.join("", singles)));
        } else {
            out.addAll(singles);
        }
        singles.clear();
    }

    /**
     * Слова вперемешку с латиницей и цифрами («пидoр» с латинской o, «тв0ю») приводятся к кириллице.
     * Работает только для слов, где уже есть кириллические буквы, обычная латиница не затрагивается.
     */
    private static String foldToken(String t) {
        boolean cyr = false;
        boolean lat = false;
        boolean zero = t.indexOf('0') >= 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 'а' && c <= 'я') {
                cyr = true;
            } else if (c >= 'a' && c <= 'z') {
                lat = true;
            }
        }
        if (!cyr || (!lat && !zero)) {
            return t;
        }
        StringBuilder sb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            switch (c) {
                case 'a': sb.append('а'); break;
                case 'b': sb.append('в'); break;
                case 'c': sb.append('с'); break;
                case 'e': sb.append('е'); break;
                case 'h': sb.append('н'); break;
                case 'k': sb.append('к'); break;
                case 'm': sb.append('м'); break;
                case 'o': sb.append('о'); break;
                case '0': sb.append('о'); break;
                case 'p': sb.append('р'); break;
                case 't': sb.append('т'); break;
                case 'x': sb.append('х'); break;
                case 'y': sb.append('у'); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Токены сообщения плюс слова, склеенные без пробелов («хуе.сос», «п-и-д-о-р»). */
    private static java.util.List<String> insultWords(String message, java.util.List<String> tokens) {
        java.util.List<String> words = new java.util.ArrayList<>(tokens);
        for (String w : message.toLowerCase(Locale.ROOT).split("\\s+")) {
            String nw = foldToken(normalize(w));
            if (nw.length() >= 3 && !words.contains(nw)) {
                words.add(nw);
            }
        }
        return words;
    }

    private static boolean containsPhrase(java.util.List<String> tokens, String[] phrase) {
        for (int i = 0; i + phrase.length <= tokens.size(); i++) {
            boolean ok = true;
            for (int j = 0; j < phrase.length; j++) {
                if (!tokens.get(i + j).equals(phrase[j])) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBuiltInInsult(String message) {
        java.util.List<String> tokens = insultTokens(message);
        java.util.List<String> words = insultWords(message, tokens);
        for (String w : words) {
            if (w.length() < 3) continue;
            if (INSULT_EXACT_SET.contains(w)) {
                return true;
            }
            for (String stem : INSULT_STEM_NORM) {
                if (stem.length() < 4) continue;
                // точное / префикс основы; contains только если основа ≥5 и слово не сильно длиннее
                if (w.equals(stem) || w.startsWith(stem)) {
                    return true;
                }
                if (stem.length() >= 5 && w.contains(stem) && w.length() <= stem.length() + 6) {
                    return true;
                }
            }
        }
        for (String[] phrase : INSULT_PHRASE_TOKENS) {
            if (containsPhrase(tokens, phrase)) {
                return true;
            }
        }
        return false;
    }

    private ChatChecker() {
        super("ChatChecker", Category.CHAT, "Контроль спама, оск и упом. родных");
        chatCheckerSpam = checkbox("Спам", Configs.chatCheckerSpam)
                .onChanged(v -> Configs.chatCheckerSpam = v);
        chatCheckerInsult = checkbox("Оск", Configs.chatCheckerInsult)
                .onChanged(v -> Configs.chatCheckerInsult = v);
        chatCheckerFamily = checkbox("Упом-оск род", Configs.chatCheckerFamily)
                .onChanged(v -> Configs.chatCheckerFamily = v);
        lmStudioUrl = text("LM Studio URL", Configs.lmStudioUrl)
                .onChanged(v -> Configs.lmStudioUrl = v);
    }

    @Override
    protected void onEnable() {
        Configs.chatCheckerEnabled = true;
        Configs.save();
    }

    @Override
    protected void onDisable() {
        Configs.chatCheckerEnabled = false;
        Configs.save();
    }

    public void onEvent(EventChatMessage event) {
        Text message = event.getMessage();
        if (message == null) return;
        onChatMessage(message.getString());
    }

    public static void onChatMessage(String raw) {
        try {
            if (!Configs.chatCheckerEnabled || raw == null || raw.isEmpty()) {
                return;
            }

            // Игнор своих/системных сообщений
            String plainQuick = raw.replaceAll("§.", "");
            if (isSystemOrLocalMessage(plainQuick)) {
                return;
            }

            Line line = parseLine(raw);
            if (line == null || line.message.isEmpty()) {
                return;
            }
            // Сообщение тоже не должно быть системным текстом
            if (isSystemOrLocalMessage(line.message)) {
                return;
            }

            // Только реальные онлайн-игроки
            if (!isPlayerOnline(line.player)) {
                return;
            }

            MinecraftClient mc = MinecraftClient.getInstance();
            String self = mc.player != null ? mc.player.getName().getString() : "";
            if (line.player.equalsIgnoreCase(self)) {
                return;
            }
            if (Configs.whitelist.contains(line.player.toLowerCase(Locale.ROOT))) {
                return;
            }

            long now = System.currentTimeMillis();
            // Кулдаун на игрока после мута — не спамим наказаниями
            Long cdUntil = playerCooldownUntil.get(line.player.toLowerCase(Locale.ROOT));
            if (cdUntil != null && now < cdUntil) {
                return;
            }
            // wl2 тоже защищены от авто-мутов
            if (Configs.whitelist2.contains(line.player.toLowerCase(Locale.ROOT))) {
                return;
            }

            String dedupKey = line.player + "|" + line.message;
            Long last = recentSeen.get(dedupKey);
            if (last != null && now - last < DEDUP_WINDOW_MS) {
                return;
            }
            recentSeen.put(dedupKey, now);
            pruneRecent(now);

            // Цитаты / пересказ чужих слов — не мутим
            if (isQuotedOrReportContext(line.message)) {
                return;
            }
            // Безопасный бытовой контекст (моя мама, мать природа…)
            if (isSafeNeutralContext(line.message)) {
                return;
            }

            // Priority: family (1.2) > insult (1.1) > spam (1.3)
            // Важно: если есть сигнал «оск.род», никогда не выдаём 1.1
            String kind = classifyChatViolation(line.message);
            if ("family".equals(kind) && Configs.chatCheckerFamily) {
                confirmAndMute(line.player, "family", line.message, mc);
                return;
            }
            if ("normal".equals(kind) && Configs.chatCheckerInsult) {
                confirmAndMute(line.player, "normal", line.message, mc);
                return;
            }
            if (Configs.chatCheckerSpam && isSpam(line.player, line.message, now)) {
                confirmAndMute(line.player, "spam", line.message, mc);
            }
        } catch (Exception ignored) {
        }
    }

    private static boolean isPlayerOnline(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null || name == null) return false;
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            if (entry.getProfile() != null && entry.getProfile().getName() != null
                    && entry.getProfile().getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /** Системные/локальные строки, которые нельзя считать чатом игрока. */
    private static boolean isSystemOrLocalMessage(String plain) {
        if (plain == null || plain.isEmpty()) return true;
        String s = plain.toLowerCase(Locale.ROOT);
        if (s.contains("[chatchecker]") || s.contains("[ch]")) return true;
        if (s.contains("detect family") || s.contains("detect insult") || s.contains("detect spam")) return true;
        if (s.contains("этот игрок не онлайн")) return true;
        if (s.startsWith("/mute") || s.startsWith("/ban") || s.startsWith("/kick")) return true;
        // мут/бан уведомления сервера
        if (s.contains("получил мут") || s.contains("получил бан")) return true;
        if (s.contains("был кикнут") || s.contains("причина кика") || s.contains("выгнал игрока")) return true;
        if (s.contains("причина выдачи") || (s.contains("модератор ") && s.contains("выдал"))) return true;
        // пати / pvp / дуэли и прочий системный мусор
        if (s.contains("пати отключено") || s.contains("пати включено")) return true;
        if (s.contains("отключено pvp") || s.contains("включено pvp")) return true;
        if (s.contains("в твоём") && s.contains("пати")) return true;
        if (s.contains("в твоем") && s.contains("пати")) return true;
        if (s.contains("[duels]") || s.contains("[party]") || s.contains("[пати]")) return true;
        if (s.contains("не в сети") || s.contains("не онлайн")) return true;
        return false;
    }

    private static void pruneRecent(long now) {
        if (recentSeen.size() <= 256) {
            return;
        }
        recentSeen.entrySet().removeIf(e -> now - e.getValue() > 10_000);
    }

    /** «он сказал / пишет / в чате» — чужие слова, не мутим автора пересказа. */
    private static boolean isQuotedOrReportContext(String message) {
        if (message == null) return false;
        String s = message.toLowerCase(Locale.ROOT);
        return s.contains("он сказал") || s.contains("она сказала")
                || s.contains("они сказали") || s.contains("он пишет")
                || s.contains("она пишет") || s.contains("написал что")
                || s.contains("написала что") || s.contains("пишет что")
                || s.contains("говорит что") || s.contains("сказал что")
                || s.contains("сказала что") || s.contains("цитата")
                || s.contains("в чате написал") || s.contains("в чате пишет")
                || s.contains("репорт") || s.contains("репорт на")
                || s.contains("пожаловаться") || s.contains("пожалуйста замуть")
                || s.contains("замутьте") || s.contains("забаньте")
                || s.contains("можно бан") || s.contains("можно мут");
    }

    /**
     * Бытовой/нейтральный контекст, где слова «мама/папа/брат» не оскорбление.
     */
    private static boolean isSafeNeutralContext(String message) {
        if (message == null) return false;
        String s = message.toLowerCase(Locale.ROOT).replace('ё', 'е');
        String n = normalize(message);
        if (n.contains("ебал") || n.contains("ебат") || n.contains("хуй") || n.contains("пизд")
                || n.contains("шлюх") || n.contains("бляд") || n.contains("сука")
                || n.contains("motherfuck") || n.contains("whore") || n.contains("bitch")) {
            return false;
        }
        return s.contains("моя мама") || s.contains("мой папа") || s.contains("мой отец")
                || s.contains("моя семья") || s.contains("у меня мама") || s.contains("у меня папа")
                || s.contains("мама сказала") || s.contains("папа сказал")
                || s.contains("мама пришла") || s.contains("позвонил") || s.contains("позвони")
                || s.contains("мать природа") || s.contains("божья матер") || s.contains("богородиц")
                || s.contains("братья и сестры") || s.contains("братцы")
                || s.contains("сестринский") || s.contains("материнский капитал")
                || s.contains("день матери") || s.contains("день отца")
                || s.contains("бабушка печет") || s.contains("к бабушке")
                || s.contains("с мамой") || s.contains("с папой")
                || s.contains("для мамы") || s.contains("для папы")
                || s.contains("маме подарок") || s.contains("папе подарок");
    }

    private static boolean isHarmlessShortChat(String low) {
        if (low == null) return true;
        String s = low.trim();
        if (s.length() <= 2) return true;
        return s.equals("ок") || s.equals("ok") || s.equals("да") || s.equals("нет")
                || s.equals("лол") || s.equals("кек") || s.equals("афк") || s.equals("afk")
                || s.equals("пп") || s.equals("спс") || s.equals("спасибо") || s.equals("пожалуйста")
                || s.equals("привет") || s.equals("ку") || s.equals("хай") || s.equals("hi")
                || s.equals("hello") || s.equals("gg") || s.equals("wp") || s.equals("ez")
                || s.equals("+") || s.equals("-") || s.equals("?") || s.equals("...")
                || s.equals("хз") || s.equals("неа") || s.equals("угу") || s.equals("ага");
    }

    /**
     * Единая классификация: family (1.2) всегда важнее normal (1.1).
     * «сукин сын», «ебал мать» и т.п. не должны уходить как 1.1.
     */
    private static String classifyChatViolation(String message) {
        if (message == null || message.isEmpty()) return null;
        if (isQuotedOrReportContext(message)) return null;
        if (isSafeNeutralContext(message)) return null;

        boolean family = isFamilyInsult(message);
        boolean insult = isInsult(message);

        if (family) {
            return "family";
        }
        // Обычный мат/оск, но в тексте есть родные → 1.2, не 1.1
        if (insult && hasFamilyOffenseSignal(message)) {
            return "family";
        }
        if (insult) {
            return "normal";
        }
        return null;
    }

    /**
     * Признаки оск.род (для апгрейда 1.1 → 1.2).
     * «брат» как сленг не считаем.
     */
    private static boolean hasFamilyOffenseSignal(String message) {
        java.util.List<String> tokens = insultTokens(message);
        for (String tok : tokens) {
            if (tok == null || tok.length() < 3) continue;
            if (tok.equals("мать") || tok.equals("матерь") || tok.equals("мама") || tok.equals("мамка")
                    || tok.equals("мамаша") || tok.equals("мамочка") || tok.equals("матушка")
                    || tok.equals("отец") || tok.equals("батя") || tok.equals("батька")
                    || tok.equals("папа") || tok.equals("папка") || tok.equals("папаша")
                    || tok.equals("сестра") || tok.equals("сеструха") || tok.equals("сестренка")
                    || tok.equals("бабка") || tok.equals("бабушка") || tok.equals("бабуля")
                    || tok.equals("дед") || tok.equals("дедушка") || tok.equals("тетка") || tok.equals("тетя")
                    || tok.equals("дядя") || tok.equals("жена") || tok.equals("дочь") || tok.equals("дочка")
                    || tok.equals("родители") || tok.equals("родня") || tok.equals("семья")
                    || tok.equals("маму") || tok.equals("мамулю") || tok.equals("отца") || tok.equals("папу")
                    || tok.equals("сестру") || tok.equals("жену") || tok.equals("сына")
                    || tok.equals("mom") || tok.equals("mum") || tok.equals("mother") || tok.equals("dad")
                    || tok.equals("daddy") || tok.equals("father") || tok.equals("sister")
                    || tok.equals("grandma") || tok.equals("grandpa") || tok.equals("parents")
                    || tok.equals("mama") || tok.equals("mamka") || tok.equals("batya") || tok.equals("papa")) {
                return true;
            }
            if (tok.equals("сын") || tok.equals("сынок") || tok.equals("сынишка")
                    || tok.equals("syn") || tok.equals("synok") || tok.equals("son")) {
                return true;
            }
            if (tok.startsWith("сукин") || tok.startsWith("блядин") || tok.startsWith("шлюхин")
                    || tok.startsWith("sukin") || tok.startsWith("blyadin") || tok.startsWith("shlyuhin")) {
                return true;
            }
            if (FAMILY_STEM_NORM != null) {
                for (String stem : FAMILY_STEM_NORM) {
                    if (stem != null && stem.length() >= 5 && tok.contains(stem)) {
                        return true;
                    }
                }
            }
        }
        String n = normalize(message);
        if (n.contains("сукинсын") || n.contains("sukinsyn") || n.contains("motherfuck")
                || n.contains("мамоеб") || n.contains("ебалмат") || n.contains("ебалмам")) {
            return true;
        }
        return containsFamilyPhrase(tokens);
    }

    private static boolean isFamilyInsult(String message) {
        if (message == null || message.isEmpty()) return false;
        if (isSafeNeutralContext(message)) return false;

        java.util.List<String> tokens = insultTokens(message);
        java.util.List<String> words = insultWords(message, tokens);

        // 1) Кастомный *bl add2 — только точное слово (токен), без substring на коротких
        for (String t : tokens) {
            String nt = normalize(t);
            if (nt.length() < 3) continue;
            if (Configs.familyBlacklist.contains(nt)) {
                return true;
            }
        }
        String norm = normalize(message);
        for (String word : Configs.familyBlacklist) {
            String nw = normalize(word);
            // фразы из 2+ слов или длинные основы — contains; короткие — только exact token выше
            if (nw.length() >= 6 && norm.contains(nw)) {
                return true;
            }
        }

        // 2) Слитные конструкции «мамоеб», «ебалмат» и т.п. — только длинные однозначные стемы
        for (String w : words) {
            if (w.length() < 6) continue;
            for (String stem : FAMILY_STEM_NORM) {
                if (stem.length() >= 5 && w.contains(stem)) {
                    return true;
                }
            }
        }

        // 3) Готовые фразы / «сын + оскорбление» / окно родственник+глагол/предикат
        if (containsFamilyPhrase(tokens)) {
            return true;
        }
        if (containsSonInsult(tokens)) {
            return true;
        }
        if (familyWindow(tokens)) {
            return true;
        }
        // 4) Родственник (не «брат») + любой явный оск в том же сообщении → 1.2
        if (hasFamilyOffenseSignal(message) && isBuiltInInsult(message)) {
            return true;
        }
        return false;
    }

    /** «сын/сынок/сынишка + второе оскорбительное слово» → оск.род */
    private static boolean containsSonInsult(java.util.List<String> tokens) {
        for (int i = 0; i + 1 < tokens.size(); i++) {
            String a = tokens.get(i);
            if (!a.equals("сын") && !a.equals("сынок") && !a.equals("сынишка")
                    && !a.equals("syn") && !a.equals("synok") && !a.equals("son")) {
                continue;
            }
            String b = tokens.get(i + 1);
            if (b.length() < 3) continue;
            if (FAM_SON_SECOND.contains(b) || FAM_LOW_NOM.contains(b) || FAM_PRED_NOM.contains(b)) {
                return true;
            }
            // корень внутри слова: пидорасины, хуйни, блядина, ебаной…
            if (b.contains("шлюх") || b.contains("бляд") || b.contains("хуй")
                    || b.contains("сук") || b.contains("шалав") || b.contains("мраз")
                    || b.contains("пидор") || b.contains("пидар") || b.contains("педик")
                    || b.contains("гандон") || b.contains("хуес") || b.contains("ебан")
                    || b.contains("уебок") || b.contains("мудак") || b.contains("тварь")
                    || b.contains("гнид") || b.contains("падл") || b.contains("чмо")
                    || b.contains("shlyuh") || b.contains("blyad") || b.contains("huy")
                    || b.contains("pidor") || b.contains("pidar") || b.contains("whore")
                    || b.contains("bitch") || b.contains("slut") || b.contains("fag")) {
                return true;
            }
            // второе слово само по себе оск → тоже 1.2
            if (isBuiltInInsult(b)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsFamilyPhrase(java.util.List<String> tokens) {
        for (int n = 2; n <= FAMILY_PHRASE_MAX; n++) {
            for (int i = 0; i + n <= tokens.size(); i++) {
                if (FAMILY_PHRASE_SET.contains(String.join(" ", tokens.subList(i, i + n)))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean tokenIn(java.util.List<String> tk, int idx, Set<String> set) {
        return idx >= 0 && idx < tk.size() && set.contains(tk.get(idx));
    }

    /** Родственник рядом с глаголом, сказуемым или угрозой. */
    private static boolean familyWindow(java.util.List<String> tk) {
        int n = tk.size();
        for (int i = 0; i < n; i++) {
            String rel = tk.get(i);
            if (!FAM_REL.contains(rel)) {
                continue;
            }
            // «моя/мой/наши» рядом — бытовой контекст, не оск.род
            if (tokenIn(tk, i - 1, FAM_MY) || tokenIn(tk, i + 1, FAM_MY)
                    || tokenIn(tk, i - 2, FAM_MY) || tokenIn(tk, i + 2, FAM_MY)) {
                continue;
            }
            boolean poss = tokenIn(tk, i - 1, FAM_POSS) || tokenIn(tk, i - 2, FAM_POSS)
                    || tokenIn(tk, i + 1, FAM_POSS) || tokenIn(tk, i + 2, FAM_POSS);
            boolean acc = FAM_REL_ACC.contains(rel);

            // сильный глагол (ебал/убил…) только вплотную и с «твою» или вин. падежом
            for (int j = Math.max(0, i - 3); j <= Math.min(n - 1, i + 3); j++) {
                if (j == i) continue;
                String w = tk.get(j);
                int dist = Math.abs(j - i);
                if (FAM_VERB_STRONG.contains(w) && dist <= 2 && (poss || acc)) {
                    return true;
                }
                if (poss && dist <= 2 && FAM_VERB_SUBJECT.contains(w)) {
                    return true;
                }
                if (poss && acc && dist <= 2 && FAM_VERB_OBJECT.contains(w)) {
                    return true;
                }
            }

            // «мать шлюха» / «твоя мать дура»
            if (FAM_REL_NOM.contains(rel)) {
                int j = i + 1;
                int skipped = 0;
                boolean possSkipped = false;
                while (j < n && skipped < 2 && FAM_SKIP.contains(tk.get(j))) {
                    possSkipped |= FAM_POSS.contains(tk.get(j));
                    j++;
                    skipped++;
                }
                if (j < n) {
                    String w = tk.get(j);
                    // оскорбительное сказуемое сразу после родственника
                    if (FAM_LOW_NOM.contains(w) && w.length() >= 3) {
                        return true;
                    }
                    if ((poss || possSkipped) && FAM_PRED_NOM.contains(w) && w.length() >= 3) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isInsult(String message) {
        if (message == null || message.isEmpty()) return false;
        if (isSafeNeutralContext(message)) return false;
        if (isQuotedOrReportContext(message)) return false;

        // built-in list (exact / stem / phrase)
        if (isBuiltInInsult(message)) {
            return true;
        }
        // custom *bl — точный токен; длинные фразы через contains
        java.util.List<String> tokens = insultTokens(message);
        for (String tok : tokens) {
            String nt = normalize(tok);
            if (nt.length() < 3) continue;
            if (Configs.wordBlacklist.contains(nt)) {
                return true;
            }
        }
        String norm = normalize(message);
        for (String word : Configs.wordBlacklist) {
            String nw = normalize(word);
            if (nw.length() >= 6 && norm.contains(nw)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSpam(String player, String message, long now) {
        if (message == null) return false;
        String msg = message.trim();
        if (msg.length() < SPAM_MIN_MSG_LEN) return false;
        // короткие нейтральные реплики не считаем спамом
        String low = msg.toLowerCase(Locale.ROOT);
        if (isHarmlessShortChat(low)) return false;

        String key = player.toLowerCase(Locale.ROOT);
        Deque<String> deque = recentMessages.computeIfAbsent(key, k -> new ArrayDeque<>());
        String entry = now + "|" + msg;
        deque.addLast(entry);
        while (!deque.isEmpty()) {
            String first = deque.peekFirst();
            long ts = Long.parseLong(first.substring(0, first.indexOf('|')));
            if (now - ts > SPAM_WINDOW_MS) {
                deque.pollFirst();
            } else {
                break;
            }
        }
        // считаем одинаковые подряд с конца
        int count = 0;
        String lastMsg = null;
        for (String e : deque) {
            String m = e.substring(e.indexOf('|') + 1);
            if (lastMsg == null || lastMsg.equals(m)) {
                count++;
                lastMsg = m;
            } else {
                count = 1;
                lastMsg = m;
            }
        }
        int need = msg.length() >= 12 ? SPAM_REPEAT_COUNT_LONG : SPAM_REPEAT_COUNT;
        if (count >= need && lastMsg != null && lastMsg.equals(msg)) {
            deque.clear();
            return true;
        }
        return false;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replaceAll("[^a-zа-я0-9]", "");
    }

    private static void confirmAndMute(String player, String severity, String chatText, MinecraftClient mc) {
        if (!Configs.chatCheckerEnabled || mc.player == null || mc.getNetworkHandler() == null) {
            return;
        }
        if (AutoBan.isOnCommandCooldown()) {
            return;
        }
        if (player.equalsIgnoreCase(mc.player.getName().getString())) {
            return;
        }
        if (Configs.whitelist.contains(player.toLowerCase(Locale.ROOT))) {
            return;
        }

        String canonical = findOnlinePlayerName(player);
        if (canonical == null) {
            return;
        }

        long now = System.currentTimeMillis();
        // Глобальный антиспам команд (2 сек), без блокировки конкретного игрока
        if (now - lastMuteSentAt < MIN_MUTE_INTERVAL_MS) {
            return;
        }
        lastMuteSentAt = now;

        String duration;
        String reason;
        String categoryLabel;
        if ("family".equals(severity)) {
            duration = "30мин";
            reason = "1.2";
            categoryLabel = "оск.род";
        } else if ("spam".equals(severity)) {
            duration = "10мин";
            reason = "1.3";
            categoryLabel = "спам";
        } else {
            duration = "10мин";
            reason = "1.1";
            categoryLabel = "оск";
        }

        // Модеров: за оск.род — ровно 2часа, за остальное — ×3
        boolean mod = isModerator(canonical);
        if (mod) {
            if ("family".equals(severity)) {
                duration = "2часа";
            } else {
                duration = multiplyDuration(duration, 3);
            }
        }

        String command = "/mute " + canonical + " " + duration + " " + reason;
        Configs.mutesIssued++;
        ActionLog.addMute(canonical, chatText, reason, categoryLabel);
        playerCooldownUntil.put(canonical.toLowerCase(Locale.ROOT), System.currentTimeMillis() + MUTE_REPEAT_COOLDOWN_MS);
        // очередь (если включена) + откат при отказе сервера
        AutoBan.enqueueModeration(command, "mute", canonical, true, false);
    }

    /** Умножает длительность вида "10мин" / "30мин" / "3дня" на коэффициент. */
    private static String multiplyDuration(String duration, int factor) {
        if (duration == null || duration.isEmpty() || factor <= 1) {
            return duration;
        }
        // вытаскиваем число в начале
        int i = 0;
        while (i < duration.length() && Character.isDigit(duration.charAt(i))) {
            i++;
        }
        if (i == 0) {
            return duration;
        }
        try {
            int value = Integer.parseInt(duration.substring(0, i));
            String unit = duration.substring(i);
            return (value * factor) + unit;
        } catch (NumberFormatException e) {
            return duration;
        }
    }

    private static boolean isOnCooldown(String player) {
        Long until = playerCooldownUntil.get(player.toLowerCase(Locale.ROOT));
        return until != null && System.currentTimeMillis() < until;
    }

    private static String findOnlinePlayerName(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null || name == null) return null;
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            if (entry.getProfile() == null || entry.getProfile().getName() == null) continue;
            String n = entry.getProfile().getName();
            if (n.equalsIgnoreCase(name)) {
                return n;
            }
        }
        return null; // только онлайн
    }

    /**
     * Проверка модератора — как в AutoBanScreen / AutoBan,
     * через обход getPlayerList() (без getPlayerListEntry(String)).
     */
    private static boolean isModerator(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null || name == null) return false;
        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            if (entry.getProfile() == null || entry.getProfile().getName() == null) {
                continue;
            }
            if (!entry.getProfile().getName().equalsIgnoreCase(name)) {
                continue;
            }
            Text display = entry.getDisplayName();
            if (display != null) {
                String lowerDisplay = display.getString().toLowerCase(Locale.ROOT);
                if (lowerDisplay.contains("ᴍᴏᴅᴇʀ")
                        || lowerDisplay.contains("модер")
                        || lowerDisplay.contains("moder")
                        || lowerDisplay.contains("мгрд")
                        || lowerDisplay.contains("admin")
                        || lowerDisplay.contains("админ")
                        || lowerDisplay.contains("helper")
                        || lowerDisplay.contains("хелпер")
                        || lowerDisplay.contains("куратор")
                        || lowerDisplay.contains("staff")
                        || isBoldStyled(display)) {
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    private static boolean isBoldStyled(Text text) {
        if (text == null) return false;
        try {
            if (text.getStyle() != null && text.getStyle().isBold()) return true;
            for (Text child : text.getSiblings()) {
                if (isBoldStyled(child)) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static Line parseLine(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String plain = raw
                .replaceAll("§.", "")
                .replace("\u200b", "")
                .replace("\u200c", "")
                .replace("\u200d", "")
                .replace("\ufeff", "")
                .trim();
        if (plain.isEmpty() || isSystemOrLocalMessage(plain)) {
            return null;
        }

        // 1) Точный путь: ник из tab-list ТОЛЬКО в префиксе до стрелки
        Line byOnline = parseByOnlinePlayers(plain);
        if (byOnline != null && isValidChatBody(byOnline.message)) {
            return byOnline;
        }

        // 2) Строгий regex: Nick [Rank] (n) → message  (ник обязан быть онлайн)
        Matcher m = SERVER_CHAT_PATTERN.matcher(plain);
        if (m.find()) {
            String player = m.group(1);
            String msg = cap(stripLeadingSep(m.group(2).trim()));
            if (isPlayerOnline(player) && isValidChatBody(msg)) {
                // требуем, чтобы перед ником не было длинного «чужого» текста-сообщения
                int nickAt = plain.toLowerCase(Locale.ROOT).indexOf(player.toLowerCase(Locale.ROOT));
                if (nickAt >= 0 && nickAt < plain.length() / 2) {
                    return new Line(player, msg);
                }
            }
        }

        // 3) Vanilla <Nick> message
        m = VANILLA_ANGLE.matcher(plain);
        if (m.find()) {
            String player = m.group(1);
            String msg = cap(m.group(2).trim());
            if (isPlayerOnline(player) && isValidChatBody(msg)) {
                return new Line(player, msg);
            }
        }

        // COLON_CHAT и LOOSE отключены — слишком много ложных спикеров
        return null;
    }


    /** Убирает ведущую стрелку/мусор перед текстом сообщения. */
    private static String stripLeadingSep(String s) {
        if (s == null || s.isEmpty()) return s;
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c) || (c >= 'а' && c <= 'я') || (c >= 'А' && c <= 'Я') || c == 'ё' || c == 'Ё') {
                break;
            }
            if (c == ' ' || c == '\t' || "➔➜→»▸▶>•·⋅".indexOf(c) >= 0 || c == '-' || c == ':' || c == '>') {
                i++;
                continue;
            }
            if (!Character.isLetter(c) && !Character.isDigit(c) && c != '_') {
                i++;
                continue;
            }
            break;
        }
        return s.substring(i).trim();
    }

    /** Тело сообщения пригодно для модерации (не команда, не пустышка). */
    private static boolean isValidChatBody(String msg) {
        if (msg == null) return false;
        String s = msg.trim();
        if (s.length() < 1 || s.length() > 256) return false;
        if (s.startsWith("/") || s.startsWith("*") || s.startsWith("!")) return false;
        // только цифры / один символ — не модерируем
        if (s.matches("\\d+") || s.matches("[,.\\-_=+]+")) return false;
        if (isSystemOrLocalMessage(s)) return false;
        return true;
    }

    /**
     * Спикер ищется ТОЛЬКО слева от стрелки/разделителя.
     * Ники внутри текста сообщения (после →) игнорируются.
     * Требуется уверенный score (ник + ранг рядом со стрелкой).
     */
    private static Line parseByOnlinePlayers(String plain) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) return null;

        int sep = findMessageSeparator(plain);
        if (sep < 0) {
            return null; // без явной стрелки не угадываем
        }
        String head = plain.substring(0, sep);
        String body = stripLeadingSep(plain.substring(sep + 1).trim());
        if (!isValidChatBody(body)) {
            return null;
        }

        String lowerHead = head.toLowerCase(Locale.ROOT);
        String bestName = null;
        int bestScore = -1;

        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            if (entry.getProfile() == null || entry.getProfile().getName() == null) continue;
            String name = entry.getProfile().getName();
            if (name.length() < 3 || name.length() > 16) continue;
            String lowerName = name.toLowerCase(Locale.ROOT);

            int found = lowerHead.lastIndexOf(lowerName); // ближе к стрелке
            if (found < 0) continue;
            boolean leftOk = found == 0 || !isNameChar(lowerHead.charAt(found - 1));
            int end = found + lowerName.length();
            boolean rightOk = end >= lowerHead.length() || !isNameChar(lowerHead.charAt(end));
            if (!leftOk || !rightOk) continue;

            int score = 10; // базовый: ник найден словом в head
            String after = head.substring(end);
            if (after.matches("(?s)\\s*\\[[^\\]]{0,40}\\].*")) score += 8;
            if (after.matches("(?s)\\s*\\[[^\\]]{0,40}\\]\\s*\\([^)]{0,16}\\).*")) score += 4;
            // чем ближе ник к стрелке — тем выше
            score += Math.min(20, found / 2);
            // ник в самом начале head (после возможных [префикс])
            if (found <= 12) score += 3;

            if (score > bestScore) {
                bestScore = score;
                bestName = name;
            }
        }

        // порог уверенности: без ранга/позиции не принимаем
        if (bestName == null || bestScore < 18) {
            return null;
        }
        return new Line(bestName, cap(body));
    }

    /**
     * Позиция разделителя сообщения (→ ➜ ➔ » и т.п.).
     * Ищем последний подходящий символ — текст после него = сообщение.
     */
    private static int findMessageSeparator(String plain) {
        int last = -1;
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (c == '\u2794' || c == '\u279C' || c == '\u2192' || c == '\u00BB'
                    || c == '\u25B8' || c == '\u25B6' || c == '\u25BA') {
                last = i;
            }
        }
        // если юникод-стрелок нет — ищем " ] (N) X " паттерн через regex
        if (last < 0) {
            Matcher m = Pattern.compile("\\]\\s*\\([^)]*\\)\\s*(\\S)\\s+").matcher(plain);
            if (m.find()) {
                return m.start(1);
            }
            m = Pattern.compile("\\]\\s*(\\S)\\s+").matcher(plain);
            // берём последнее ] перед коротким разделителем
            int pos = -1;
            while (m.find()) {
                pos = m.start(1);
            }
            if (pos >= 0) last = pos;
        }
        return last;
    }

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_'
                || (c >= 'A' && c <= 'Z');
    }

    private static String cap(String text) {
        if (text == null || text.length() <= 200) {
            return text;
        }
        return text.substring(0, 200);
    }

    private static void chat(String message) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("§8[§bChatChecker§8] §7" + message), false);
        }
    }

    private static class Line {
        final String player;
        final String message;

        Line(String player, String message) {
            this.player = player;
            this.message = message;
        }
    }
}
