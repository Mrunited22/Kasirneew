# AI_CONTEXT: iyonzkasir v2.0

## Dev & Build Environment
- **Coding:** GitHub Codespaces (tanpa `./gradlew` & tanpa Android Studio lokal; kirim `cat << 'EOF'` maks 1 blok sedang per tahap)
- **Build APK:** GitHub Actions CI (`Mrunited22/Kasirkubaru`, branch `main`) via `git push`
- **Firebase:** Project `iyonzkasirv2` (Spark Plan), Web Menu Live `https://iyonzkasirv2.web.app`

## Tech Stack
- Kotlin 2.0.20, Jetpack Compose (BOM 2024.09.03, Material 3), Navigation Compose, Coil
- Room DB 2.6.1 (KSP, `version = 3`, `MIGRATION_1_2`, `MIGRATION_2_3`), WorkManager, OkHttp 4.12.0
- CameraX 1.4.2 + ML Kit Barcode 17.3.0, Bluetooth ESC/POS (`ThermalPrinter`)
- Firebase Auth (Email + Google Credential Manager), Firestore, Crashlytics
- Gemini REST API (`NoteImportHelper`: `gemini-3.5-flash-lite`, `gemini-3.8-flash`) + Android Speech Recognizer
- Web Menu: `web/index.html` (vanilla HTML/JS/CSS + Firestore, Gacoan-style)

## Design System
- **Beranda & Shell:** Pusaka-style (`core/Theme.kt`: `TexturedHeaderBackground`, `TexturedHeroCard`, `TexturedStripCard`, `SquircleMenuTile`, `SegmentedPillTabs`, `SquircleColors`) + `RaisedCenterBottomBar` (`MainActivity.kt`)
- **Kasir (`PosV2Screen` & `PosCheckoutScreen`):** Moka/Majoo/Luna style (Grid / List Padat / Meja Visual, Split Screen tablet `>=680dp`, Custom Nominal `+Rp`, Qty Desimal, Nego Harga, Struk Dapur Checker)
- **Web Menu (`web/index.html`):** QR Order Mie Gacoan style (list-first, `+ Tambah` langsung, adaptif mode toko, **"1 Aktivitas 2 Hasil"**: WA toko + notif kasir real-time)
- **Catatan:** Varian produk TIDAK dipakai (pakai catatan item + Bundling).

## Arsitektur & Database (`IyonzDatabase` v3 - 21 Entities)
- **Mode & Saklar (`core/BusinessConfig.kt`):** `BusinessMode`, `BusinessConfigState`, `PrefRepository`, sync Firestore `businesses/{uid}.businessConfig`.
- **Multi-Cabang Web + Notif:** `OutletEntity.webSlug` (setiap cabang bisa punya slug & WA berbeda), `WebOrderNotifier` (`POST_NOTIFICATIONS` + in-app banner di `MainActivity`).
- **Shift Kasir:** `ShiftV2Screen` mendukung deteksi serah terima shift antar kasir & pengingat di `HomeV2Screen`.

## Navigasi (`MainActivity.kt`)
- Root: `auth`, `business_setup`, `device_outlet`, `pin`, `main`
- Tabs: `tab_home`, `tab_pos`, `tab_activity`, `tab_report`, `tab_manage`
- Sub-routes: `pos_checkout`, `pos_success/{orderId}`, `manage_business_settings`, `manage_catalog/{tab}`, `manage_note_import`, `manage_bundles`, `manage_expense`, `manage_report`, `manage_shift`, `manage_team`, `manage_web_store`, `manage_printer`, `manage_theme_backup`, `manage_audit`
