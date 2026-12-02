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

## Design Direction (Disepakati)
- **Beranda & Shell:** Pusaka-style (header siluet bertekstur adaptif mode usaha, hero card omzet bertekstur grid/lengkung halus, strip shift/aksi pill, ikon squircle warna terkurasi, bottom nav dengan tombol tengah `Kasir` menonjol; dark mode tetap nyaman).
- **Kasir (`PosV2Screen`):** Moka / Majoo / Luna style (Grid Foto / List Padat / Meja, Split Screen tablet `>=600dp`, Custom Nominal, Grosir otomatis & nego, Qty desimal).
- **Web Menu (`web/index.html`):** QR Order Mie Gacoan style (list-first kategori, tombol `+ Tambah` langsung di baris, **1 aktivitas 2 hasil**: 1 klik Checkout langsung buka WA toko + masuk notif Android bersuara di kasir dengan kode order sama).
- **Catatan:** Varian produk TIDAK dipakai (cukup catatan item + Bundling).

## Arsitektur & Konvensi
- **DI:** Manual via `AppContainer` di `IyonzApp` (tanpa Hilt).
- **Mode & Saklar Fitur (`core/BusinessConfig.kt`):** `BusinessMode` (`CULINARY_RESTO`, `CULINARY_CART`, `GROCERY`, `RETAIL`, `SERVICE`, `CUSTOM`), `BusinessConfigState`, semua fitur independen On/Off, disimpan di `PrefRepository` + sync ke Firestore `businesses/{uid}.businessConfig`.
- **Auth 2 Lapis:** `SessionManager`, `AppAccess` (RBAC checklist), `PinHasher` + `PinLockGuard`. Setup Usaha 2 langkah (`BusinessSetupScreen`) muncul khusus pemilik baru (`isNewBusiness == true`).
- **Offline-First Sync:** `SyncCoordinator` push/pull ke Firestore `businesses/{uid}/...` dan `stores/{slug}/...`.

## Database (`IyonzDatabase` v2 - 21 Entities)
- Team & Setup: `OutletEntity`, `StoreTableEntity`, `StaffEntity`, `AuditEntryEntity`, `LocalPrefEntity`
- Catalog & Stock: `CategoryEntity`, `ProductEntity` (+ `unit`, `wholesaleMinQty`, `wholesalePrice`), `OutletStockEntity` (`Double`), `StockMovementEntity` (`Double`), `BundleEntity`, `BundleGroupEntity`, `BundleOptionEntity`
- Transaksi & Dapur/Proses: `OrderEntity`, `OrderItemEntity` (`qty: Double`, `unit`), `WebOrderInboxEntity`
- Finance & CRM: `ExpenseCategoryEntity`, `ExpenseEntity`, `ShiftEntity`, `MemberEntity`, `MemberTxEntity`, `VoucherEntity`

## Navigasi (`MainActivity.kt`)
- Root: `auth`, `business_setup`, `device_outlet`, `pin`, `main`
- Tabs: `tab_home`, `tab_pos`, `tab_activity`, `tab_manage`
- Sub-routes: `pos_checkout`, `pos_success/{orderId}`, `manage_business_settings`, `manage_catalog/{tab}`, `manage_note_import`, `manage_bundles`, `manage_expense`, `manage_report`, `manage_shift`, `manage_team`, `manage_web_store`, `manage_printer`, `manage_theme_backup`, `manage_audit`
