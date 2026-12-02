# AI_CONTEXT: iyonzkasir v2.0

## Dev & Build Environment
- **Coding:** GitHub Codespaces (tanpa `./gradlew` & tanpa Android Studio lokal; edit via `cat << 'EOF'` 1 blok per tahap)
- **Build APK:** GitHub Actions CI (`Mrunited22/Kasirkubaru`, branch `main`) via `git push`
- **Firebase:** Project `iyonzkasirv2` (Spark Plan), Web Menu Live `https://iyonzkasirv2.web.app`

## Tech Stack
- Kotlin 2.0.20, Jetpack Compose (BOM 2024.09.03, Material 3), Navigation Compose, Coil
- Room DB 2.6.1 (KSP, `version = 2`, `MIGRATION_1_2`), WorkManager, OkHttp 4.12.0
- CameraX 1.4.2 + ML Kit Barcode 17.3.0, Bluetooth ESC/POS (`ThermalPrinter`)
- Firebase Auth (Email + Google Credential Manager), Firestore, Crashlytics
- Gemini REST API (`NoteImportHelper`) + Android Speech Recognizer
- Web Menu: `web/index.html` (vanilla HTML/JS/CSS + Firestore)

## Design System (Pusaka-style Beranda + Moka/Majoo POS + Gacoan Web)
- **Canvas (`AppColors.canvas`):** `#F5F6FA` (Light) / `#111214` (Dark)
- **Card (`AppColors.card`):** `#FFFFFF` (Light) / `#1B1C20` (Dark), `1.dp` border `AppColors.border`
- **Komponen Tekstur (`core/Theme.kt`):** `TexturedHeaderBackground`, `TexturedHeroCard`, `TexturedStripCard`, `SquircleMenuTile` (`SquircleColors`), `SegmentedPillTabs`, `CleanCard`, `CleanFilterPill`, `EmptyPlaceholder`, `TextStyle.tabular()`
- **Bottom Nav (`MainActivity.kt`):** 5-slot simetris (`Beranda | Aktivitas | [Kasir timbul] | Laporan | Kelola`) menyesuaikan RBAC & saklar fitur.
- **Catatan:** Varian produk TIDAK dipakai (cukup catatan item + Bundling).

## Arsitektur & Database (`IyonzDatabase` v2 - 21 Entities)
- **Mode & Saklar (`core/BusinessConfig.kt`):** `BusinessMode`, `BusinessConfigState`, `PrefRepository`, sync Firestore `businesses/{uid}.businessConfig`.
- **Auth 2 Lapis:** `SessionManager`, `AppAccess`, `PinHasher` + `PinLockGuard`, `BusinessSetupScreen` (2 langkah).
- **Tables:** `OutletEntity`, `StoreTableEntity`, `StaffEntity`, `AuditEntryEntity`, `LocalPrefEntity`, `CategoryEntity`, `ProductEntity` (`unit`, `wholesaleMinQty`, `wholesalePrice`), `OutletStockEntity` (`Double`), `StockMovementEntity` (`Double`), `Bundle*`, `OrderEntity`, `OrderItemEntity` (`qty: Double`, `unit`), `WebOrderInboxEntity`, `Expense*`, `ShiftEntity`, `Member*`, `VoucherEntity`.

## Navigasi (`MainActivity.kt`)
- Root: `auth`, `business_setup`, `device_outlet`, `pin`, `main`
- Tabs: `tab_home`, `tab_pos`, `tab_activity`, `tab_report`, `tab_manage`
- Sub-routes: `pos_checkout`, `pos_success/{orderId}`, `manage_business_settings`, `manage_catalog/{tab}`, `manage_note_import`, `manage_bundles`, `manage_expense`, `manage_report`, `manage_shift`, `manage_team`, `manage_web_store`, `manage_printer`, `manage_theme_backup`, `manage_audit`
