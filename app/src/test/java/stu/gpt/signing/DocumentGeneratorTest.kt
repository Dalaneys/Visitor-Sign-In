package stu.gpt.signing

import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.Test
import stu.gpt.signing.data.HistoryEntry
import java.io.FileOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class DocumentGeneratorTest {

    @Test
    fun generateDocx() {
        val docxFile = File("Sign-In_v5.0_User_Guide.docx")
        XWPFDocument().use { doc ->
            val p1 = doc.createParagraph()
            val r1 = p1.createRun()
            r1.setText("Sign-In v5.0 – Professional User & Technical Guide")
            r1.isBold = true
            r1.fontSize = 20
            r1.color = "1F4E78"

            val pIntro = doc.createParagraph()
            pIntro.createRun().setText("This comprehensive guide covers installation, configuration, themes, data management, tablet auto-start troubleshooting, and sign-in safeguards for Sign-In v5.0.")

            addSection(doc, "1. Main Screen & Sign-In Safeguards", listOf(
                "Name entry with predictive dropdown from the Members database.",
                "Duplicate prevention safeguard: pops up an 'Already Signed In' warning and resets the name box if someone tries to check in twice.",
                "Guest validation rule (AA AAA format).",
                "Role and Location selection."
            ))

            addSection(doc, "2. Theme Modes & RGB Color Engine", listOf(
                "Four mode-driven themes from left to right: Theatre (#2BBCF2), Rehearsals (#75FDB4), Youth (#85EFC8), and Dark (#71A0F1).",
                "Built-in RGB color selection engine with real-time sliders and live color preview.",
                "Automatic high-contrast text coloring based on perceptual luminance (white on dark backgrounds, black on light backgrounds)."
            ))

            addSection(doc, "3. Tablet Auto-Start & Battery Optimization", listOf(
                "App automatically starts up and shows over the lock screen on device reboot.",
                "Tablet Note: On certain tablets (Samsung, Lenovo, etc.), OEM background process managers may terminate apps launched automatically via boot receivers. To ensure reliability, go to Settings > Apps > Sign-In v4.3 > Battery, set it to 'Unrestricted', and enable Auto-start / Allow background activity in device care."
            ))

            addSection(doc, "4. Data Management & Warehouse Mode", listOf(
                "Excel (.xlsx) integration stored in Documents/Sign-In Data/.",
                "Members (Cols A & B), Cast (Row 1 Title, Row 2 Date, Row 3+ Names), Roles, Locations, Titles, Questions, Meetings, and Battery.",
                "Warehouse mode switchable in Admin for dedicated Warehouse worksheets."
            ))

            addSection(doc, "5. Battery Monitoring System & Meetings", listOf(
                "Real-time monitoring via Android BroadcastReceiver (Intent.ACTION_BATTERY_CHANGED) tracking battery percentage and charging state.",
                "Configurable via Excel 'Battery' worksheet in Settings workbook (Cell B2: Admin level e.g. 30%, Cell B3: Email level e.g. 12%, Cell B4: Email override, Cells B5-B8: SMTP configuration).",
                "Meetings worksheet configures Theatre Meeting Duration (Cell B2) and Warehouse Meeting Duration (Cell B3).",
                "Three severity tiers with High Priority email tagging (Level 1: Admin log warning, Level 2: Light yellow banner, Level 3: Bright yellow critical banner with red border and automatic High Priority SMTP alert email).",
                "Automatic reset and banner hiding when plugged into external power."
            ))

            FileOutputStream(docxFile).use { out ->
                doc.write(out)
            }
        }
    }

    @Test
    fun generate3DaysRecords() {
        val now = LocalDateTime.now()
        val zone = ZoneId.systemDefault()
        
        val sampleEntries = listOf(
            HistoryEntry("Alice Smith", "Director", now.minusDays(0).withHour(9).toInstant(zone.rules.getOffset(now)).toEpochMilli(), now.minusDays(0).withHour(12).toInstant(zone.rules.getOffset(now)).toEpochMilli(), "AB12 CDE"),
            HistoryEntry("Bob Jones", "Cast", now.minusDays(1).withHour(10).toInstant(zone.rules.getOffset(now)).toEpochMilli(), now.minusDays(1).withHour(14).toInstant(zone.rules.getOffset(now)).toEpochMilli(), "XY65 ZW"),
            HistoryEntry("Charlie Brown", "Stage Crew", now.minusDays(2).withHour(11).toInstant(zone.rules.getOffset(now)).toEpochMilli(), now.minusDays(2).withHour(15).toInstant(zone.rules.getOffset(now)).toEpochMilli(), null)
        )

        for (i in 0..2) {
            val targetDate = now.minusDays(i.toLong())
            val targetDateStr = targetDate.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
            val file = File("Records_${targetDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}.txt")
            
            val dayEntries = sampleEntries.take(i + 1)
            val content = buildString {
                append("Sign-In Records for $targetDateStr (Previous 24hrs)\n")
                append("Generated at: ${targetDate.format(DateTimeFormatter.ofPattern("HH:mm:ss"))} (Single daily file updated in place)\n")
                append("-".repeat(65) + "\n")
                append(String.format("%-25s %-20s %-12s %-8s %-8s %-12s\n", "Name", "Role/Loc", "Date", "In", "Out", "Reg"))
                
                dayEntries.forEach { entry ->
                    val arrivalDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(entry.arrivalEpochMillis), zone)
                    val departureDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(entry.departureEpochMillis), zone)
                    append(String.format("%-25s %-20s %-12s %-8s %-8s %-12s\n",
                        entry.name.take(24),
                        entry.roleOrLocation.take(19),
                        arrivalDt.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")),
                        arrivalDt.format(DateTimeFormatter.ofPattern("HH:mm")),
                        departureDt.format(DateTimeFormatter.ofPattern("HH:mm")),
                        entry.vehicleReg ?: ""
                    ))
                }
            }
            file.writeText(content)
        }
    }

    @Test
    fun generate10SampleEvents() {
        val dateStr = "2026-11-30"
        
        // 1. Battery Log with 10 sample entries & ASCII graphs
        val batteryFile = File("Battery_$dateStr.txt")
        val batteryLines = listOf(
            "[2026-11-30 08:00:00] [████████████████████] 100% | Status: Plugged In / Charging",
            "[2026-11-30 09:00:00] [████████████████████] 100% | Status: Plugged In / Charging",
            "[2026-11-30 10:00:00] [████████████████    ]  80% | Status: Running on Battery",
            "[2026-11-30 11:00:00] [████████████        ]  60% | Status: Running on Battery",
            "[2026-11-30 12:00:00] [██████████          ]  50% | Status: Running on Battery",
            "[2026-11-30 13:00:00] [████████            ]  40% | Status: Running on Battery",
            "[2026-11-30 14:00:00] [██████              ]  30% | Status: Running on Battery (Level 1 Admin Warning)",
            "[2026-11-30 15:00:00] [████                ]  20% | Status: Running on Battery (Level 2 Critical Banner)",
            "[2026-11-30 16:00:00] [██                  ]  12% | Status: Running on Battery (Level 3 Critical SMTP Email Sent)",
            "[2026-11-30 17:00:00] [████████████████████] 100% | Status: Plugged In / Charging (Reset)"
        )
        batteryFile.writeText(batteryLines.joinToString("\n") + "\n")

        // 2. Admin Logs with 10 sample entries
        val adminLogFile = File("Admin_logs_$dateStr.txt")
        val adminLines = listOf(
            "[2026-11-30 08:00:00] App started successfully. Version 5.1.",
            "[2026-11-30 08:05:12] Settings workbook loaded successfully: Locations, Roles, Questions, Meetings, Titles, Battery worksheets parsed.",
            "[2026-11-30 08:30:45] Cast list updated from Excel: 39 members loaded.",
            "[2026-11-30 09:00:22] Hourly maintenance check completed. All database connections healthy.",
            "[2026-11-30 10:15:00] Battery Warning Level 1 triggered (Battery at 30%). Logged to admin records.",
            "[2026-11-30 11:00:44] Meeting Mode activated for Theatre (Duration: 3 hours).",
            "[2026-11-30 12:45:10] Manual Email Test initiated from Admin panel. SMTP test message sent successfully to recipient.",
            "[2026-11-30 14:20:11] Screen Saver activated due to inactivity timeout (15 minutes).",
            "[2026-11-30 16:05:30] Daily operational records pruned successfully (retained 30 days).",
            "[2026-11-30 17:00:00] Hourly refresh cycle executed. Battery monitoring active (Retention: 3 days, Cell B10)."
        )
        adminLogFile.writeText(adminLines.joinToString("\n") + "\n")

        // 3. Sign-In / Sign-Out Records with 10 sample entries
        val recordsFile = File("Records_$dateStr.txt")
        val recordsContent = buildString {
            append("Sign-In Records for 30-11-2026 (Operational Day: 04:01 AM to 04:00 AM next day)\n")
            append("Generated at: 17:00:00 (10 Sample Sign-In/Sign-Out Records)\n")
            append("-".repeat(75) + "\n")
            append(String.format("%-25s %-20s %-12s %-8s %-8s %-12s\n", "Name", "Role/Loc", "Date", "In", "Out", "Reg"))
            
            val recordEntries = listOf(
                Triple("Alice Smith", "Director", "08:15 / 12:30 / AB12 CDE"),
                Triple("Bob Jones", "Cast", "08:30 / 13:45 / XY65 ZW"),
                Triple("Charlie Brown", "Stage Crew", "09:00 / 15:00 / "),
                Triple("Diana Prince", "Cast", "09:15 / 16:30 / BAT 999"),
                Triple("Ethan Hunt", "Cast", "09:30 / 17:15 / MIM 404"),
                Triple("Fiona Gallagher", "Understudy", "10:00 / 18:00 / CHI 123"),
                Triple("George Lucas", "Lighting", "10:15 / 18:30 / "),
                Triple("Hannah Abbott", "Sound", "10:30 / 19:00 / SND 007"),
                Triple("Ian Malcolm", "Cast", "11:00 / 19:30 / DIN 010"),
                Triple("Jane Doe", "Guest", "11:30 / 12:00 / GUEST 1")
            )
            
            recordEntries.forEach { (name, role, details) ->
                val parts = details.split(" / ")
                append(String.format("%-25s %-20s %-12s %-8s %-8s %-12s\n",
                    name.take(24),
                    role.take(19),
                    "30-11-2026",
                    parts[0],
                    parts[1],
                    parts[2]
                ))
            }
        }
        recordsFile.writeText(recordsContent)
    }

    private fun addSection(doc: XWPFDocument, title: String, bullets: List<String>) {
        val pTitle = doc.createParagraph()
        pTitle.setSpacingBefore(200)
        val rTitle = pTitle.createRun()
        rTitle.setText(title)
        rTitle.isBold = true
        rTitle.fontSize = 14
        rTitle.color = "2F5597"

        for (bullet in bullets) {
            val pB = doc.createParagraph()
            pB.style = "ListBullet"
            val rB = pB.createRun()
            rB.setText(bullet)
            rB.fontSize = 11
        }
    }
}
