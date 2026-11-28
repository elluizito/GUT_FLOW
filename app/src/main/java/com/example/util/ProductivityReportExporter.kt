package com.example.util

import android.content.Context
import android.content.Intent
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.UserProfileEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exportador real de relatório de produtividade GUT (recurso GUTFlow Pro)
 * usando o compartilhamento nativo do Android (sem permissões extras de armazenamento).
 */
object ProductivityReportExporter {

    fun shareProductivityReport(
        context: Context,
        profile: UserProfileEntity,
        pendingTasks: List<TaskEntity>,
        completedTasks: List<TaskEntity>,
        planName: String
    ): Boolean {
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        val totalTasks = pendingTasks.size + completedTasks.size
        val completionRate = if (totalTasks > 0) (completedTasks.size * 100) / totalTasks else 0

        val reportText = buildString {
            appendLine("══════════════════════════════════")
            appendLine("RELATÓRIO DE PRODUTIVIDADE — GUTFlow")
            appendLine("Plano: $planName | Gerado em: $dateStr")
            appendLine("══════════════════════════════════")
            appendLine()
            appendLine("📊 MÉTRICAS DE IMPACTO")
            appendLine("• Nível Atual: ${profile.level} (${profile.levelTitle}) — ${profile.xp} XP")
            appendLine("• Sequência Ativa (Streak): ${profile.currentStreak} dia(s)")
            appendLine("• Tarefas Concluídas: ${profile.completedTasksCount} ($completionRate% de conclusão)")
            appendLine("• Crises Mitigadas (GUT ≥ 60): ${profile.criticalTasksSolved}")
            appendLine("• Tempo Total em Foco Pomodoro: ${profile.totalFocusMinutes} min")
            appendLine()
            appendLine("🔥 TOP PRIORIDADES PENDENTES (${pendingTasks.size})")
            if (pendingTasks.isEmpty()) {
                appendLine("  Nenhuma tarefa pendente no momento.")
            } else {
                pendingTasks.take(10).forEachIndexed { index, task ->
                    appendLine("  ${index + 1}. [${task.priorityLevel.label} | GUT ${task.gutScore}] ${task.title} (${task.category})")
                }
            }
            appendLine()
            appendLine("✅ ÚLTIMAS MISSÕES CONCLUÍDAS (${completedTasks.size})")
            if (completedTasks.isEmpty()) {
                appendLine("  Nenhuma tarefa concluída registrada.")
            } else {
                completedTasks.take(10).forEach { task ->
                    appendLine("  • [GUT ${task.gutScore}] ${task.title} (${task.category})")
                }
            }
            appendLine()
            appendLine("Gerado pelo aplicativo GUTFlow — Matriz GUT & Foco Pomodoro.")
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Relatório de Produtividade GUTFlow ($dateStr)")
            putExtra(Intent.EXTRA_TEXT, reportText)
        }

        val chooser = Intent.createChooser(shareIntent, "Exportar Relatório GUTFlow Pro").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
