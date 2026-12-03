package com.example.domain.calculators

import com.example.data.model.AppLanguage
import com.example.data.model.LatLonPoint
import com.example.data.model.MedicineInfo
import com.example.data.model.PolygonMeasurement
import com.example.data.model.SprayAdvisoryResult
import com.example.data.model.SprayHourSlot
import com.example.data.model.SprayWindowBlock
import com.example.data.model.WeatherForecast
import com.example.data.payload.AutoCalendarCrop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

data class FertilizerResult(
    val acres: Double,
    val nKg: Double,
    val pKg: Double,
    val kKg: Double,
    val ureaKg: Double,
    val dapKg: Double,
    val mopKg: Double
)

data class InputPlanResult(
    val bigha: Double,
    val acres: Double,
    val seedQuantityText: String,
    val hasNpk: Boolean,
    val nKg: Double,
    val pKg: Double,
    val kKg: Double,
    val ureaKg: Double,
    val dapKg: Double,
    val mopKg: Double
)

data class SprayDoseResult(
    val medicineName: String,
    val dosageLabel: String,
    val perTankAmount: Double?,
    val totalAmount: Double?,
    val unit: String,
    val tankLitres: Double,
    val tankCount: Int,
    val safety: String,
    val waitDays: Int
)

data class DiseaseRiskResult(
    val score: Int,
    val levelIndex: Int, // 0 Low, 1 Medium, 2 High
    val reasonKeys: List<String>
)

data class IrrigationCalcResult(
    val totalLitres: Double,
    val cubicMeters: Double,
    val pumpHours: Double,
    val waterSavedPercent: Int
)

data class ProfitResult(
    val totalYieldKg: Double,
    val totalYieldQuintal: Double,
    val revenue: Double,
    val totalCost: Double,
    val netProfit: Double,
    val roiPercent: Double,
    val profitPerBigha: Double,
    val breakEvenPerQuintal: Double
)

data class TractorCostResult(
    val rentCost: Double,
    val dieselLitres: Double,
    val dieselCost: Double,
    val labourCost: Double,
    val totalCost: Double,
    val perHourCost: Double,
    val perBighaCost: Double?
)

data class KccLoanResult(
    val interestOnTime: Double,
    val interestLate: Double,
    val totalRepayOnTime: Double,
    val moneylenderInterest24: Double,
    val savingsVsMoneylender: Double
)

data class EmiResult(
    val monthlyEmi: Double,
    val totalPayable: Double,
    val totalInterest: Double
)

data class TankMixResult(
    val isCompatible: Boolean,
    val messageKey: String?
)

object FarmCalculators {

    fun calculateFertilizer(npkPerAcre: List<Int>, acres: Double): FertilizerResult {
        val safeAcres = if (acres > 0) acres else 1.0
        val n = npkPerAcre.getOrElse(0) { 0 } * safeAcres
        val p = npkPerAcre.getOrElse(1) { 0 } * safeAcres
        val k = npkPerAcre.getOrElse(2) { 0 } * safeAcres
        return FertilizerResult(
            acres = safeAcres,
            nKg = n,
            pKg = p,
            kKg = k,
            ureaKg = n * 2.17,
            dapKg = p * 2.17,
            mopKg = k * 1.67
        )
    }

    fun calculateInputPlan(
        seedRateText: String,
        bigha: Double,
        npkPerAcre: List<Int>?
    ): InputPlanResult {
        val safeBigha = if (bigha > 0) bigha else 1.0
        val ac = safeBigha * 0.4
        val seedQty = calculateSeedQuantityForAcres(seedRateText, ac).ifBlank { seedRateText }
        return if (npkPerAcre != null && npkPerAcre.size >= 3) {
            val n = npkPerAcre[0] * ac
            val p = npkPerAcre[1] * ac
            val k = npkPerAcre[2] * ac
            val dap = p / 0.46
            val urea = maxOf(0.0, n - dap * 0.18) / 0.46
            val mop = k / 0.6
            InputPlanResult(
                bigha = safeBigha,
                acres = ac,
                seedQuantityText = seedQty,
                hasNpk = true,
                nKg = n,
                pKg = p,
                kKg = k,
                ureaKg = urea,
                dapKg = dap,
                mopKg = mop
            )
        } else {
            InputPlanResult(
                bigha = safeBigha,
                acres = ac,
                seedQuantityText = seedQty,
                hasNpk = false,
                nKg = 0.0,
                pKg = 0.0,
                kKg = 0.0,
                ureaKg = 0.0,
                dapKg = 0.0,
                mopKg = 0.0
            )
        }
    }

    fun calculateSeedQuantityForAcres(rateText: String, acres: Double): String {
        val match = Regex("""([\d.]+)(?:-([\d.]+))?\s*(kg|g)/એકર""").find(rateText) ?: return ""
        val minVal = match.groupValues[1].toDoubleOrNull() ?: return ""
        val maxVal = match.groupValues[2].toDoubleOrNull() ?: minVal
        val unit = match.groupValues[3]
        fun fmt(x: Double): String {
            val total = x * acres
            return if (unit == "g" && total >= 1000.0) {
                String.format(java.util.Locale.US, "%.2f kg", total / 1000.0)
            } else if (total < 10.0) {
                String.format(java.util.Locale.US, "%.1f %s", total, unit)
            } else {
                "${total.roundToInt()} $unit"
            }
        }
        return if (maxVal != minVal) "${fmt(minVal)} – ${fmt(maxVal)}" else fmt(minVal)
    }

    fun calculateSprayDose(med: MedicineInfo, tankLitres: Double, tankCount: Int): SprayDoseResult {
        val safeL = if (tankLitres > 0) tankLitres else 15.0
        val safeCount = if (tankCount > 0) tankCount else 1
        val match = Regex("""^([\d.]+)\s*([a-zA-Z]+)""").find(med.dosage.trim())
        val perL = match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val unit = match?.groupValues?.getOrNull(2).orEmpty()
        return SprayDoseResult(
            medicineName = med.nameEn,
            dosageLabel = med.dosage,
            perTankAmount = perL?.let { it * safeL },
            totalAmount = perL?.let { it * safeL * safeCount },
            unit = unit,
            tankLitres = safeL,
            tankCount = safeCount,
            safety = med.safety,
            waitDays = med.waitDays
        )
    }

    fun calculateDiseaseRisk(tempC: Double, humidityPct: Double, rain3dMm: Double): DiseaseRiskResult {
        var score = 0
        val reasons = mutableListOf<String>()
        if (humidityPct >= 80) {
            score += 2
            reasons.add("ભેજ ખૂબ વધારે → ફૂગ/બ્લાઈટ")
        } else if (humidityPct >= 65) {
            score += 1
            reasons.add("ભેજ મધ્યમ-વધુ")
        }
        if (tempC in 20.0..30.0 && humidityPct >= 70) {
            score += 1
            reasons.add("ગરમ-ભેજવાળું હવામાન ફૂગ માટે અનુકૂળ")
        }
        if (rain3dMm >= 20) {
            score += 2
            reasons.add("વધુ વરસાદ → મૂળ સડો, માઈલ્ડ્યુ")
        } else if (rain3dMm > 0) {
            score += 1
            reasons.add("પાન ભીના રહે")
        }
        if (tempC >= 35 && humidityPct < 50) {
            score += 1
            reasons.add("ગરમ-સૂકું → થ્રિપ્સ, માઈટ્સ")
        }
        val level = when {
            score >= 5 -> 2
            score >= 3 -> 1
            else -> 0
        }
        return DiseaseRiskResult(score = score.coerceAtMost(7), levelIndex = level, reasonKeys = reasons)
    }

    fun calculateIrrigation(
        bigha: Double,
        depthCm: Double,
        pumpLitresPerMin: Double,
        methodFactor: Double
    ): IrrigationCalcResult {
        val safeB = if (bigha > 0) bigha else 1.0
        val safeD = if (depthCm > 0) depthCm else 5.0
        val safeP = if (pumpLitresPerMin > 0) pumpLitresPerMin else 300.0
        val f = if (methodFactor > 0) methodFactor else 1.0
        val litres = safeB * 1619.0 * safeD * 10.0 * f
        val hours = litres / (safeP * 60.0)
        val saved = if (f < 1.0) ((1.0 - f) * 100.0).roundToInt() else 0
        return IrrigationCalcResult(
            totalLitres = litres,
            cubicMeters = litres / 1000.0,
            pumpHours = hours,
            waterSavedPercent = saved
        )
    }

    fun calculateProfit(
        bigha: Double,
        yieldKgPerBigha: Double,
        pricePerQuintal: Double,
        costPerBigha: Double
    ): ProfitResult {
        val totalKg = bigha * yieldKgPerBigha
        val revenue = totalKg * pricePerQuintal / 100.0
        val cost = bigha * costPerBigha
        val net = revenue - cost
        val roi = if (cost > 0) (net / cost) * 100.0 else 0.0
        val breakEven = if (totalKg > 0) (cost / totalKg) * 100.0 else 0.0
        return ProfitResult(
            totalYieldKg = totalKg,
            totalYieldQuintal = totalKg / 100.0,
            revenue = revenue,
            totalCost = cost,
            netProfit = net,
            roiPercent = roi,
            profitPerBigha = if (bigha > 0) net / bigha else 0.0,
            breakEvenPerQuintal = breakEven
        )
    }

    fun calculateTractorCost(
        bigha: Double,
        hours: Double,
        rentPerHour: Double,
        dieselLitresPerHour: Double,
        dieselPricePerLitre: Double,
        labourCost: Double
    ): TractorCostResult {
        val rent = hours * rentPerHour
        val litres = hours * dieselLitresPerHour
        val diesel = litres * dieselPricePerLitre
        val total = rent + diesel + labourCost
        return TractorCostResult(
            rentCost = rent,
            dieselLitres = litres,
            dieselCost = diesel,
            labourCost = labourCost,
            totalCost = total,
            perHourCost = if (hours > 0) total / hours else 0.0,
            perBighaCost = if (bigha > 0) total / bigha else null
        )
    }

    fun calculateKccLoan(
        amount: Double,
        months: Double,
        interestPct: Double,
        promptRebatePct: Double
    ): KccLoanResult {
        val effectiveRate = (interestPct - promptRebatePct).coerceAtLeast(0.0)
        val ie = amount * effectiveRate / 100.0 * months / 12.0
        val it = amount * interestPct / 100.0 * months / 12.0
        val isMoneylender = amount * 24.0 / 100.0 * months / 12.0
        return KccLoanResult(
            interestOnTime = ie,
            interestLate = it,
            totalRepayOnTime = amount + ie,
            moneylenderInterest24 = isMoneylender,
            savingsVsMoneylender = isMoneylender - ie
        )
    }

    fun calculatePmfbyPremium(sumInsured: Double, ratePercent: Double): Double =
        sumInsured * ratePercent / 100.0

    fun calculateEmi(principal: Double, annualRatePct: Double, months: Int): EmiResult {
        val n = months.coerceAtLeast(1)
        val r = annualRatePct / 1200.0
        val emi = if (r > 0) {
            principal * r * (1.0 + r).pow(n) / ((1.0 + r).pow(n) - 1.0)
        } else {
            principal / n
        }
        val total = emi * n
        return EmiResult(
            monthlyEmi = emi,
            totalPayable = total,
            totalInterest = total - principal
        )
    }

    private data class MedFlags(
        val bio: Boolean,
        val chem: Boolean,
        val herb: Boolean,
        val pf: Boolean,
        val sulphur: Boolean,
        val oilOrEc: Boolean,
        val copper: Boolean,
        val calcium: Boolean,
        val phosphate: Boolean,
        val fert: Boolean
    )

    private fun classifyMedicine(m: MedicineInfo): MedFlags {
        val t = m.typeGu
        val n = m.nameEn
        return MedFlags(
            bio = t in listOf("જૈવિક", "જૈવિક ફૂગનાશક", "જૈવિક ખાતર"),
            chem = t in listOf("કીટકનાશક", "ફૂગનાશક", "કોમ્બો", "નીંદણનાશક"),
            herb = t == "નીંદણનાશક",
            pf = t in listOf("કીટકનાશક", "ફૂગનાશક", "કોમ્બો"),
            sulphur = n.contains("Sulphur", ignoreCase = true),
            oilOrEc = Regex("( EC|Oil)", RegexOption.IGNORE_CASE).containsMatchIn(n),
            copper = n.contains("Copper", ignoreCase = true),
            calcium = n.contains("Calcium", ignoreCase = true),
            phosphate = Regex("(Phosphate|DAP|Sulphate|Mono Ammonium)", RegexOption.IGNORE_CASE).containsMatchIn(n),
            fert = t == "ખાતર"
        )
    }

    fun checkTankMix(medA: MedicineInfo, medB: MedicineInfo): TankMixResult {
        if (medA.nameEn == medB.nameEn) {
            return TankMixResult(isCompatible = true, messageKey = "tm.same")
        }
        val x = classifyMedicine(medA)
        val y = classifyMedicine(medB)
        return when {
            (x.bio && y.chem) || (y.bio && x.chem) -> TankMixResult(false, "tm.r1")
            (x.herb && y.pf) || (y.herb && x.pf) -> TankMixResult(false, "tm.r2")
            (x.sulphur && (y.oilOrEc || (y.pf && medB.nameEn.contains(" EC")))) ||
                (y.sulphur && (x.oilOrEc || (x.pf && medA.nameEn.contains(" EC")))) -> TankMixResult(false, "tm.r3")
            (x.copper && y.fert && (y.phosphate || y.calcium)) ||
                (y.copper && x.fert && (x.phosphate || x.calcium)) -> TankMixResult(false, "tm.r4")
            (x.calcium && y.fert && y.phosphate) ||
                (y.calcium && x.fert && x.phosphate) -> TankMixResult(false, "tm.r5")
            x.chem && y.chem -> TankMixResult(true, "tm.r6")
            else -> TankMixResult(true, null)
        }
    }

    fun calculatePolygonArea(points: List<LatLonPoint>): PolygonMeasurement {
        if (points.size < 3) {
            val projected = if (points.isNotEmpty()) {
                val lat0 = points[0].latitude
                val lon0 = points[0].longitude
                val kx = 111320.0 * cos(lat0 * PI / 180.0)
                val ky = 110540.0
                points.map { (it.longitude - lon0) * kx to (it.latitude - lat0) * ky }
            } else emptyList()
            return PolygonMeasurement(0.0, 0.0, projected)
        }
        val lat0 = points[0].latitude
        val lon0 = points[0].longitude
        val kx = 111320.0 * cos(lat0 * PI / 180.0)
        val ky = 110540.0
        val projected = points.map { (it.longitude - lon0) * kx to (it.latitude - lat0) * ky }
        var area2 = 0.0
        var perim = 0.0
        for (i in projected.indices) {
            val j = (i + 1) % projected.size
            val (xi, yi) = projected[i]
            val (xj, yj) = projected[j]
            area2 += xi * yj - xj * yi
            perim += hypot(xj - xi, yj - yi)
        }
        return PolygonMeasurement(
            areaSqMeters = abs(area2) / 2.0,
            perimeterMeters = perim,
            projectedPoints = projected
        )
    }

    fun analyzeSprayWindows(forecast: WeatherForecast, currentHourPrefix: String): SprayAdvisoryResult {
        val times = forecast.hourlyTimes
        val startIndex = times.indexOfFirst { it >= currentHourPrefix }.let { if (it >= 0) it else 0 }
        val endIndex = minOf(startIndex + 48, times.size)
        val slots = mutableListOf<SprayHourSlot>()
        for (i in startIndex until endIndex) {
            val w = forecast.hourlyWindKmh.getOrElse(i) { 0.0 }
            val pr = forecast.hourlyPrecipMm.getOrElse(i) { 0.0 }
            val t = forecast.hourlyTempsC.getOrElse(i) { 25.0 }
            val rh = forecast.hourlyHumidity.getOrElse(i) { 50 }
            var maxRainNext4h = 0
            for (k in i until minOf(i + 4, times.size)) {
                maxRainNext4h = maxOf(maxRainNext4h, forecast.hourlyPrecipProb.getOrElse(k) { 0 })
            }
            val level = when {
                w > 20.0 || pr > 0.1 || t > 36.0 || maxRainNext4h >= 60 -> 0
                w in 1.0..15.0 && maxRainNext4h <= 20 && t <= 33.0 && rh >= 35 -> 2
                else -> 1
            }
            slots.add(
                SprayHourSlot(
                    timeIso = times[i],
                    level = level,
                    windKmh = w,
                    tempC = t,
                    maxNext4hRainProb = maxRainNext4h
                )
            )
        }
        val windows = mutableListOf<SprayWindowBlock>()
        var blockStart: String? = null
        var blockEnd = ""
        var count = 0
        for (slot in slots) {
            if (slot.level == 2) {
                if (blockStart == null) blockStart = slot.timeIso
                blockEnd = slot.timeIso
                count++
            } else if (blockStart != null) {
                if (count >= 2) windows.add(SprayWindowBlock(blockStart, blockEnd, count))
                blockStart = null
                count = 0
            }
        }
        if (blockStart != null && count >= 2) {
            windows.add(SprayWindowBlock(blockStart, blockEnd, count))
        }
        return SprayAdvisoryResult(slots = slots, goodWindows = windows)
    }

    fun parseHarvestDays(harvestText: String?): Pair<Int, Int>? {
        val m = Regex("""(\d+)(?:-(\d+))?\s*(દિવસ|મહિના|વર્ષ)""").find(harvestText.orEmpty()) ?: return null
        val minVal = m.groupValues[1].toIntOrNull() ?: return null
        val maxVal = m.groupValues[2].toIntOrNull() ?: minVal
        val factor = when (m.groupValues[3]) {
            "દિવસ" -> 1
            "મહિના" -> 30
            else -> 365
        }
        return (minVal * factor) to (maxVal * factor)
    }

    private fun monthPrefixIndex(token: String): Int {
        val map = listOf(
            "જાન્યુ" to 0, "ફેબ્રુ" to 1, "માર્ચ" to 2, "એપ્રિ" to 3,
            "મે" to 4, "જૂન" to 5, "જુલાઈ" to 6, "ઓગસ્ટ" to 7,
            "સપ્ટે" to 8, "ઓક્ટો" to 9, "નવે" to 10, "ડિસે" to 11
        )
        return map.firstOrNull { token.startsWith(it.first) }?.second ?: -1
    }

    fun isInSeason(seasonText: String, monthIndex0Based: Int): Boolean {
        if (seasonText.contains("આખું")) return true
        if (seasonText.contains("વસંત")) return monthIndex0Based == 1 || monthIndex0Based == 2
        val parts = seasonText.split("-")
        if (parts.size < 2) return false
        val start = monthPrefixIndex(parts[0].trim())
        val end = monthPrefixIndex(parts[1].trim())
        if (start < 0 || end < 0) return false
        return if (start <= end) {
            monthIndex0Based in start..end
        } else {
            monthIndex0Based >= start || monthIndex0Based <= end
        }
    }

    fun generateAutoCalendarTasks(
        crop: AutoCalendarCrop,
        sowingIso: String,
        lang: AppLanguage,
        addDaysFn: (String, Int) -> String
    ): List<Pair<String, String>> {
        val name = crop.label(lang)
        val l3 = { g: String, h: String, e: String ->
            when (lang) { AppLanguage.GU -> g; AppLanguage.HI -> h; AppLanguage.EN -> e }
        }
        val stages = listOf(
            0 to l3("વાવણી + બીજ માવજત + પ્રથમ પિયત", "बुवाई + बीज उपचार + पहली सिंचाई", "Sowing + seed treatment + first irrigation"),
            crop.offsets[0] to l3("નિંદામણ + આંતરખેડ", "निराई + गुड़ाई", "Weeding + inter-culture"),
            crop.offsets[1] to l3("ટોપ-ડ્રેસિંગ ખાતર (યુરિયા/સેન્દ્રિય)", "टॉप-ड्रेसिंग खाद (यूरिया/जैविक)", "Top-dress fertilizer (urea/organic)"),
            crop.offsets[2] to l3("જીવાત-રોગ સર્વે અને છંટકાવ", "कीट-रोग निरीक्षण और छिड़काव", "Pest-disease scouting + spray"),
            crop.offsets[3] to l3("છેલ્લું પિયત / દવા બંધ (લણણી સલામતી)", "आखिरी सिंचाई / दवा बंद", "Last irrigation / stop sprays"),
            crop.offsets[4] to l3("લણણી", "कटाई", "Harvest")
        )
        return stages.map { (offset, desc) ->
            "$name – $desc" to addDaysFn(sowingIso, offset)
        }
    }

    fun buildTodayStageIds(daysSinceSowing: Int, harvestRangeDays: Pair<Int, Int>?): List<Int> {
        val ids = mutableListOf<Int>()
        if (daysSinceSowing in 0..3) ids.add(1)
        if (daysSinceSowing in 5..10) ids.add(2)
        if (daysSinceSowing in 18..28) ids.add(3)
        if (daysSinceSowing in 28..35) ids.add(4)
        if (daysSinceSowing >= 7 && daysSinceSowing % 7 <= 1) ids.add(5)
        if (daysSinceSowing in 42..55) ids.add(6)
        if (daysSinceSowing in 55..75) ids.add(7)
        if (harvestRangeDays != null && daysSinceSowing >= harvestRangeDays.first * 0.8) ids.add(8)
        return ids
    }

    fun per20KgFromQuintal(perQuintal: Double): Double = perQuintal * 0.2
    fun perKgFromQuintal(perQuintal: Double): Double = perQuintal / 100.0
}
