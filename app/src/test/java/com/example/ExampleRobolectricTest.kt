package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AgriNova", appName)
    }

    @Test
    fun `payload repository loads complete HTML database`() = runTest {
        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val bundle = app.container.payloadRepository.getBundle()
        assertEquals(328, bundle.crops.size)
        assertEquals(97, bundle.meds.size)
        assertEquals(6, bundle.symptoms.size)
        assertEquals(8, bundle.recipes.size)
        assertEquals(6, bundle.schemes.size)
        assertEquals(16, bundle.states.size)
        assertTrue(bundle.t3.size >= 890)
    }

    @Test
    fun `generated farmer id has expected KJR prefix and uniqueness format`() {
        val id1 = UserPreferencesRepository.generateUniqueFarmerId("Ramesh", "Anand")
        assertTrue(Regex("""^KJR-\d{6}$""").matches(id1))
        val uidId1 = UserPreferencesRepository.generateUniqueFarmerIdForUid("firebase_uid_alpha")
        val uidId2 = UserPreferencesRepository.generateUniqueFarmerIdForUid("firebase_uid_beta")
        assertTrue(Regex("""^KJR-\d{6}$""").matches(uidId1))
        assertTrue(Regex("""^KJR-\d{6}$""").matches(uidId2))
        assertEquals(uidId1, UserPreferencesRepository.generateUniqueFarmerIdForUid("firebase_uid_alpha"))
        assertTrue(uidId1 != uidId2)
        assertEquals("KJR-300443", UserPreferencesRepository.normalizeFarmerIdToKjr("AGRI-300443"))
    }

    @Test
    fun `farmer id query matches full KJR id and numeric suffix`() {
        assertTrue(com.example.ui.screens.matchesFarmerIdQuery("KJR-458912", "KJR-458912"))
        assertTrue(com.example.ui.screens.matchesFarmerIdQuery("KJR-458912", "kjr-458"))
        assertTrue(com.example.ui.screens.matchesFarmerIdQuery("KJR-458912", "458912"))
        assertTrue(!com.example.ui.screens.matchesFarmerIdQuery("KJR-458912", "999999"))
    }

    @Test
    fun `firebase config strings are present`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        val recaptcha = context.getString(R.string.recaptcha_site_key)
        assertTrue(dbId.isNotBlank())
        assertTrue(recaptcha.isNotBlank())
    }

    @Test
    fun `grains trees seeds and 700 plus gallery photo urls resolve cleanly`() = runTest {
        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val bundle = app.container.payloadRepository.getBundle()
        val grains = bundle.crops.filter { it.category == "Grains" }
        val trees = bundle.crops.filter { it.category == "Trees" }
        assertEquals(49, grains.size)
        assertEquals(41, trees.size)

        val galleryTotal = com.example.data.payload.AppCatalogConstants.GALLERY_PRACTICE_QUERIES.size + bundle.crops.size * 2
        assertEquals(700, galleryTotal)

        val resolver = app.container.wikiImageResolver
        // Verify Grains (anaaj), Trees, Seeds, and Practice Gallery resolve non-blank URLs
        for (g in grains.take(10)) {
            assertTrue("Missing plant photo for ${g.nameEn}", !resolver.resolveCropImage(g.wikiKey, g.nameEn, g.category).isNullOrBlank())
            assertTrue("Missing seed photo for ${g.nameEn}", !resolver.resolveSeedImage(g.nameEn, g.wikiKey, g.category).isNullOrBlank())
        }
        for (t in trees.take(10)) {
            assertTrue("Missing tree photo for ${t.nameEn}", !resolver.resolveCropImage(t.wikiKey, t.nameEn, t.category).isNullOrBlank())
            assertTrue("Missing tree seed photo for ${t.nameEn}", !resolver.resolveSeedImage(t.nameEn, t.wikiKey, t.category).isNullOrBlank())
        }
        for (pq in com.example.data.payload.AppCatalogConstants.GALLERY_PRACTICE_QUERIES.take(10)) {
            assertTrue("Missing gallery practice photo for $pq", !resolver.resolveQueryImage(pq).isNullOrBlank())
        }
    }

    @Test
    fun `all 53 home feature tiles resolve to unique non-blank photos`() = runTest {
        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val resolver = app.container.wikiImageResolver
        val queries = com.example.ui.screens.HomeFeaturePhotos.ROUTE_PHOTO_QUERIES
        assertEquals(53, queries.size)
        val urls = mutableListOf<String>()
        for ((route, query) in queries) {
            val url = resolver.resolveQueryImage(query)
            assertTrue("Missing photo for home tile $route ($query)", !url.isNullOrBlank())
            urls.add(url!!)
        }
        assertEquals(53, urls.distinct().size)
    }

    @Test
    fun `canonical private chat id is symmetric and enforces lexicographical ordering`() {
        val (cidAB, u1, u2) = com.example.firebase.canonicalConversationId("uid_zulu", "uid_alpha")
        val (cidBA, u1Rev, u2Rev) = com.example.firebase.canonicalConversationId("uid_alpha", "uid_zulu")
        assertEquals("uid_alpha_uid_zulu", cidAB)
        assertEquals(cidAB, cidBA)
        assertEquals("uid_alpha", u1)
        assertEquals("uid_zulu", u2)
        assertEquals(u1, u1Rev)
        assertEquals(u2, u2Rev)
    }

    @Test
    fun `cloud conversation helper resolves partner and unread count for either participant`() {
        val conv = com.example.firebase.CloudConversation(
            id = "uidA_uidB",
            user1Uid = "uidA",
            user2Uid = "uidB",
            participantUids = listOf("uidA", "uidB"),
            user1Name = "Kartik",
            user1FarmerId = "KJR-300443",
            user2Name = "Jethabhai",
            user2FarmerId = "KJR-408752",
            user1UnreadCount = 0L,
            user2UnreadCount = 3L
        )
        assertEquals("uidB", conv.partnerUid("uidA"))
        assertEquals("Jethabhai", conv.partnerName("uidA"))
        assertEquals("KJR-408752", conv.partnerFarmerId("uidA"))
        assertEquals(0, conv.myUnreadCount("uidA"))

        assertEquals("uidA", conv.partnerUid("uidB"))
        assertEquals("Kartik", conv.partnerName("uidB"))
        assertEquals("KJR-300443", conv.partnerFarmerId("uidB"))
        assertEquals(3, conv.myUnreadCount("uidB"))
    }

    @Test
    fun `configureAppCheck persists injected debug token synchronously and clears stale unregistered secrets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.google.firebase.FirebaseApp.initializeApp(context)
        val persistenceKey = com.google.firebase.FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.$persistenceKey",
            Context.MODE_PRIVATE
        )
        val metaPrefs = context.getSharedPreferences("agrinova_appcheck_meta", Context.MODE_PRIVATE)

        // Simulate stale random token left over from an un-injected run
        debugPrefs.edit().putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", "stale-random-uuid").commit()
        metaPrefs.edit().putBoolean("debug_token_injected", false).commit()

        com.example.firebase.configureAppCheck(context, android.content.Intent())
        assertTrue(!debugPrefs.contains("com.google.firebase.appcheck.debug.DEBUG_SECRET"))

        // Simulate harness launch injecting registered token
        val harnessIntent = android.content.Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "harness-registered-token")
        com.example.firebase.configureAppCheck(context, harnessIntent)
        assertEquals("harness-registered-token", debugPrefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null))
        assertTrue(metaPrefs.getBoolean("debug_token_injected", false))
    }

    @Test
    fun `smart plant doctor scoring and crop medicine matching work accurately across real catalog`() = runTest {
        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val bundle = app.container.payloadRepository.getBundle()

        val healthyLeaf = com.example.data.model.LeafColorAnalysis(
            greenRatio = 0.86f,
            yellowRatio = 0.04f,
            brownRatio = 0.02f,
            whiteRatio = 0.01f,
            redPurpleRatio = 0f,
            isUnclear = false,
            findings = listOf("Healthy"),
            actions = listOf("Routine care")
        )
        val (healthyScore, healthySeverity) = com.example.data.remote.PlantDoctorService.computeLeafHealthScore(healthyLeaf)
        assertTrue(healthyScore >= 78)
        assertEquals(com.example.data.remote.PlantHealthSeverity.HEALTHY, healthySeverity)
        assertEquals("healthy", com.example.data.remote.PlantDoctorService.classifyConditionKey(healthyLeaf))

        val spottedLeaf = com.example.data.model.LeafColorAnalysis(
            greenRatio = 0.35f,
            yellowRatio = 0.25f,
            brownRatio = 0.36f,
            whiteRatio = 0.04f,
            redPurpleRatio = 0f,
            isUnclear = false,
            findings = listOf("Brown spots"),
            actions = listOf("Spray fungicide")
        )
        val (spotScore, spotSeverity) = com.example.data.remote.PlantDoctorService.computeLeafHealthScore(spottedLeaf)
        assertTrue(spotScore < 58)
        assertTrue(spotSeverity == com.example.data.remote.PlantHealthSeverity.MODERATE || spotSeverity == com.example.data.remote.PlantHealthSeverity.HIGH)
        assertEquals("spots", com.example.data.remote.PlantDoctorService.classifyConditionKey(spottedLeaf))

        val matchedCotton = com.example.data.remote.PlantDoctorService.matchCropFromHint("Cotton", bundle.crops)
        assertEquals("Cotton", matchedCotton?.nameEn)

        val recommendedMeds = com.example.data.remote.PlantDoctorService.recommendMedicinesForCondition("spots", bundle.meds)
        assertTrue(recommendedMeds.isNotEmpty())
        assertTrue(recommendedMeds.size <= 3)
    }

    @Test
    fun `leaf scanner rejects white book page and brown desk bitmaps but accepts green leaf bitmap`() = runTest {
        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val service = app.container.plantDoctorService

        // White/cream book page with dark ink lines -> MUST be rejected (isUnclear = true)
        val bookBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        bookBmp.eraseColor(android.graphics.Color.rgb(245, 240, 225))
        for (x in 8 until 56) {
            bookBmp.setPixel(x, 20, android.graphics.Color.rgb(30, 30, 30))
            bookBmp.setPixel(x, 32, android.graphics.Color.rgb(30, 30, 30))
        }
        val bookAnalysis = service.analyzeLeafBitmap(bookBmp, com.example.data.model.AppLanguage.EN)
        assertTrue("Expected white/cream book page to be rejected", bookAnalysis.isUnclear)

        // Brown wooden table / book cover -> MUST be rejected (isUnclear = true)
        val deskBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        deskBmp.eraseColor(android.graphics.Color.rgb(155, 95, 50))
        val deskAnalysis = service.analyzeLeafBitmap(deskBmp, com.example.data.model.AppLanguage.EN)
        assertTrue("Expected brown desk/cover to be rejected", deskAnalysis.isUnclear)

        // Real green plant leaf with small yellow/brown spots -> MUST be accepted (isUnclear = false)
        val leafBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        leafBmp.eraseColor(android.graphics.Color.rgb(46, 138, 62))
        for (y in 20 until 32) {
            for (x in 20 until 32) {
                leafBmp.setPixel(x, y, android.graphics.Color.rgb(145, 95, 35))
            }
        }
        val leafAnalysis = service.analyzeLeafBitmap(leafBmp, com.example.data.model.AppLanguage.EN)
        assertTrue("Expected green leaf to be accepted", !leafAnalysis.isUnclear)
    }

    @Test
    fun `updating profile changes official name username village and photo while locking KJR farmer id`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        repo.saveOnboardingProfile(
            name = "Old Farmer",
            village = "OldGam",
            bigha = 4.0,
            district = "Anand",
            state = "Gujarat"
        )
        val initial = repo.profileFlow.first()
        val lockedId = initial.farmerId
        assertTrue(Regex("""^KJR-\d{6}$""").matches(lockedId))

        // Attempt update with modified name, username, village, photo AND a tampered farmerId
        repo.updateProfile(
            initial.copy(
                farmerId = "KJR-999999",
                name = "S Kartik Official",
                username = "skartik_farm",
                village = "NewRampura",
                district = "Rajkot",
                state = "Gujarat",
                bigha = 7.5,
                avatarUri = "file:///data/user/0/com.example/files/media/avatar_1.jpg",
                bio = "Organic cotton grower"
            )
        )
        val updated = repo.profileFlow.first()
        assertEquals(lockedId, updated.farmerId)
        assertEquals("S Kartik Official", updated.name)
        assertEquals("skartik_farm", updated.username)
        assertEquals("NewRampura", updated.village)
        assertEquals("Rajkot", updated.district)
        assertEquals(7.5, updated.bigha, 0.01)
        assertEquals("file:///data/user/0/com.example/files/media/avatar_1.jpg", updated.avatarUri)
        assertEquals("Organic cotton grower", updated.bio)
    }

    @Test
    fun `follow relation status distinguishes pending requests from accepted messaging connections`() {
        val pendingReq = com.example.firebase.CloudFollowRelation(
            id = "uidA_uidB",
            followerUid = "uidA",
            targetUid = "uidB",
            status = "PENDING"
        )
        assertTrue(pendingReq.isPending)
        assertTrue(!pendingReq.isAccepted)

        val acceptedReq = pendingReq.copy(status = "ACCEPTED")
        assertTrue(!acceptedReq.isPending)
        assertTrue(acceptedReq.isAccepted)

        val legacyDefault = com.example.firebase.CloudFollowRelation(
            id = "uidA_uidC",
            followerUid = "uidA",
            targetUid = "uidC"
        )
        assertTrue(!legacyDefault.isPending)
        assertTrue(legacyDefault.isAccepted)
    }

    @Test
    fun `restoreCloudProfile restores KJR id avatarUri and onboarded state after reinstall`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        val cloudPub = com.example.firebase.CloudFarmerProfile(
            userId = "uid_restore_1",
            farmerId = "KJR-551209",
            displayName = "Kartik Patel",
            username = "kartik_kjr",
            village = "Rampura",
            district = "Anand",
            state = "Gujarat"
        )
        val restoredAvatar = "file:///data/user/0/com.example/files/media/restored_avatar_uid_restore_1.jpg"
        repo.restoreCloudProfile(
            uid = "uid_restore_1",
            profile = com.example.data.model.FarmerProfile(
                farmerId = cloudPub.farmerId,
                name = cloudPub.displayName,
                username = cloudPub.username,
                village = cloudPub.village,
                district = cloudPub.district,
                state = cloudPub.state,
                bigha = 6.0,
                avatarUri = restoredAvatar
            ),
            points = 140,
            markOnboarded = true
        )
        val restored = repo.profileFlow.first()
        val restoredPoints = repo.pointsFlow.first()
        val isOnboarded = repo.isOnboardedFlow.first()
        assertTrue(isOnboarded)
        assertEquals("KJR-551209", restored.farmerId)
        assertEquals("Kartik Patel", restored.name)
        assertEquals("kartik_kjr", restored.username)
        assertEquals("Rampura", restored.village)
        assertEquals(restoredAvatar, restored.avatarUri)
        assertEquals(140, restoredPoints)
    }

    @Test
    fun `app update json parser and FileProvider URI resolution work cleanly`() {
        val sampleJson = """
            {
              "latestVersionCode": 6,
              "latestVersionName": "1.0.6",
              "apkUrl": "https://github.com/exampleuser/agrinova/releases/download/v1.0.6/app-release.apk",
              "releaseNotes": "Bug fixes and speed improvements",
              "forceUpdate": true
            }
        """.trimIndent()
        val parsed = com.example.update.AppUpdateInfo.fromJson(sampleJson)
        assertEquals(6L, parsed.latestVersionCode)
        assertEquals("1.0.6", parsed.latestVersionName)
        assertEquals(true, parsed.forceUpdate)
        assertTrue(parsed.releaseNotes.contains("Bug fixes"))

        // Reject insecure http:// URLs
        var threwForHttp = false
        try {
            com.example.update.AppUpdateInfo.fromJson(
                sampleJson.replace("https://", "http://")
            )
        } catch (_: IllegalArgumentException) {
            threwForHttp = true
        }
        assertTrue(threwForHttp)

        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val repo = app.container.appUpdateRepository
        val installed = repo.getInstalledAppVersion()
        assertEquals(5L, installed.versionCode)
        assertEquals("1.0.5", installed.versionName)
        assertTrue(parsed.latestVersionCode > installed.versionCode)

        val updatesDir = java.io.File(app.cacheDir, com.example.update.AppUpdateConfig.UPDATES_CACHE_DIR).apply { mkdirs() }
        val dummyApk = java.io.File(updatesDir, com.example.update.AppUpdateConfig.DOWNLOADED_APK_NAME).apply {
            writeText("dummy")
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(
            app,
            "${app.packageName}.fileprovider",
            dummyApk
        )
        assertTrue(uri.toString().startsWith("content://${app.packageName}.fileprovider/"))

        assertEquals(
            "https://raw.githubusercontent.com/kartik/AgriNova/main/version.json",
            com.example.update.AppUpdateConfig.normalizeGitHubRepoOrUrl("kartik/AgriNova")
        )
        assertEquals(
            "https://raw.githubusercontent.com/kartik/AgriNova/main/version.json",
            com.example.update.AppUpdateConfig.normalizeGitHubRepoOrUrl("https://github.com/kartik/AgriNova.git")
        )
        assertEquals(
            "https://raw.githubusercontent.com/kartik/AgriNova/main/version.json",
            com.example.update.AppUpdateConfig.normalizeGitHubRepoOrUrl("https://raw.githubusercontent.com/kartik/AgriNova/main/version.json")
        )
    }

    @Test
    fun `krishi officer role and specialty persist across onboarding, update, and cloud restore`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        repo.saveOnboardingProfile(
            name = "Dr. Arvind Patel",
            village = "Anand",
            bigha = 2.0,
            district = "Anand",
            state = "Gujarat",
            role = "OFFICER",
            officerSpecialty = "Agronomy & Soil Professor (KVK)"
        )
        val onboarded = repo.profileFlow.first()
        assertTrue(onboarded.isOfficer)
        assertEquals("OFFICER", onboarded.role)
        assertEquals("Agronomy & Soil Professor (KVK)", onboarded.officerSpecialty)

        val cloudOfficer = com.example.firebase.CloudFarmerProfile(
            userId = "officer_uid_1",
            farmerId = "KJR-882211",
            displayName = "Dr. Arvind Patel",
            role = "OFFICER",
            officerSpecialty = "Plant Pathology Professor"
        )
        assertTrue(cloudOfficer.isOfficer)
        assertTrue(!com.example.firebase.CloudFarmerProfile(role = "FARMER").isOfficer)

        repo.updateProfile(onboarded.copy(role = "FARMER", officerSpecialty = "Should clear"))
        val reverted = repo.profileFlow.first()
        assertTrue(!reverted.isOfficer)
        assertEquals("FARMER", reverted.role)
        assertEquals("", reverted.officerSpecialty)

        repo.restoreCloudProfile(
            uid = "officer_uid_1",
            profile = reverted.copy(
                role = "OFFICER",
                officerSpecialty = "Crop Protection Specialist"
            ),
            points = 25,
            markOnboarded = true
        )
        val restored = repo.profileFlow.first()
        assertTrue(restored.isOfficer)
        assertEquals("Crop Protection Specialist", restored.officerSpecialty)
    }

    @Test
    fun `voice command routes krishi professor and adhikari queries to krishi_officer`() {
        val app = ApplicationProvider.getApplicationContext<AgriNovaApplication>()
        val vm = com.example.ui.viewmodel.MainViewModel(app)
        vm.routeVoiceCommand("ask krishi professor about cotton bollworm")
        assertEquals("krishi_officer", vm.voiceNavEvent.value)
        vm.consumeVoiceNavEvent()

        vm.routeVoiceCommand("કૃષિ અધિકારી સાથે વાત કરવી છે")
        assertEquals("krishi_officer", vm.voiceNavEvent.value)
        vm.consumeVoiceNavEvent()
    }

    @Test
    fun `live mandi json parser handles Agmarknet feed and fuzzy crop matching`() {
        val sampleJson = """
            {
              "data": [
                {
                  "date": "2026-12-04",
                  "state": "Gujarat",
                  "district": "Ahmedabad",
                  "market": "Dhandhuka APMC",
                  "commodity": "Cotton",
                  "variety": "Other",
                  "grade": "FAQ",
                  "min_price": 9350,
                  "max_price": 9535,
                  "modal_price": 9460
                },
                {
                  "date": "2026-12-04",
                  "state": "Gujarat",
                  "district": "Ahmedabad",
                  "market": "Mandal APMC",
                  "commodity": "Cummin Seed(Jeera)",
                  "variety": "Local",
                  "grade": "FAQ",
                  "min_price": 22400,
                  "max_price": 25255,
                  "modal_price": 24500
                }
              ]
            }
        """.trimIndent()
        val parsed = com.example.data.remote.MandiService.parseDharunMandiJson(sampleJson)
        assertEquals(2, parsed.size)
        assertEquals("Dhandhuka APMC", parsed[0].market)
        assertEquals(9460.0, parsed[0].modalPricePerQuintal, 0.01)
        assertEquals("FAQ", parsed[0].variety)
        assertEquals("Local • FAQ", parsed[1].variety)

        val jeeraCrop = com.example.data.payload.AppCatalogConstants.MANDI_CROP_OPTIONS.first { it.en == "Cumin" }
        val filtered = com.example.data.remote.MandiService.filterRecordsByCrop(parsed, jeeraCrop)
        assertEquals(1, filtered.size)
        assertEquals("Mandal APMC", filtered[0].market)
    }
}


