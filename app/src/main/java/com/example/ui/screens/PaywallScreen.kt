package com.example.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.billing.BillingConnectionState
import com.example.billing.PlanOffering
import com.example.billing.SubscriptionTier
import com.example.ui.theme.FlowAmberLight
import com.example.ui.theme.FlowCyanLight
import com.example.ui.theme.FlowCyanPrimary
import com.example.ui.theme.FlowEmeraldLow
import com.example.ui.theme.GoldAccent
import com.example.ui.viewmodel.GutFlowViewModel

@Composable
fun PaywallScreen(
    viewModel: GutFlowViewModel,
    onClose: () -> Unit,
    triggerReason: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val activePlanTier by viewModel.activePlanTier.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()

    var selectedTier by remember { mutableStateOf(SubscriptionTier.PRO_ANNUAL) }
    val selectedOffering = billingState.offerings.firstOrNull { it.tier == selectedTier }
        ?: PlanOffering(selectedTier)

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearBillingMessages()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .testTag("paywall_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 190.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar with Close button & Restore action
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { viewModel.restorePurchases() },
                        enabled = !billingState.isRestoring && !billingState.isProcessingPurchase,
                        modifier = Modifier.testTag("btn_paywall_restore")
                    ) {
                        if (billingState.isRestoring) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = FlowCyanLight
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "Restaurar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_close_paywall")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Fechar tela de planos",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Crown & Value Proposition
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = GoldAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.5.dp, GoldAccent.copy(alpha = 0.75f)),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = "GUTFlow Pro",
                                tint = GoldAccent,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = GoldAccent.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (isPro) "ASSINATURA ATIVA • ${activePlanTier.shortLabel.uppercase()}" else "GUTFLOW PRO",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = GoldAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = if (isPro) {
                            "Você tem acesso total ao GUTFlow Pro"
                        } else {
                            "Domine sua rotina sem limites"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = triggerReason
                            ?: "Desbloqueie tarefas ilimitadas, Pomodoro sob medida, relatórios exportáveis e proteção da sua sequência diária.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Benefits Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ProBenefitRow(
                            icon = Icons.Default.AllInclusive,
                            iconTint = FlowCyanLight,
                            title = "Fila GUT Ilimitada",
                            subtitle = "Cadastre quantas tarefas simultâneas precisar (plano gratuito: até 10 ativas)."
                        )
                        ProBenefitRow(
                            icon = Icons.Default.Timer,
                            iconTint = FlowAmberLight,
                            title = "Pomodoro Personalizável",
                            subtitle = "Escolha blocos de foco de 15, 25, 45 ou 60 minutos adaptados à sua energia."
                        )
                        ProBenefitRow(
                            icon = Icons.Default.Assessment,
                            iconTint = FlowEmeraldLow,
                            title = "Relatórios de Produtividade Exportáveis",
                            subtitle = "Gere resumos completos de crises mitigadas e tempo em foco para compartilhar."
                        )
                        ProBenefitRow(
                            icon = Icons.Default.Shield,
                            iconTint = GoldAccent,
                            title = "Escudo de Streak (3x)",
                            subtitle = "Proteja sua sequência de dias de foco contra imprevistos na rotina."
                        )
                        ProBenefitRow(
                            icon = Icons.Default.CloudDone,
                            iconTint = FlowCyanPrimary,
                            title = "Sincronização Prioritária & Agenda",
                            subtitle = "Backup contínuo no Cloud Firestore com status Pro sincronizado na sua conta."
                        )
                    }
                }
            }

            // Plan Selector Cards (if not already Pro Lifetime)
            if (activePlanTier != SubscriptionTier.PRO_LIFETIME) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Escolha o seu plano",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        billingState.offerings.forEach { offering ->
                            PlanOptionCard(
                                offering = offering,
                                isSelected = selectedTier == offering.tier,
                                isCurrentActive = activePlanTier == offering.tier,
                                onSelect = { selectedTier = offering.tier }
                            )
                        }
                    }
                }
            }

            // Status / Pending / Error feedback banners
            item {
                AnimatedVisibility(visible = billingState.pendingPurchaseMessage != null) {
                    FeedbackBanner(
                        message = billingState.pendingPurchaseMessage.orEmpty(),
                        containerColor = FlowAmberLight.copy(alpha = 0.14f),
                        contentColor = FlowAmberLight
                    )
                }
                AnimatedVisibility(visible = billingState.statusMessage != null) {
                    FeedbackBanner(
                        message = billingState.statusMessage.orEmpty(),
                        containerColor = FlowEmeraldLow.copy(alpha = 0.14f),
                        contentColor = FlowEmeraldLow
                    )
                }
                AnimatedVisibility(visible = billingState.errorMessage != null) {
                    FeedbackBanner(
                        message = billingState.errorMessage.orEmpty(),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // Play Store Connection Note (transparent developer & user info)
            if (!billingState.isStoreCatalogLoaded) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = FlowCyanLight,
                                modifier = Modifier.size(18.dp)
                            )
                            val connectionHint = when (billingState.connectionState) {
                                BillingConnectionState.CONNECTING -> "Conectando ao Google Play para carregar os preços locais..."
                                BillingConnectionState.CONNECTED -> "Valores de referência exibidos. Os preços finais serão carregados automaticamente assim que os IDs de produto estiverem ativos na Google Play Console."
                                else -> "Google Play Billing indisponível neste dispositivo/emulador. Publique o app no Teste Fechado da Play Console para concluir pagamentos reais."
                            }
                            Text(
                                text = connectionHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Legal & Auto-Renewal Disclosure (Google Play Subscriptions Policy)
            item {
                Text(
                    text = "Os pagamentos são processados de forma segura pela sua Conta Google via Google Play. Assinaturas renovam automaticamente ao final do período, salvo cancelamento com pelo menos 24h de antecedência em Google Play > Assinaturas. O Passe Vitalício é uma compra única sem renovação.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Sticky Bottom CTA Footer
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isPro && activePlanTier == selectedTier) {
                    OutlinedButton(
                        onClick = { viewModel.openGooglePlaySubscriptions(context) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("btn_manage_play_subscription")
                    ) {
                        Text(
                            text = "Gerenciar assinatura no Google Play",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                } else {
                    val ctaLabel = when {
                        selectedOffering.hasFreeTrial && selectedTier == SubscriptionTier.PRO_ANNUAL ->
                            "Começar 7 dias grátis • ${selectedOffering.formattedPrice}/ano"
                        selectedTier == SubscriptionTier.PRO_LIFETIME ->
                            "Garantir Vitalício • ${selectedOffering.formattedPrice}"
                        else ->
                            "Assinar ${selectedTier.shortLabel} • ${selectedOffering.formattedPrice}/mês"
                    }

                    Button(
                        onClick = {
                            if (activity != null) {
                                viewModel.purchasePlan(activity, selectedTier)
                            }
                        },
                        enabled = !billingState.isProcessingPurchase && activity != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldAccent,
                            contentColor = Color(0xFF090D16)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("btn_subscribe_pro")
                    ) {
                        if (billingState.isProcessingPurchase) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = Color(0xFF090D16)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Abrindo Google Play...",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ctaLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }

                    Text(
                        text = if (selectedTier.isSubscription) {
                            "Cancele quando quiser pelo Google Play • Sem fidelidade"
                        } else {
                            "Pagamento único via Google Play • Acesso vitalício"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ProBenefitRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = iconTint.copy(alpha = 0.14f),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlanOptionCard(
    offering: PlanOffering,
    isSelected: Boolean,
    isCurrentActive: Boolean,
    onSelect: () -> Unit
) {
    val tier = offering.tier
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected -> GoldAccent
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        },
        animationSpec = tween(200),
        label = "plan_border_color"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> GoldAccent.copy(alpha = 0.09f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(200),
        label = "plan_container_color"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("plan_card_${tier.firestoreKey}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Selection radio circle
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) GoldAccent else Color.Transparent,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (isSelected) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.size(22.dp)
                    ) {
                        if (isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selecionado",
                                    tint = Color(0xFF090D16),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tier.shortLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val badge = if (isCurrentActive) "PLANO ATUAL" else tier.badgeText
                            if (badge != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isCurrentActive) FlowEmeraldLow.copy(alpha = 0.18f) else GoldAccent.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (isCurrentActive) FlowEmeraldLow else GoldAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = offering.formattedPrice,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (isSelected) GoldAccent else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = tier.billingPeriodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = tier.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 32.dp)
            )
        }
    }
}

@Composable
private fun FeedbackBanner(
    message: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            modifier = Modifier.padding(12.dp)
        )
    }
}
