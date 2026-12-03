# HANDOVER PROYEK: iyonzkasir v2.0

- **Repo GitHub:** `Mrunited22/Kasirkubaru` (`main`)
- **Dev Environment:** GitHub Codespaces (tanpa `./gradlew`) + Build via GitHub Actions CI
- **Firebase Project:** `iyonzkasirv2` (Spark Plan)
- **Web Menu Live:** `https://iyonzkasirv2.web.app`

## Sudah Selesai (Semua Fase 1–3 Rampung!)
- [x] Core v2.0, Auth 2 Lapis, POS, Bundling, Dapur, Kasbon/Poin/Voucher, Multi-Cabang, Thermal Printer, Barcode Scanner, Encrypted Backup `.iyonz`, Fitur Warung Sembako & AI Import Nota/Suara
- [x] **FASE 1 SELESAI:** `BusinessConfig.kt` (6 mode + saklar fitur + sync Firestore), Room DB v2→v3 (`MIGRATION_1_2` & `MIGRATION_2_3`: `StoreTableEntity`, `OutletEntity.webSlug`, `unit`, `wholesaleMinQty`, `wholesalePrice`, `Double` qty/stok), `BusinessSetupScreen.kt` (2 langkah), `BusinessSettingsScreen.kt`
- [x] **FASE 2 SELESAI:**
  - `Theme.kt` Pusaka-style + Bottom Nav `MainActivity.kt` tombol tengah `Kasir` timbul + `HomeV2Screen.kt` Pusaka-style & `Atur Beranda`
  - `PosV2Screen.kt` (Moka/Majoo style: Grid / List Padat / Meja Visual, Split Screen Tablet, `+Rp`), `PosCheckoutScreen.kt` (Qty Desimal, Nego Harga, auto-cetak Tiket Dapur), `ReceiptFormatter.kt` + `OrderSuccessV2Screen.kt` (Struk Dapur Checker)
  - `CatalogManageV2Screen.kt` (shortcut Nota AI) + `KitchenV2Screen.kt` (filter status, timer tunggu, rekap item antri, grid tablet, cetak tiket)
- [x] **FASE 3 SELESAI:**
  - Multi-cabang `webSlug` terpisah per cabang (`WebStoreV2Screen.kt`, `AppContainer.kt`)
  - Notifikasi Android bersuara + Banner in-app real-time (`WebOrderNotifier.kt`, `MainActivity.kt`, `AndroidManifest.xml`)
  - Polesan Shift Kasir (`ShiftV2Screen.kt` serah terima shift & pengeluaran shift + strip pengingat di `HomeV2Screen.kt`)
  - `web/index.html` redesign ala QR Order **Mie Gacoan** (list-first, `+ Tambah` langsung, grosir otomatis, **"1 Aktivitas 2 Hasil"** kode order sama ke WA & notif kasir)

## Langkah Deploy & Tes Akhir
1. [ ] `git push origin main` → cek GitHub Actions CI build APK hijau & unduh APK Release
2. [ ] Deploy Web Menu terbaru ke Firebase Hosting: `firebase deploy --only hosting` (dari terminal Codespaces jika Firebase CLI sudah login)
3. [ ] Tes end-to-end di HP (Setup 2 langkah, Mode Usaha + Saklar On/Off, Kasir, Shift, dan Order Web → WA + Notif HP)
