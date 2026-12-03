package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.LatLonPoint
import com.example.data.model.MedicineInfo
import com.example.data.model.WeatherForecast
import com.example.domain.calculators.FarmCalculators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FarmCalculatorsTest {

    @Test
    fun `fertilizer and input planner calculations`() {
        val fert = FarmCalculators.calculateFertilizer(listOf(40, 20, 20), 2.0)
        assertEquals(80.0, fert.nKg, 0.01)
        assertEquals(40.0, fert.pKg, 0.01)
        assertEquals(40.0, fert.kKg, 0.01)
        assertEquals(173.6, fert.ureaKg, 0.1)

        val plan = FarmCalculators.calculateInputPlan("40-50 kg/એકર", 5.0, listOf(50, 25, 20))
        assertEquals(2.0, plan.acres, 0.01)
        assertEquals("80 kg – 100 kg", plan.seedQuantityText)
        assertTrue(plan.hasNpk)
    }

    @Test
    fun `profit roi tractor irrigation kcc pmfby emi and unit conversions`() {
        val profit = FarmCalculators.calculateProfit(bigha = 2.0, yieldKgPerBigha = 500.0, pricePerQuintal = 6000.0, costPerBigha = 10000.0)
        assertEquals(1000.0, profit.totalYieldKg, 0.01)
        assertEquals(60000.0, profit.revenue, 0.01)
        assertEquals(40000.0, profit.netProfit, 0.01)
        assertEquals(200.0, profit.roiPercent, 0.01)

        val tractor = FarmCalculators.calculateTractorCost(bigha = 2.0, hours = 4.0, rentPerHour = 700.0, dieselLitresPerHour = 3.0, dieselPricePerLitre = 90.0, labourCost = 200.0)
        assertEquals(4080.0, tractor.totalCost, 0.01)
        assertEquals(2040.0, tractor.perBighaCost!!, 0.01)

        val irr = FarmCalculators.calculateIrrigation(bigha = 1.0, depthCm = 5.0, pumpLitresPerMin = 300.0, methodFactor = 0.5)
        assertEquals(50, irr.waterSavedPercent)
        assertTrue(irr.pumpHours > 0.0)

        val kcc = FarmCalculators.calculateKccLoan(100000.0, 12.0, 7.0, 3.0)
        assertEquals(4000.0, kcc.interestOnTime, 0.01)
        assertEquals(20000.0, kcc.savingsVsMoneylender, 0.01)

        assertEquals(1600.0, FarmCalculators.calculatePmfbyPremium(80000.0, 2.0), 0.01)
        val emi = FarmCalculators.calculateEmi(120000.0, 12.0, 12)
        assertEquals(10661.85, emi.monthlyEmi, 1.0)

        assertEquals(1400.0, FarmCalculators.per20KgFromQuintal(7000.0), 0.01)
        assertEquals(70.0, FarmCalculators.perKgFromQuintal(7000.0), 0.01)
    }

    @Test
    fun `tank mix compatibility and disease risk`() {
        val bio = MedicineInfo("Trichoderma", "ટ્રાઇકોડર્મા", "જૈવિક", 100, 500, "5 g/L", "Wilt", "Safe", 0)
        val chem = MedicineInfo("Imidacloprid 17.8% SL", "ઇમિડાક્લોપ્રિડ", "કીટકનાશક", 180, 1200, "0.5 ml/L", "Aphids", "Moderate", 7)
        val chem2 = MedicineInfo("Thiamethoxam 25% WG", "થાયમેથોક્સામ", "કીટકનાશક", 200, 1400, "0.4 g/L", "Whitefly", "Moderate", 7)

        assertFalse(FarmCalculators.checkTankMix(bio, chem).isCompatible)
        assertTrue(FarmCalculators.checkTankMix(chem, chem2).isCompatible)

        val risk = FarmCalculators.calculateDiseaseRisk(26.0, 84.0, 25.0)
        assertEquals(2, risk.levelIndex)
        assertTrue(risk.score >= 5)
    }

    @Test
    fun `gps polygon area and spray windows`() {
        val pts = listOf(
            LatLonPoint(22.0000, 72.0000),
            LatLonPoint(22.0000, 72.0010),
            LatLonPoint(22.0010, 72.0010),
            LatLonPoint(22.0010, 72.0000)
        )
        val m = FarmCalculators.calculatePolygonArea(pts)
        assertTrue(m.areaSqMeters > 10000.0)
        assertTrue(m.bigha > 6.0)

        val wf = WeatherForecast(
            latitude = 22.0, longitude = 72.0, placeLabel = "Anand",
            currentTimeIso = "2026-07-01T06:00", currentTempC = 28.0, apparentTempC = 29.0,
            relativeHumidity = 65, windSpeedKmh = 6.0, weatherCode = 0,
            hourlyTimes = listOf("2026-07-01T06:00", "2026-07-01T07:00", "2026-07-01T08:00"),
            hourlyTempsC = listOf(26.0, 27.0, 28.0),
            hourlyHumidity = listOf(65, 62, 58),
            hourlyWindKmh = listOf(6.0, 7.0, 8.0),
            hourlyPrecipProb = listOf(10, 10, 10),
            hourlyPrecipMm = listOf(0.0, 0.0, 0.0),
            dailyDates = emptyList(), dailyCodes = emptyList(), dailyTempMax = emptyList(),
            dailyTempMin = emptyList(), dailyPrecipSum = emptyList(), dailyPrecipProbMax = emptyList(),
            dailyWindMax = emptyList(), fetchedAtMillis = 0L
        )
        val spray = FarmCalculators.analyzeSprayWindows(wf, "2026-07-01T06")
        assertEquals(3, spray.slots.size)
        assertEquals(1, spray.goodWindows.size)
        assertEquals(3, spray.goodWindows.first().durationHours)
        assertEquals("en", AppLanguage.EN.code)
    }
}
