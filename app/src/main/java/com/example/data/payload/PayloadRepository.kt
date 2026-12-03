package com.example.data.payload

import android.content.Context
import com.example.data.local.CatalogDao
import com.example.data.local.CropEntity
import com.example.data.local.MedicineEntity
import com.example.data.model.CropInfo
import com.example.data.model.GovtScheme
import com.example.data.model.MedicineInfo
import com.example.data.model.OrganicRecipe
import com.example.data.model.PayloadBundle
import com.example.data.model.SeedInfo
import com.example.data.model.StateOption
import com.example.data.model.SymptomInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class PayloadRepository(
    private val context: Context,
    private val catalogDao: CatalogDao
) {
    @Volatile
    private var cachedBundle: PayloadBundle? = null

    suspend fun getBundle(): PayloadBundle = withContext(Dispatchers.IO) {
        cachedBundle?.let { return@withContext it }
        val jsonText = context.assets.open("agrinova_payload.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)

        val cropsJson = root.getJSONArray("crops")
        val crops = buildList(cropsJson.length()) {
            for (i in 0 until cropsJson.length()) {
                val o = cropsJson.getJSONObject(i)
                val s = o.getJSONObject("seed")
                add(
                    CropInfo(
                        nameEn = o.optString("n"),
                        nameHi = o.optString("h"),
                        wikiKey = o.optString("w"),
                        nameGu = o.optString("g"),
                        category = o.optString("c"),
                        season = o.optString("season"),
                        seed = SeedInfo(
                            seedGuj = s.optString("seed_guj"),
                            lookGuj = s.optString("look_guj"),
                            rate = s.optString("rate"),
                            germ = s.optString("germ"),
                            methodGuj = s.optString("method_guj"),
                            seasonGuj = s.optString("season_guj"),
                            careGuj = s.optString("care_guj"),
                            harvest = s.optString("harvest"),
                            special = s.optString("special"),
                            seedHin = s.optString("seed_hin"),
                            lookHin = s.optString("look_hin"),
                            methodHin = s.optString("method_hin")
                        )
                    )
                )
            }
        }

        val medsJson = root.getJSONArray("meds")
        val meds = buildList(medsJson.length()) {
            for (i in 0 until medsJson.length()) {
                val o = medsJson.getJSONObject(i)
                add(
                    MedicineInfo(
                        nameEn = o.optString("n"),
                        nameGu = o.optString("guj"),
                        typeGu = o.optString("type"),
                        price100 = o.optInt("price_100"),
                        price1L = o.optInt("price_1L"),
                        dosage = o.optString("dosage"),
                        target = o.optString("target"),
                        safety = o.optString("safety"),
                        waitDays = o.optInt("wait")
                    )
                )
            }
        }

        val symptomsJson = root.getJSONObject("symptoms")
        val symptoms = buildMap {
            val keys = symptomsJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = symptomsJson.getJSONObject(k)
                put(
                    k,
                    SymptomInfo(
                        key = k,
                        problem = o.optString("problem"),
                        problemGu = o.optString("problem_guj"),
                        severity = o.optString("severity"),
                        home = o.optString("home"),
                        homeCost = o.optString("home_cost"),
                        market = o.optString("market"),
                        marketCost = o.optString("market_cost"),
                        prevention = o.optString("prevention")
                    )
                )
            }
        }

        val recipesJson = root.getJSONObject("recipes")
        val recipes = buildList {
            val keys = recipesJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = recipesJson.getJSONObject(k)
                add(
                    OrganicRecipe(
                        nameGu = k,
                        items = o.optString("items"),
                        use = o.optString("use"),
                        cost = o.optString("cost")
                    )
                )
            }
        }

        val schemesJson = root.getJSONArray("schemes")
        val schemes = buildList(schemesJson.length()) {
            for (i in 0 until schemesJson.length()) {
                val arr = schemesJson.getJSONArray(i)
                add(GovtScheme(title = arr.optString(0), summary = arr.optString(1)))
            }
        }

        val fertJson = root.getJSONObject("fert")
        val fertNpk = buildMap {
            val keys = fertJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = fertJson.getJSONArray(k)
                put(k, List(arr.length()) { idx -> arr.optInt(idx) })
            }
        }

        val trJson = root.getJSONObject("tr")
        val tr = buildMap {
            val langs = trJson.keys()
            while (langs.hasNext()) {
                val lang = langs.next()
                val langObj = trJson.getJSONObject(lang)
                val dict = buildMap {
                    val words = langObj.keys()
                    while (words.hasNext()) {
                        val w = words.next()
                        put(w, langObj.optString(w))
                    }
                }
                put(lang, dict)
            }
        }

        val t3Json = root.getJSONObject("t3")
        val t3 = buildMap {
            val keys = t3Json.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr: JSONArray = t3Json.getJSONArray(k)
                put(k, List(arr.length()) { idx -> arr.optString(idx) })
            }
        }

        val statesJson = root.getJSONArray("states")
        val states = buildList(statesJson.length()) {
            for (i in 0 until statesJson.length()) {
                val arr = statesJson.getJSONArray(i)
                add(
                    StateOption(
                        key = arr.optString(0),
                        nameGu = arr.optString(1),
                        nameHi = arr.optString(2),
                        nameEn = arr.optString(3)
                    )
                )
            }
        }

        PayloadBundle(
            crops = crops,
            meds = meds,
            symptoms = symptoms,
            recipes = recipes,
            schemes = schemes,
            fertNpk = fertNpk,
            tr = tr,
            t3 = t3,
            states = states
        ).also { cachedBundle = it }
    }

    suspend fun ensureDatabaseSeeded() = withContext(Dispatchers.IO) {
        val bundle = getBundle()
        if (catalogDao.getCropCount() < bundle.crops.size) {
            catalogDao.insertCrops(
                bundle.crops.map { c ->
                    CropEntity(
                        nameEn = c.nameEn,
                        nameHi = c.nameHi,
                        wikiKey = c.wikiKey,
                        nameGu = c.nameGu,
                        category = c.category,
                        season = c.season,
                        seedGuj = c.seed.seedGuj,
                        lookGuj = c.seed.lookGuj,
                        rate = c.seed.rate,
                        germ = c.seed.germ,
                        methodGuj = c.seed.methodGuj,
                        seasonGuj = c.seed.seasonGuj,
                        careGuj = c.seed.careGuj,
                        harvest = c.seed.harvest,
                        special = c.seed.special,
                        seedHin = c.seed.seedHin,
                        lookHin = c.seed.lookHin,
                        methodHin = c.seed.methodHin
                    )
                }
            )
        }
        if (catalogDao.getMedicineCount() < bundle.meds.size) {
            catalogDao.insertMedicines(
                bundle.meds.map { m ->
                    MedicineEntity(
                        nameEn = m.nameEn,
                        nameGu = m.nameGu,
                        typeGu = m.typeGu,
                        price100 = m.price100,
                        price1L = m.price1L,
                        dosage = m.dosage,
                        target = m.target,
                        safety = m.safety,
                        waitDays = m.waitDays
                    )
                }
            )
        }
    }
}

fun CropEntity.toModel(): CropInfo = CropInfo(
    nameEn = nameEn,
    nameHi = nameHi,
    wikiKey = wikiKey,
    nameGu = nameGu,
    category = category,
    season = season,
    seed = SeedInfo(
        seedGuj = seedGuj,
        lookGuj = lookGuj,
        rate = rate,
        germ = germ,
        methodGuj = methodGuj,
        seasonGuj = seasonGuj,
        careGuj = careGuj,
        harvest = harvest,
        special = special,
        seedHin = seedHin,
        lookHin = lookHin,
        methodHin = methodHin
    )
)

fun MedicineEntity.toModel(): MedicineInfo = MedicineInfo(
    nameEn = nameEn,
    nameGu = nameGu,
    typeGu = typeGu,
    price100 = price100,
    price1L = price1L,
    dosage = dosage,
    target = target,
    safety = safety,
    waitDays = waitDays
)
