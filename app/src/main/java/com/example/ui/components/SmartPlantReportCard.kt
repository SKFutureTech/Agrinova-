package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.payload.LocalizationHelper
import com.example.data.remote.PlantHealthSeverity
import com.example.data.remote.SmartPlantReport
import kotlin.math.roundToInt

@Composable
fun SmartPlantReportCard(
    report: SmartPlantReport,
    lang: AppLanguage,
    locHelper: LocalizationHelper?,
    onAddToCart: (String) -> Unit,
    onSpeakReport: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val l3 = { gu: String, hi: String, en: String ->
        when (lang) {
            AppLanguage.GU -> gu
            AppLanguage.HI -> hi
            AppLanguage.EN -> en
        }
    }

    val (accentColor, badgeBg, badgeText) = when (report.severity) {
        PlantHealthSeverity.HEALTHY -> Triple(
            Color(0xFF2E7D32),
            Color(0xFFDCFCE7),
            l3("સ્વસ્થ", "स्वस्थ", "HEALTHY")
        )
        PlantHealthSeverity.MILD -> Triple(
            Color(0xFFD97706),
            Color(0xFFFEF3C7),
            l3("હળવો તણાવ", "हल्का तनाव", "MILD STRESS")
        )
        PlantHealthSeverity.MODERATE -> Triple(
            Color(0xFFEA580C),
            Color(0xFFFFEDD5),
            l3("મધ્યમ જોખમ", "मध्यम जोखिम", "MODERATE")
        )
        PlantHealthSeverity.HIGH -> Triple(
            Color(0xFFDC2626),
            Color(0xFFFEE2E2),
            l3("તાત્કાલિક ધ્યાન", "तुरंत ध्यान दें", "HIGH ALERT")
        )
        PlantHealthSeverity.UNCLEAR -> Triple(
            Color(0xFF475569),
            Color(0xFFE2E8F0),
            l3("અસ્પષ્ટ ફોટો", "अस्पष्ट फोटो", "UNCLEAR")
        )
    }

    val headerGradient = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.92f),
            MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
        )
    )

    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_plant_report_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Gradient Health Score Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerGradient)
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Circular Score Ring
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(76.dp)
                    ) {
                        val sweep = (report.healthScore / 100f).coerceIn(0.04f, 1f) * 360f
                        Canvas(modifier = Modifier.size(72.dp)) {
                            drawArc(
                                color = Color.White.copy(alpha = 0.25f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color.White,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${report.healthScore}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "/100",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = badgeText,
                                    color = accentColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = l3("લાઇવ રિપોર્ટ", "लाइव रिपोर्ट", "LIVE REPORT"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = report.conditionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        report.matchedCrop?.let { crop ->
                            val cropName = locHelper?.cropDisplayName(crop, lang) ?: crop.nameGu
                            Text(
                                text = "🌱 $cropName (${crop.nameEn}) • ${locHelper?.tr(crop.season, lang) ?: crop.season}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                // Detailed Condition Insight Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.09f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = if (report.severity == PlantHealthSeverity.HEALTHY) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = report.conditionDetail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Live Micro-Climate Fungal Risk & Spray Window (Open-Meteo HTTPS API)
                report.weatherRisk?.let { wr ->
                    val riskAccent = when (wr.riskLevel) {
                        "HIGH" -> Color(0xFFD97706)
                        "MODERATE" -> Color(0xFF0284C7)
                        else -> Color(0xFF16A34A)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = riskAccent.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, riskAccent.copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.WbSunny,
                                        contentDescription = null,
                                        tint = riskAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "🌦️ ${wr.placeLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = riskAccent.copy(alpha = 0.18f)
                                ) {
                                    Text(
                                        text = "${wr.tempC.roundToInt()}°C • ${wr.humidityPct}% RH",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = riskAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = wr.riskLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = riskAccent
                            )
                            Text(
                                text = wr.sprayAdvice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Action Plan Steps
                if (report.actionSteps.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Eco,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = l3("ખેડૂત માટે તાત્કાલિક પગલાં", "किसान के लिए तुरंत कदम", "Action Plan & Field Care"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            report.actionSteps.forEach { step ->
                                Text(
                                    text = "• $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Recommended Medicines from 97-Med Database
                if (report.recommendedMedicines.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.MedicalServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = l3("ભલામણ કરેલ દવાઓ અને જૈવિક ઉપાય", "अनुशंसित दवाएं और जैविक उपाय", "Recommended Treatments"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        report.recommendedMedicines.forEach { med ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.50f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    MedicineBottleAvatar(med.typeGu, med.nameEn)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = med.nameEn,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${locHelper?.tr(med.nameGu, lang) ?: med.nameGu} • ₹${med.price100}/100ml",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "💧 ${locHelper?.tr(med.dosage, lang) ?: med.dosage} • ⏱️ ${med.waitDays}d",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { onAddToCart(med.nameEn) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("smart_report_add_cart_${med.nameEn.take(10)}")
                                    ) {
                                        Icon(Icons.Default.ShoppingCart, contentDescription = "Add to cart", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(l3("લો", "लें", "Add"))
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Internet Botanical Encyclopedia Reference Card (Wikipedia Open API)
                report.webReference?.let { wiki ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                wiki.thumbnailUrl?.let { thumb ->
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = wiki.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "🌐 ${l3("ઇન્ટરનેટ વૈજ્ઞાનિક માહિતી", "इंटरनेट वैज्ञानिक जानकारी", "Live Botanical Reference")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = wiki.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = wiki.summary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { AndroidIntentHelpers.openExternalUrl(context, wiki.articleUrl) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("smart_report_open_wiki")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(l3("સંપૂર્ણ લેખ વાંચો", "पूरा लेख पढ़ें", "Read Full Article Online"))
                            }
                        }
                    }
                }

                // Bottom Action Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onSpeakReport(report.shareText) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_report_speak_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(l3("સાંભળો", "सुनें", "Listen"), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { AndroidIntentHelpers.shareText(context, "AgriNova Plant Report", report.shareText) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("smart_report_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(l3("શેર", "शेयर", "Share"), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_report_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh live report", modifier = Modifier.size(18.dp))
                    }
                }

                OutlinedButton(
                    onClick = { AndroidIntentHelpers.dialNumber(context, "18001801551") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("smart_report_kisan_call")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("📞 ${l3("કિસાન કોલ સેન્ટર: 1800-180-1551", "किसान कॉल सेंटर: 1800-180-1551", "Kisan Call Center: 1800-180-1551")}")
                }
            }
        }
    }
}
