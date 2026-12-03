package com.edutrack.app.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edutrack.app.ui.theme.EduBlue
import com.edutrack.app.ui.theme.SuccessGreen
import com.edutrack.app.ui.theme.WarningAmber

private data class TutorialSlide(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val description: String,
    val tip: String
)

private val tutorialSlides = listOf(
    TutorialSlide(
        icon = Icons.Rounded.Home,
        badge = "1 of 6 • Home Tab",
        title = "Your Academic Dashboard",
        description = "Track your overall syllabus completion, subject-wise progress bars, completed vs. remaining chapters, study streak, exam countdown, and topics you are currently studying—all at a glance.",
        tip = "Tip: Tap the swap icon (⇄) in the top-right bar anytime to run multiple journeys separately (e.g., Class 11 Boards + NEET UG)."
    ),
    TutorialSlide(
        icon = Icons.Rounded.MenuBook,
        badge = "2 of 6 • Syllabus Tab",
        title = "Automatic Syllabus & 4-State Tracking",
        description = "Browse preloaded subjects, chapters, and topics. Every topic has four one-tap states: Todo, Active, Done, and Revise. Progress percentages update automatically from real topic statuses.",
        tip = "Tip: Missing a chapter or elective? Use Add Subject / Chapter / Topic to add custom items without altering official syllabus data."
    ),
    TutorialSlide(
        icon = Icons.Rounded.Timeline,
        badge = "3 of 6 • Roadmap Tab",
        title = "Milestones & Achievements",
        description = "Watch your preparation unfold along a visual timeline from Journey Started → First Chapter → 10 Chapters → 25% → 50% → 75% → 100%, unlocking achievement badges as you hit real study goals.",
        tip = "Tip: Every milestone and badge unlocks strictly from verified progress saved on your device."
    ),
    TutorialSlide(
        icon = Icons.Rounded.CalendarMonth,
        badge = "4 of 6 • Planner Tab",
        title = "Planner, Revision Centre & Countdowns",
        description = "Switch between three sub-tabs at the top: Planner (daily missions, weekly goals & offline reminders), Revision (1-3-7-14-30 day spaced repetition), and Countdowns (track multiple exam dates).",
        tip = "Tip: Completing a revision cycle never overwrites your original syllabus completion status."
    ),
    TutorialSlide(
        icon = Icons.Rounded.BarChart,
        badge = "5 of 6 • Stats & Settings",
        title = "Analytics, JSON Backup & PDF Reports",
        description = "View your 7-day activity bars, 30-day trend, 28-day consistency heatmap, and revision metrics. Export a clean Academic Progress PDF or save a full JSON backup anytime from Settings.",
        tip = "Tip: Export a JSON backup periodically so you can restore your data if you ever change phones."
    ),
    TutorialSlide(
        icon = Icons.Rounded.Warning,
        badge = "6 of 6 • Important Note",
        title = "Verify Syllabus With Your Textbook",
        description = "EduTrack fetches and bundles syllabus structures from publicly available open-source educational references (NCERT, CBSE, NMC/NTA & board outlines). Please cross-check chapters once with your official textbook or school circular.",
        tip = "Tip: You can reopen this guide or read Terms & Conditions anytime from Settings or the (?) icon."
    )
)

@Composable
fun AppTutorialDialog(
    onDismiss: () -> Unit,
    onOpenTerms: () -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    val slide = tutorialSlides[pageIndex]
    val isLast = pageIndex == tutorialSlides.lastIndex

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isLast) WarningAmber.copy(alpha = 0.16f)
                            else EduBlue.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = slide.icon,
                        contentDescription = null,
                        tint = if (isLast) WarningAmber else EduBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = slide.badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLast) WarningAmber else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = slide.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = slide.tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                if (isLast) {
                    TextButton(onClick = onOpenTerms) {
                        Icon(Icons.Rounded.Gavel, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Read Terms & Conditions")
                    }
                }
                // Step indicator dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tutorialSlides.indices.forEach { idx ->
                        val active = idx == pageIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(if (active) 9.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isLast) onDismiss() else pageIndex++
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (isLast) "Start Using EduTrack" else "Next")
            }
        },
        dismissButton = {
            if (pageIndex > 0) {
                TextButton(onClick = { pageIndex-- }) { Text("Back") }
            } else {
                TextButton(onClick = onDismiss) { Text("Skip") }
            }
        }
    )
}

@Composable
fun TermsAndConditionsDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Terms & Conditions")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Highlighted Open-Source Syllabus Verification Notice
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = WarningAmber.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Important: Verify Syllabus With Your Textbook",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarningAmber
                            )
                        }
                        Text(
                            text = "Preloaded syllabi in EduTrack have been compiled and fetched from publicly available open-source educational curricula (NCERT, CBSE, NMC/NTA, state board outlines, and public study frameworks). Education boards frequently update, add, or rationalise chapters. Please cross-check your loaded syllabus once against your official printed textbook, school syllabus, or latest board/exam circular. You can add any missing topic or archive removed chapters anytime using Custom Add.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                TermsSection(
                    heading = "1. Independent Academic Tool",
                    body = "EduTrack is an independent study-planning and progress-tracking application developed by Shahalam Laskar. It is not officially affiliated with, endorsed by, or sponsored by NCERT, CBSE, ICSE/ISC, ASSEB/SEBA/AHSEC, NTA, NMC, UPSC, or any coaching institution."
                )

                TermsSection(
                    heading = "2. Local Offline Storage & Backups",
                    body = "EduTrack operates 100% offline. All academic journeys, progress logs, tasks, revisions, and custom topics are stored strictly on your device. Because no cloud account is used, you are responsible for exporting periodic JSON backups (Settings → Export JSON) to prevent data loss if you uninstall the app or switch devices."
                )

                TermsSection(
                    heading = "3. Privacy Guarantee",
                    body = "EduTrack does not collect personal data, does not require login, displays zero advertisements, and contains no third-party analytics or tracking SDKs. Optional missing-syllabus reports only open your device's email app with your explicit action."
                )

                TermsSection(
                    heading = "4. Academic Responsibility",
                    body = "EduTrack is provided \"as is\" to help organize your study workflow. Final examination preparation, official syllabus verification, and exam date confirmation remain the responsibility of the student."
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SuccessGreen.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Developer Contact: Shahalam Laskar • shahalamlaskar.official@gmail.com • shahalamlaskar.click",
                        style = MaterialTheme.typography.labelMedium,
                        color = SuccessGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                Text("I Understand")
            }
        }
    )
}

@Composable
private fun TermsSection(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
