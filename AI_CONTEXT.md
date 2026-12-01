# AI_CONTEXT: iyonzkasir v2.0

## Dev & Build Environment
- **Coding:** GitHub Codespaces (tanpa Android Studio lokal / tanpa Compose Preview)
- **Build APK:** GitHub Actions CI (`Mrunited22/Kasirkubaru`, branch `main`)
- **Terminal Check:** `./gradlew compileDebugKotlin`
- **Firebase:** Project `iyonzkasirv2` (Spark Plan), Web Menu Live `https://iyonzkasirv2.web.app`

## Tech Stack
- Kotlin 2.0.20, Jetpack Compose (BOM 2024.09.03, Material 3), Navigation Compose, Coil
- Room DB 2.6.1 (KSP), WorkManager, OkHttp 4.12.0
- CameraX 1.4.2 + ML Kit Barcode 17.3.0, Bluetooth ESC/POS (`ThermalPrinter`)
- Firebase Auth (Email + Google Credential Manager), Firestore, Crashlytics
- Web Menu: `web/index.html` (vanilla HTML/JS/CSS + Firestore)

## Design System (Clean Warm Bone-White & Stone Grey)
- **Canvas (`AppColors.canvas`):** `#F7F6F2` (Light) / `#111110` (Dark)
- **Card (`AppColors.card`):** `#FFFFFF` (Light) / `#1B1A18` (Dark), `1.dp` hairline border `AppColors.border` (`#E6E3DC`), `0.dp` shadow
- **Alt Surface (`AppColors.cardAlt`):** `#EFEDE7` (Light) / `#262421` (Dark)
- **Ink:** `AppColors.ink` (`#191815`), `AppColors.inkMuted` (`#6E6A61`)
- **Primitives (`core/Theme.kt`):** `CleanCard`, `CleanFilterPill`, `EmptyPlaceholder`, `TextStyle.tabular()`
- **Aturan:** Hindari gradien besar, shadow tebal, atau warna-warni berlebihan; gunakan `AppColors.brand` secara hemat untuk CTA utama & status aktif.

## Arsitektur & Konvensi
- **DI:** Manual via `AppContainer` di `IyonzApp` (tanpa Hilt).
- **Auth 2 Lapis:** `SessionManager` (`businessId`, `deviceOutletId`, `viewingOutletId`, `ActiveSessionUser`), `AppAccess` (RBAC checklist), `PinHasher` + `PinLockGuard`.
- **Offline-First Sync:** Semua tabel punya `syncStatus` (`PENDING`/`SYNCED`). `SyncCoordinator` push/pull ke Firestore `businesses/{uid}/...` dan `stores/{slug}/...`. Foto produk/paket dikompres Base64 via `ImageHelper`.

## Database (`IyonzDatabase` - 20 Entities)
- Team: `OutletEntity`, `StaffEntity`, `AuditEntryEntity`, `LocalPrefEntity`
- Catalog & Stock: `CategoryEntity`, `ProductEntity`, `OutletStockEntity`, `StockMovementEntity`, `BundleEntity`, `BundleGroupEntity`, `BundleOptionEntity`
- Transaksi & Dapur: `OrderEntity`, `OrderItemEntity`, `WebOrderInboxEntity`
- Finance & CRM: `ExpenseCategoryEntity`, `ExpenseEntity`, `ShiftEntity`, `MemberEntity`, `MemberTxEntity`, `VoucherEntity`

## Repositories (`AppContainer`)
- `prefRepo`, `teamRepo`, `catalogRepo`, `stockRepo`, `orderRepo`, `expenseRepo`, `shiftRepo`, `crmRepo`

## Navigasi (`MainActivity.kt`)
- Root: `auth`, `device_outlet`, `pin`, `main`
- Tabs: `tab_home`, `tab_pos`, `tab_activity`, `tab_manage`
- Sub-routes: `pos_checkout`, `pos_success`, `manage_catalog/{tab}`, `manage_bundles`, `manage_expense`, `manage_report`, `manage_shift`, `manage_team`, `manage_web_store`, `manage_printer`, `manage_theme_backup`, `manage_audit`

## Status UI/UX Polish
- [x] Gelombang 1: `Theme.kt`, `MainActivity.kt`, `StaffPinScreen.kt`, `HomeV2Screen.kt`, `PosV2State.kt`, `PosV2Screen.kt`, `PosCheckoutScreen.kt`
- [ ] Gelombang 2: `OrderSuccessV2Screen`, `ActivityHubV2Screen`, `KitchenV2Screen`, `OrdersHistoryV2Screen`, `KasbonAndCrmV2Screen`, `WebOrdersV2Screen`, `ManageHubV2Screen`, `CatalogManageV2Screen`, `CatalogDialogs`, `BundleManageV2Screen`, `ExpenseV2Screen`, `ReportV2Screen`, `ShiftV2Screen`, `TeamManageV2Screen`, `WebStoreV2Screen`, `SettingsAndBackupV2Screen`, `AuthEntryScreen`, `DeviceOutletPickerScreen`
