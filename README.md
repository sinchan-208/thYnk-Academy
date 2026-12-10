# thYnk. Academy — beyond rote (Android)

Native Android application for **thYnk. Academy**, rewritten in **Kotlin** and **Jetpack Compose (Material 3)**.

## Features

- **Role-Based Access Control**
  - **Teacher**: 10-character alphanumeric password login (`THYNK2026A` demo password) with full analytics, attendance & marks registers, study material uploads, and student admissions management.
  - **Student**: Batch + unique User ID (`STU-XXX`) + 10-digit numeric password login, scoped exclusively to the signed-in student's individual dashboard, report card, and class-filtered study materials.
- **Dashboard & Analytics**:
  - Individual student KPIs, 4-week test score breakdown, interactive weekly bar and monthly trend charts rendered with Compose `Canvas`, and daily attendance logs.
  - Publisher batch-wide analytics across 6 academic batches, collapsible staff attendance summary, and student performance drill-down cards.
- **Study Notes & Attachments**:
  - Subject, class, week, and search filters with an in-app material reader modal and Storage Access Framework (`OpenDocument`) attachments for publisher uploads.
- **Marks & Attendance Registers (Publisher)**:
  - Student daily attendance (`Present` / `Absent` / `Late`) with bulk "Mark All Present" and sticky unsaved-edits banner.
  - Staff daily attendance (`Present` / `Absent` / `Half-Day`) with remarks.
  - Weekly test marks entry with adjustable maximum marks (`20, 25, 30, 50, 100` presets or custom `1..1000`), absent toggle, and saved-records history jump modal.
- **Admissions & Inquiries (Publisher)**:
  - Inquiry pipeline filtering (`New Inquiry`, `Counseling Scheduled`, `Confirmed`, `On Hold`), add/edit inquiry modal, and one-tap **Confirm & Enroll** generating `STU-XXX` IDs and 10-digit portal credentials.
- **Native Exports & Offline Storage**:
  - Offline-first JSON persistence (`thynk_academy_data_v4.json`) paired with `DataStore` session preferences and live `ConnectivityManager` offline indicator.
  - Native PDF (`android.graphics.pdf.PdfDocument`), Excel (`.xlsx` OOXML), Word (`.docx` OOXML), and `.txt` study material exports shared via Android `FileProvider`.

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- AGP 9.1.1 / Gradle 9.3.1 / Compile & Target SDK 36 / Min SDK 26
- AndroidX DataStore Preferences & Lifecycle ViewModel Compose
- Bundled Google Fonts (`DynaPuff`, `Plus Jakarta Sans`, `DM Sans`, `JetBrains Mono`)

## Build

```bash
./gradlew assembleDebug
```
