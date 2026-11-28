package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import com.example.billing.BillingProducts
import com.example.ui.theme.GoldAccent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.UserProfileEntity
import com.example.ui.components.LevelProgressBar
import com.example.ui.theme.FlowAmberLight
import com.example.ui.theme.FlowCrimsonCritical
import com.example.ui.theme.FlowCyanLight
import com.example.ui.theme.FlowCyanPrimary
import com.example.ui.theme.FlowEmeraldLow
import com.example.ui.theme.FlowOrangeHigh
import com.example.ui.theme.GoldAccent
import com.example.ui.viewmodel.GutFlowViewModel

enum class TrophyMaterial(
    val label: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val glowColor: Color,
    val textColor: Color
) {
    BRONZE(
        label = "Bronze",
        primaryColor = Color(0xFFCD7F32),
        secondaryColor = Color(0xFF6E3A07),
        glowColor = Color(0xFFB87333),
        textColor = Color(0xFFFFD5B3)
    ),
    PRATA(
        label = "Prata",
        primaryColor = Color(0xFFE2E8F0),
        secondaryColor = Color(0xFF475569),
        glowColor = Color(0xFFCBD5E1),
        textColor = Color(0xFFFFFFFF)
    ),
    OURO(
        label = "Ouro",
        primaryColor = Color(0xFFFBBF24),
        secondaryColor = Color(0xFFB45309),
        glowColor = Color(0xFFF59E0B),
        textColor = Color(0xFFFFFBEB)
    ),
    PLATINA(
        label = "Platina",
        primaryColor = Color(0xFF38BDF8),
        secondaryColor = Color(0xFF0369A1),
        glowColor = Color(0xFF06B6D4),
        textColor = Color(0xFFE0F2FE)
    )
}

data class TrophyItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val currentTier: TrophyMaterial,
    val nextTier: TrophyMaterial?,
    val currentProgress: Int,
    val tierStartProgress: Int,
    val targetProgress: Int,
    val thresholds: List<Int>,
    val unitLabel: String,
    val nextXpBonus: Int,
    val isUnlocked: Boolean,
    val isMaxTier: Boolean
) {
    val progressRatio: Float
        get() {
            if (isMaxTier) return 1f
            val span = (targetProgress - tierStartProgress).coerceAtLeast(1)
            val earnedInTier = (currentProgress - tierStartProgress).coerceIn(0, span)
            return earnedInTier.toFloat() / span.toFloat()
        }
}

@Composable
fun ProfileAchievementsScreen(
    viewModel: GutFlowViewModel,
    onOpenPaywall: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val activePlanTier by viewModel.activePlanTier.collectAsStateWithLifecycle()
    val streakShields by viewModel.streakShields.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()

    var showDeveloperDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var selectedTrophyForDetail by remember { mutableStateOf<TrophyItem?>(null) }

    // Coleção de 8 Troféus com metas crescentes estruturadas: Bronze -> Prata -> Ouro -> Platina
    val trophies = remember(userProfile) {
        listOf(
            calculateTrophy(
                id = "first_task",
                title = "Iniciador do Fluxo",
                description = "Avalie e priorize atividades usando a Matriz GUT.",
                icon = Icons.Default.Flag,
                progress = userProfile.evaluatedTasksCount,
                thresholds = listOf(1, 5, 15, 40),
                unit = "tarefas avaliadas",
                xpBase = 50
            ),
            calculateTrophy(
                id = "crisis_tamer",
                title = "Domador de Crises",
                description = "Conclua tarefas de Alta ou Crítica prioridade (Score GUT ≥ 60).",
                icon = Icons.Default.LocalFireDepartment,
                progress = userProfile.criticalTasksSolved,
                thresholds = listOf(1, 5, 15, 30),
                unit = "crises mitigadas",
                xpBase = 100
            ),
            calculateTrophy(
                id = "focus_master",
                title = "Foco Inabalável",
                description = "Acumule minutos de atenção plena no cronômetro Pomodoro.",
                icon = Icons.Default.Timer,
                progress = userProfile.totalFocusMinutes,
                thresholds = listOf(25, 100, 300, 600),
                unit = "min focados",
                xpBase = 60
            ),
            calculateTrophy(
                id = "matrix_strategist",
                title = "Mente Estratégica",
                description = "Mantenha disciplina priorizando decisões antes de executar.",
                icon = Icons.Default.Psychology,
                progress = userProfile.evaluatedTasksCount,
                thresholds = listOf(3, 10, 30, 75),
                unit = "decisões GUT",
                xpBase = 80
            ),
            calculateTrophy(
                id = "streak_champion",
                title = "Sequência de Ouro",
                description = "Construa constância mantendo dias seguidos de entregas.",
                icon = Icons.Default.Bolt,
                progress = userProfile.currentStreak,
                thresholds = listOf(3, 7, 15, 30),
                unit = "dias seguidos",
                xpBase = 120
            ),
            calculateTrophy(
                id = "productivity_titan",
                title = "Titã da Execução",
                description = "Conclua tarefas da sua fila priorizada eliminando gargalos.",
                icon = Icons.Default.MilitaryTech,
                progress = userProfile.completedTasksCount,
                thresholds = listOf(5, 15, 40, 100),
                unit = "tarefas concluídas",
                xpBase = 150
            ),
            calculateTrophy(
                id = "rank_commander",
                title = "Mestre de Experiência",
                description = "Acumule XP concluindo missões e sessões de foco.",
                icon = Icons.Default.WorkspacePremium,
                progress = userProfile.xp,
                thresholds = listOf(200, 600, 1500, 3000),
                unit = "XP acumulados",
                xpBase = 200
            ),
            calculateTrophy(
                id = "unstoppable",
                title = "Fluxo Imparável",
                description = "Soma de tarefas concluídas e blocos Pomodoro finalizados.",
                icon = Icons.Default.Star,
                progress = userProfile.completedTasksCount + (userProfile.totalFocusMinutes / 25),
                thresholds = listOf(5, 20, 50, 120),
                unit = "marcos totais",
                xpBase = 180
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_achievements_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Cabeçalho Limpo com Acesso Oculto ao Modo Desenvolvedor / Avaliador
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Perfil & Conquistas",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Sua evolução e galeria de maestria",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Ícone discreto para a Banca / Desenvolvedor (oculto para o utilizador comum)
                IconButton(
                    onClick = { showDeveloperDialog = true },
                    modifier = Modifier.testTag("btn_evaluator_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Definições da Avaliação",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // 2. Profile Hero & Level Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(FlowCyanPrimary, FlowAmberLight))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MilitaryTech,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userProfile.levelTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Nível ${userProfile.level} • ${userProfile.xp} XP total acumulados",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FlowCyanPrimary
                            )
                        }
                    }

                    LevelProgressBar(
                        level = userProfile.level,
                        xp = userProfile.xp,
                        levelTitle = userProfile.levelTitle,
                        progress = userProfile.currentLevelProgress
                    )
                }
            }
        }

        // 2.5. Assinatura GUTFlow Pro (Monetização Google Play Billing)
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_pro_subscription_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isPro) 1.5.dp else 1.dp,
                    color = GoldAccent.copy(alpha = if (isPro) 0.7f else 0.35f)
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    GoldAccent.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = GoldAccent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = "GUTFlow Pro",
                                        tint = GoldAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isPro) activePlanTier.displayName else "GUTFlow Pro",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isPro) FlowEmeraldLow.copy(alpha = 0.18f) else GoldAccent.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = if (isPro) "ATIVO" else "7 DIAS GRÁTIS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isPro) FlowEmeraldLow else GoldAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isPro) {
                                        "Tarefas ilimitadas, Pomodoro 15–60m, relatórios exportáveis e $streakShields escudos de streak."
                                    } else {
                                        "Desbloqueie tarefas ilimitadas, Pomodoro personalizável, relatórios e escudos de streak."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isPro) {
                                OutlinedButton(
                                    onClick = { viewModel.openGooglePlaySubscriptions(context) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_profile_manage_subscription")
                                ) {
                                    Text("Gerenciar no Google Play")
                                }
                            } else {
                                Button(
                                    onClick = { onOpenPaywall(null) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldAccent,
                                        contentColor = Color(0xFF090D16)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_profile_upgrade_pro")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Conhecer Planos Pro",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.restorePurchases() },
                                    enabled = !billingState.isRestoring,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("btn_profile_restore_purchases")
                                ) {
                                    Text(
                                        text = if (billingState.isRestoring) "..." else "Restaurar",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        billingState.statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = FlowEmeraldLow
                            )
                        }
                    }
                }
            }
        }

        // 3. Conta Google, Firestore & Integração Calendar
        item {
            val googleUser by viewModel.currentGoogleUser.collectAsStateWithLifecycle()
            val context = androidx.compose.ui.platform.LocalContext.current
            val coroutineScope = rememberCoroutineScope()
            val credentialManager = remember { androidx.credentials.CredentialManager.create(context) }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Conta & Sincronização em Nuvem",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // User Info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = FlowCyanPrimary.copy(alpha = 0.12f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = FlowCyanPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = googleUser?.displayName ?: "Usuário Google Conectado",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = googleUser?.email ?: "Sincronização com Cloud Firestore Ativa",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                performSignOut(
                                    credentialManager = credentialManager,
                                    scope = coroutineScope,
                                    onComplete = {
                                        viewModel.currentGoogleUser.value = null
                                    }
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("btn_logout_google")
                        ) {
                            Icon(imageVector = Icons.Default.ExitToApp, contentDescription = "Sair", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sair", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // Google Calendar integration banner
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = FlowAmberLight.copy(alpha = 0.15f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = FlowAmberLight,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Calendar Integrado",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Agende qualquer prioridade GUT diretamente na sua agenda oficial.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = FlowEmeraldLow.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "Ativo",
                                color = FlowEmeraldLow,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Métricas de Impacto Comportamental (Movidas para o Perfil)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Métricas de Impacto Comportamental",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileMetricCard(
                        title = "Tarefas Concluídas",
                        value = "${userProfile.completedTasksCount}",
                        subtitle = "Gargalos eliminados",
                        icon = Icons.Default.Check,
                        accentColor = FlowEmeraldLow,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileMetricCard(
                        title = "Tempo em Foco",
                        value = "${userProfile.totalFocusMinutes}m",
                        subtitle = "Atenção deliberada",
                        icon = Icons.Default.Timer,
                        accentColor = FlowCyanPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    ProfileMetricCard(
                        title = "Crises Mitigadas",
                        value = "${userProfile.criticalTasksSolved}",
                        subtitle = "Score GUT ≥ 60",
                        icon = Icons.Default.LocalFireDepartment,
                        accentColor = FlowCrimsonCritical,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Exportação de Relatório de Produtividade (Recurso GUTFlow Pro)
                val reportContext = androidx.compose.ui.platform.LocalContext.current
                OutlinedButton(
                    onClick = {
                        if (isPro) {
                            viewModel.exportProductivityReport(reportContext)
                        } else {
                            onOpenPaywall("Exporte relatórios completos com suas métricas GUT, tempo em foco e crises mitigadas com o GUTFlow Pro.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isPro) FlowCyanPrimary.copy(alpha = 0.6f) else GoldAccent.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("btn_export_productivity_report")
                ) {
                    Icon(
                        imageVector = if (isPro) Icons.Default.Share else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (isPro) FlowCyanPrimary else GoldAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPro) "Exportar Relatório de Produtividade" else "Exportar Relatório Completo (PRO)",
                        color = if (isPro) FlowCyanPrimary else GoldAccent,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // 4. A. A "Sala de Troféus" (Grelha de Insígnias com Foco Visual)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Sala de Troféus",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Toque numa insígnia para inspecionar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val unlockedCount = trophies.count { it.isUnlocked }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FlowAmberLight.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, FlowAmberLight.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "$unlockedCount/${trophies.size} Conquistadas",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = FlowAmberLight,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Grelha de 4 colunas exibindo apenas a insígnia circular com anel exterior de progresso
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val rows = trophies.chunked(4)
                    rows.forEach { rowTrophies ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowTrophies.forEach { trophy ->
                                TrophyGridBadge(
                                    trophy = trophy,
                                    onClick = { selectedTrophyForDetail = trophy }
                                )
                            }
                            // Filler if row has less than 4
                            for (i in 0 until (4 - rowTrophies.size)) {
                                Spacer(modifier = Modifier.size(64.dp))
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))

                    // Ação segura para reiniciar atividades e troféus do zero
                    OutlinedButton(
                        onClick = { showResetConfirmDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_reset_all_progress")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Zerar Atividades e Troféus",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }

    // D. Modal de Detalhe Flutuante ao Tocar na Medalha
    selectedTrophyForDetail?.let { trophy ->
        TrophyDetailDialog(
            trophy = trophy,
            onDismiss = { selectedTrophyForDetail = null }
        )
    }

    // Confirmação de Reset Geral (Atividades + Métricas + Sala de Troféus)
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = {
                Text(
                    text = "Zerar atividades e troféus?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "Todas as suas tarefas pendentes/concluídas, XP, sequência e medalhas da Sala de Troféus voltarão ao zero para um novo começo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetAllProgress()
                        showResetConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_reset_all")
                ) {
                    Text("Sim, Zerar Tudo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // C. Painel Oculto do Avaliador / Banca Acadêmica
    if (showDeveloperDialog) {
        EvaluatorSettingsDialog(
            viewModel = viewModel,
            onRequestResetAll = {
                showDeveloperDialog = false
                showResetConfirmDialog = true
            },
            onDismiss = { showDeveloperDialog = false }
        )
    }
}

/**
 * Insígnia Circular Minimalista para a Grelha
 * Sem texto ao lado na visão geral, foco 100% no visual e no anel de progresso exterior.
 */
@Composable
private fun TrophyGridBadge(
    trophy: TrophyItem,
    onClick: () -> Unit
) {
    val tier = trophy.currentTier
    val isUnlocked = trophy.isUnlocked
    val progress = trophy.progressRatio

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 500),
        label = "trophy_grid_progress"
    )

    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag("trophy_badge_${trophy.id}"),
        contentAlignment = Alignment.Center
    ) {
        // Anel Exterior de Carregamento / Progresso
        CircularProgressIndicator(
            progress = { 1f },
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
            strokeWidth = 3.dp
        )

        CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = if (isUnlocked) tier.glowColor else FlowCyanPrimary.copy(alpha = 0.4f),
            strokeWidth = 3.dp
        )

        // Insígnia Circular Metálica Dark Mode
        Surface(
            modifier = Modifier.size(54.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.5.dp,
                if (isUnlocked) tier.primaryColor.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            shadowElevation = if (isUnlocked) 4.dp else 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isUnlocked) {
                            Brush.radialGradient(
                                listOf(
                                    tier.primaryColor.copy(alpha = 0.28f),
                                    tier.secondaryColor.copy(alpha = 0.45f),
                                    Color(0xFF0F172A)
                                )
                            )
                        } else {
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFF1E293B),
                                    Color(0xFF0F172A)
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = trophy.icon,
                    contentDescription = trophy.title,
                    // Opacidade a 30% em cinzento apagado se bloqueada
                    tint = if (isUnlocked) tier.primaryColor else Color.White.copy(alpha = 0.30f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

/**
 * D. Ecrã de Detalhe Flutuante (O Toque na Medalha)
 */
@Composable
private fun TrophyDetailDialog(
    trophy: TrophyItem,
    onDismiss: () -> Unit
) {
    val tier = trophy.currentTier
    val progress = trophy.progressRatio

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .testTag("trophy_detail_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, tier.glowColor.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Grande Insígnia com Anel de Progresso Exterior
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        strokeWidth = 5.dp
                    )
                    CircularProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        color = if (trophy.isUnlocked) tier.glowColor else FlowCyanPrimary.copy(alpha = 0.4f),
                        strokeWidth = 5.dp
                    )

                    Surface(
                        modifier = Modifier.size(76.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, if (trophy.isUnlocked) tier.primaryColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        shadowElevation = if (trophy.isUnlocked) 6.dp else 1.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (trophy.isUnlocked) {
                                        Brush.radialGradient(
                                            listOf(
                                                tier.primaryColor.copy(alpha = 0.35f),
                                                tier.secondaryColor.copy(alpha = 0.6f),
                                                Color(0xFF0F172A)
                                            )
                                        )
                                    } else {
                                        Brush.radialGradient(
                                            listOf(
                                                Color(0xFF1E293B),
                                                Color(0xFF0F172A)
                                            )
                                        )
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = trophy.icon,
                                contentDescription = null,
                                tint = if (trophy.isUnlocked) tier.primaryColor else Color.White.copy(alpha = 0.30f),
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                // Badge de Material Atual (Bronze, Prata, Ouro, Platina ou Bloqueado)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (trophy.isUnlocked) tier.primaryColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (trophy.isUnlocked) tier.primaryColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (trophy.isUnlocked) tier.primaryColor else Color.Gray)
                        )
                        Text(
                            text = if (trophy.isUnlocked) "Nível ${tier.label}" else "Nível Zero • Bloqueado",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (trophy.isUnlocked) tier.primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Nome da Conquista
                Text(
                    text = trophy.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                // Descrição Humanizada (sem jargão)
                Text(
                    text = trophy.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Progresso Numérico Exato & Escada de Metas Crescentes (Bronze -> Prata -> Ouro -> Platina)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val nextLabel = when {
                                trophy.isMaxTier -> "Nível Máximo Atingido"
                                !trophy.isUnlocked -> "Meta para Bronze"
                                else -> "Meta para ${trophy.nextTier?.label ?: "Próximo"}"
                            }
                            Text(
                                text = nextLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${trophy.currentProgress} / ${trophy.targetProgress} ${trophy.unitLabel}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (trophy.isUnlocked) tier.primaryColor else FlowCyanLight
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (trophy.isUnlocked) tier.primaryColor else FlowCyanLight,
                            trackColor = MaterialTheme.colorScheme.surface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${(progress * 100).toInt()}% concluído",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (trophy.isMaxTier) "Platina Completa!" else "+${trophy.nextXpBonus} XP ao evoluir",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = FlowAmberLight
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                        // Metas Crescentes: Bronze -> Prata -> Ouro -> Platina
                        Text(
                            text = "Metas Crescentes",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val materials = listOf(
                                TrophyMaterial.BRONZE,
                                TrophyMaterial.PRATA,
                                TrophyMaterial.OURO,
                                TrophyMaterial.PLATINA
                            )
                            materials.forEachIndexed { idx, mat ->
                                val goal = trophy.thresholds.getOrElse(idx) { 0 }
                                val reached = trophy.currentProgress >= goal
                                val isNextTarget = !reached && (idx == 0 || trophy.currentProgress >= trophy.thresholds[idx - 1])
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        reached -> mat.primaryColor.copy(alpha = 0.18f)
                                        isNextTarget -> MaterialTheme.colorScheme.surface
                                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        width = if (isNextTarget) 1.5.dp else 1.dp,
                                        color = when {
                                            reached -> mat.primaryColor.copy(alpha = 0.75f)
                                            isNextTarget -> mat.primaryColor.copy(alpha = 0.5f)
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = mat.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (reached || isNextTarget) mat.primaryColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (reached) "✓ $goal" else "$goal",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = if (reached) mat.primaryColor else MaterialTheme.colorScheme.onSurface.copy(alpha = if (isNextTarget) 0.9f else 0.5f),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = FlowCyanPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Fechar")
                }
            }
        }
    }
}

/**
 * C. Painel Oculto do Avaliador / Banca Acadêmica (Definições)
 */
@Composable
private fun EvaluatorSettingsDialog(
    viewModel: GutFlowViewModel,
    onRequestResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Default.School, contentDescription = null, tint = FlowCyanPrimary)
                Text(
                    text = "Painel do Avaliador (Banca)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Fundamentação Teórica da Matriz GUT",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = FlowCyanPrimary
                )
                Text(
                    text = "O GUTFlow adapta a matriz original de Charles H. Kepner e Benjamin B. Tregoe (1981) para produtividade pessoal, substituindo o jargão por 3 perguntas naturais e ocultando o cálculo G × U × T sob um termômetro reativo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Text(
                    text = "KPIs de Validação do MVP",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = FlowCyanPrimary
                )
                Text(
                    text = "• Taxa de adesão à recomendação da Matriz: ≥ 70%\n• Redução de tempo e sobrecarga cognitiva de priorização: 30%\n• Gamificação contemporânea não-punitiva para ancoragem de rotina.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Text(
                    text = "Configuração Google Play Billing (Monetização)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = GoldAccent
                )
                Text(
                    text = "IDs de produto configurados para a Google Play Console:\n• Assinatura Mensal: ${BillingProducts.SKU_PRO_MONTHLY}\n• Assinatura Anual: ${BillingProducts.SKU_PRO_ANNUAL}\n• Passe Vitalício (INAPP): ${BillingProducts.SKU_PRO_LIFETIME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider()

                Text(
                    text = "Demonstração para a Banca",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = FlowCyanPrimary
                )
                OutlinedButton(
                    onClick = {
                        viewModel.resetDemoData()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Carregar Tarefas de Demonstração")
                }
                OutlinedButton(
                    onClick = onRequestResetAll,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Zerar Atividades e Troféus", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Concluir")
            }
        }
    )
}

/**
 * Helper para calcular dinamicamente o nível metálico (Bronze -> Prata -> Ouro -> Platina)
 * e o progresso dentro da faixa atual de cada troféu.
 */
private fun calculateTrophy(
    id: String,
    title: String,
    description: String,
    icon: ImageVector,
    progress: Int,
    thresholds: List<Int>,
    unit: String,
    xpBase: Int
): TrophyItem {
    val bronzeGoal = thresholds[0]
    val silverGoal = thresholds[1]
    val goldGoal = thresholds[2]
    val platinumGoal = thresholds[3]

    val isUnlocked = progress >= bronzeGoal
    val isMaxTier = progress >= platinumGoal

    val currentTier = when {
        progress >= platinumGoal -> TrophyMaterial.PLATINA
        progress >= goldGoal -> TrophyMaterial.OURO
        progress >= silverGoal -> TrophyMaterial.PRATA
        else -> TrophyMaterial.BRONZE
    }

    val nextTier = when {
        !isUnlocked -> TrophyMaterial.BRONZE
        currentTier == TrophyMaterial.BRONZE -> TrophyMaterial.PRATA
        currentTier == TrophyMaterial.PRATA -> TrophyMaterial.OURO
        currentTier == TrophyMaterial.OURO -> TrophyMaterial.PLATINA
        else -> null
    }

    val tierStart = when {
        !isUnlocked -> 0
        currentTier == TrophyMaterial.BRONZE -> bronzeGoal
        currentTier == TrophyMaterial.PRATA -> silverGoal
        currentTier == TrophyMaterial.OURO -> goldGoal
        else -> platinumGoal
    }

    val target = when {
        !isUnlocked -> bronzeGoal
        currentTier == TrophyMaterial.BRONZE -> silverGoal
        currentTier == TrophyMaterial.PRATA -> goldGoal
        currentTier == TrophyMaterial.OURO -> platinumGoal
        else -> platinumGoal
    }

    val nextXp = when {
        !isUnlocked -> xpBase
        currentTier == TrophyMaterial.BRONZE -> xpBase + 40
        currentTier == TrophyMaterial.PRATA -> xpBase + 90
        currentTier == TrophyMaterial.OURO -> xpBase + 160
        else -> 0
    }

    return TrophyItem(
        id = id,
        title = title,
        description = description,
        icon = icon,
        currentTier = currentTier,
        nextTier = nextTier,
        currentProgress = progress,
        tierStartProgress = tierStart,
        targetProgress = target,
        thresholds = thresholds,
        unitLabel = unit,
        nextXpBonus = nextXp,
        isUnlocked = isUnlocked,
        isMaxTier = isMaxTier
    )
}

@Composable
private fun ProfileMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            // Fonte ExtraBold e cor primária azul para destaque máximo no ecrã escuro
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp
                ),
                color = FlowCyanPrimary
            )
            Text(text = title, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
