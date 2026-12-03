package com.example.data.payload

import com.example.data.model.AppLanguage
import com.example.data.model.CropInfo
import com.example.data.model.MedicineInfo
import com.example.data.model.PayloadBundle
import com.example.data.model.SeedInfo
import java.text.NumberFormat
import java.util.Locale

class LocalizationHelper(private val payload: PayloadBundle) {

    private val gujRunRegex = Regex("[\\u0A80-\\u0AFF]+(?:(?:[ \\-]|\\.(?=[\\u0A80-\\u0AFF]))[\\u0A80-\\u0AFF]+)*")
    private val gujWordRegex = Regex("[\\u0A80-\\u0AFF]+")

    fun x(key: String, lang: AppLanguage): String {
        val list = payload.t3[key] ?: return key
        val idx = when (lang) {
            AppLanguage.GU -> 0
            AppLanguage.HI -> 1
            AppLanguage.EN -> 2
        }
        return list.getOrElse(idx) { list.firstOrNull() ?: key }
    }

    fun l3(lang: AppLanguage, gu: String, hi: String, en: String): String = when (lang) {
        AppLanguage.GU -> gu
        AppLanguage.HI -> hi
        AppLanguage.EN -> en
    }

    fun tr(text: String, lang: AppLanguage): String {
        if (text.isEmpty() || lang == AppLanguage.GU) return text
        val dict = payload.tr[lang.code].orEmpty()
        val out = gujRunRegex.replace(text) { match ->
            trRun(match.value, dict, lang)
        }
        return if (lang == AppLanguage.EN) {
            out.replace(Regex("([A-Za-z][A-Za-z ]*[A-Za-z]) \\(\\1\\)"), "$1")
                .replace(Regex("\\(([A-Za-z ]+) / \\1\\)"), "($1)")
        } else {
            out
        }
    }

    private fun trRun(run: String, dict: Map<String, String>, lang: AppLanguage): String {
        dict[run]?.let { return xl(it, run, lang) }
        val words = run.split(' ')
        val out = mutableListOf<String>()
        var i = 0
        while (i < words.size) {
            var hit = false
            val maxJ = minOf(words.size, i + 6)
            for (j in maxJ downTo (i + 2)) {
                val phrase = words.subList(i, j).joinToString(" ")
                val found = dict[phrase]
                if (found != null) {
                    out.add(xl(found, phrase, lang))
                    i = j
                    hit = true
                    break
                }
            }
            if (!hit) {
                out.add(trToken(words[i], dict, lang))
                i++
            }
        }
        return out.joinToString(" ")
    }

    private fun trToken(token: String, dict: Map<String, String>, lang: AppLanguage): String {
        dict[token]?.let { return xl(it, token, lang) }
        return gujWordRegex.replace(token) { m ->
            val piece = m.value
            val found = dict[piece]
            if (found != null) {
                xl(found, piece, lang)
            } else if (lang == AppLanguage.HI) {
                g2d(piece)
            } else {
                piece
            }
        }
    }

    private fun xl(translated: String, original: String, lang: AppLanguage): String =
        if (translated.isEmpty() && lang == AppLanguage.HI) g2d(original) else translated

    fun g2d(s: String): String = buildString(s.length) {
        for (ch in s) {
            if (ch.code in 0x0A81..0x0AEF) {
                append((ch.code - 384).toChar())
            } else {
                append(ch)
            }
        }
    }

    fun cropDisplayName(crop: CropInfo, lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> crop.nameGu
        AppLanguage.HI -> crop.nameHi.ifBlank { tr(crop.nameGu, lang) }
        AppLanguage.EN -> crop.nameEn
    }

    fun localizedSeed(crop: CropInfo, lang: AppLanguage): SeedInfo {
        val s = crop.seed
        return when (lang) {
            AppLanguage.GU -> s
            AppLanguage.HI -> s.copy(
                seedGuj = s.seedHin.ifBlank { tr(s.seedGuj, lang) },
                lookGuj = s.lookHin.ifBlank { tr(s.lookGuj, lang) },
                methodGuj = s.methodHin.ifBlank { tr(s.methodGuj, lang) },
                seasonGuj = tr(s.seasonGuj, lang),
                careGuj = tr(s.careGuj, lang),
                harvest = tr(s.harvest, lang),
                rate = tr(s.rate, lang),
                germ = tr(s.germ, lang),
                special = tr(s.special, lang)
            )
            AppLanguage.EN -> s.copy(
                seedGuj = "${crop.nameEn} seed",
                lookGuj = tr(s.lookGuj, lang),
                methodGuj = tr(s.methodGuj, lang),
                seasonGuj = tr(s.seasonGuj, lang),
                careGuj = tr(s.careGuj, lang),
                harvest = tr(s.harvest, lang),
                rate = tr(s.rate, lang),
                germ = tr(s.germ, lang),
                special = tr(s.special, lang)
            )
        }
    }

    fun medicineDisplayName(med: MedicineInfo, lang: AppLanguage): String = when (lang) {
        AppLanguage.GU -> med.nameGu
        AppLanguage.HI -> tr(med.nameGu, lang)
        AppLanguage.EN -> {
            val trimmed = med.nameEn.replace(Regex("\\s+(?=[\\d(]).*$"), "")
            if (trimmed.isNotBlank() && trimmed != med.nameEn) trimmed else tr(med.typeGu, lang)
        }
    }

    fun categoryLabel(categoryKey: String, lang: AppLanguage): String {
        val gu = AppCatalogConstants.CATEGORY_LABEL_GU[categoryKey] ?: categoryKey
        return tr(gu, lang)
    }

    companion object {
        private val indianNumberFormat = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
        }

        fun formatInr(amount: Double): String = indianNumberFormat.format(kotlin.math.round(amount).toLong())
        fun formatInr(amount: Int): String = indianNumberFormat.format(amount.toLong())
    }
}
