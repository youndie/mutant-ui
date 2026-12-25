package io.github.youndie.mutant.sample.morph

/**
 * The words of the morph's stage, in both languages. Apart from `SampleStrings`, which holds one of these, because the
 * Android host compiles this folder and nothing else of the sample.
 */
class MorphWords(
    russian: Boolean,
) {
    private val t = { en: String, ru: String -> if (russian) ru else en }

    val play = t("Play", "Играть")
    val rename = t("Rename", "Переименовать")
    val share = t("Share", "Поделиться")
    val erase = t("Erase", "Стереть")
    val record = t("Record", "Записать")
    val reset = t("Reset", "Сбросить")
    val newRecording = t("New recording", "Новая запись")
    val search = t("SEARCH", "ПОИСК")
    val findRecording = t("Find a recording", "Найти запись")
    val clear = t("Clear", "Очистить")
    val untitled = t("Untitled No. 3", "Без подписи №3")
    val sideA = t("Side A · 46 min", "Сторона A · 46 мин")
    val name = t("Name", "Имя")

    val themeEfir = t("On air", "Эфир")
    val themeKopiya = t("Copy", "Копия")
    val reduceMotion = t("Reduce motion", "Без движения")
    val rightToLeft = t("Right to left", "Справа налево")

    val drag = t("Drag one body to the other and away", "Подведите одно тело к другому и отведите")
    val spacing = t("SPACING, DP", "ЗАЗОР ГРУППЫ, DP")
    val rowGap = t("GAP OF THE ROW, DP", "ПРОМЕЖУТОК РЯДА, DP")

    val same = t("Two alike", "Одинаковые")
    val card = t("With a card", "С карточкой")
    val outlined = t("With an outline", "С контурной")
    val fab = t("With a round one", "С круглой")
    val loading = t("At work", "В работе")
    val error = t("In error", "С ошибкой")
    val disabled = t("Disabled", "Выключена")
}
