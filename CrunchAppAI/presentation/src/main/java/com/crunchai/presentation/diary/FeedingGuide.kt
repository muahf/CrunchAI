package com.crunchai.presentation.diary

import com.example.crunchai.domain.model.Anomaly
import com.example.crunchai.domain.model.AnomalyType
import com.example.crunchai.domain.model.Meal
import com.example.crunchai.domain.model.Species
import kotlin.math.roundToInt

/** Индекс спокойствия в модели — 1..10, в части старых данных — 0..100. */
internal fun calmScoreTen(calmIndex: Int): Float = if (calmIndex > 10) calmIndex / 10f else calmIndex.toFloat()

internal fun isCalmMeal(calmIndex: Int): Boolean = calmScoreTen(calmIndex) >= 7f

/** Образ жизни задаёт расход: лежебока сжигает меньше, активный — больше. */
enum class PetLifestyle { RESTFUL, TYPICAL, ACTIVE }

fun mealPaceNote(
    calmIndex: Int,
    heardPurr: Boolean,
): String {
    val calm = isCalmMeal(calmIndex)
    return when {
        !calm && heardPurr ->
            "Ест быстро и мурлычет: корм нравится, питомец не напряжён. Спешка здесь не проблема."
        !calm ->
            "Ест быстро: так бывает от голода или спешки. Само по себе это не значит, что что-то не так."
        heardPurr ->
            "Ест спокойно и мурлычет: корм нравится, без признаков стресса."
        else ->
            "Ест спокойно: темп ровный, без признаков спешки."
    }
}

/**
 * Грубая порция сухого корма в сутки, чтобы держать вес.
 * Кошка: лежебока ~9 г/кг, обычная ~12, активная ~16 (при ~4 ккал/г).
 * Собака: ~20 / 27 / 35 г на кг.
 */
fun portionGuideText(
    species: Species?,
    weightKg: Double?,
    bodyScore: Int?,
    meals: List<Meal>,
    anomalies: List<Anomaly>,
    heardPurr: Boolean,
    activeSounds: Boolean,
    lifestyle: PetLifestyle = PetLifestyle.TYPICAL,
): String {
    if (weightKg == null || weightKg <= 0.0) {
        return "Чтобы назвать порцию в граммах, укажите вес в профиле питомца. Это ориентир, не назначение врача."
    }
    val eatsFast = meals.isNotEmpty() && meals.count { !isCalmMeal(it.calmIndex) } * 2 >= meals.size
    val coughs = anomalies.any { it.type == AnomalyType.COUGH }
    val gramsPerKg = gramsPerKg(species, bodyScore, lifestyle)
    val grams = (weightKg * gramsPerKg).roundToInt().coerceAtLeast(1)
    val who =
        when (species) {
            Species.CAT -> "кошки"
            Species.DOG -> "собаки"
            else -> "питомца"
        }
    val lifestyleNote =
        when (lifestyle) {
            PetLifestyle.RESTFUL ->
                "Лежебока тратит меньше энергии, поэтому порция ниже обычной."
            PetLifestyle.TYPICAL ->
                "Обычный домашний ритм: середина между диваном и прогулками."
            PetLifestyle.ACTIVE ->
                "Активный питомец сжигает больше, поэтому порция выше."
        }
    val behavior =
        when {
            eatsFast && heardPurr ->
                "Ест быстро и мурлычет — это удовольствие от еды, не повод урезать норму."
            eatsFast && lifestyle == PetLifestyle.RESTFUL ->
                "Ест быстро, но образ жизни спокойный: лишние граммы легче откладываются."
            coughs ->
                "Кашель на граммы почти не влияет. Если он повторяется, темп еды лучше показать врачу."
            activeSounds && lifestyle == PetLifestyle.RESTFUL ->
                "По звукам день был оживлённее, чем «лежебока». Если так бывает часто, выберите «Активный»."
            else ->
                "Темп недавних приёмов учтён отдельно от расхода за день."
        }
    val gramsNote = "Ориентир сухого корма для $who около $grams г в день (примерно ${gramsPerKg.toInt()} г на кг)."
    return "$gramsNote $lifestyleNote $behavior Это не назначение врача."
}

private fun gramsPerKg(
    species: Species?,
    bodyScore: Int?,
    lifestyle: PetLifestyle,
): Double {
    val cat = species != Species.DOG
    var perKg =
        when (lifestyle) {
            PetLifestyle.RESTFUL -> if (cat) 9.0 else 20.0
            PetLifestyle.TYPICAL -> if (cat) 12.0 else 27.0
            PetLifestyle.ACTIVE -> if (cat) 16.0 else 35.0
        }
    if (bodyScore != null && bodyScore >= 7) perKg -= 2.0
    if (bodyScore != null && bodyScore <= 3) perKg += 2.0
    return perKg
}
