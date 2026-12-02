# HANDOVER PROYEK: iyonzkasir v2.0

- **Repo GitHub:** `Mrunited22/Kasirkubaru` (`main`)
- **Dev Environment:** GitHub Codespaces (tanpa `./gradlew`) + Build via GitHub Actions CI
- **Firebase Project:** `iyonzkasirv2` (Spark Plan)
- **Web Menu Live:** `https://iyonzkasirv2.web.app`

## Sudah Selesai
- [x] Core v2.0, Auth 2 Lapis, POS, Bundling, Dapur, Kasbon/Poin/Voucher, Multi-Cabang, Thermal Printer, Barcode Scanner, Encrypted Backup `.iyonz`, Fitur Warung Sembako & AI Import Nota/Suara
- [x] **FASE 1 SELESAI (Lulus CI):** `BusinessConfig.kt`, Room DB v2 (`MIGRATION_1_2` + `StoreTableEntity`, `unit`, `wholesaleMinQty`, `wholesalePrice`, `Double` qty/stok), `BusinessSetupScreen.kt`, `BusinessSettingsScreen.kt`
- [x] **FASE 2 SELESAI (2A–2D):**
  - `Theme.kt` Pusaka-style + Bottom Nav `MainActivity.kt` tombol tengah `Kasir` timbul + `HomeV2Screen.kt` Pusaka-style & `Atur Beranda`
  - `PosV2Screen.kt` (Moka/Majoo style: Grid / List Padat / Meja Visual, Split Screen Tablet, `+Rp`), `PosCheckoutScreen.kt` (Qty Desimal, Nego Harga, auto-cetak Tiket Dapur), `ReceiptFormatter.kt` + `OrderSuccessV2Screen.kt` (Struk Dapur Checker)
  - `CatalogManageV2Screen.kt` (shortcut Nota AI) + `KitchenV2Screen.kt` (filter status, timer tunggu, rekap item antri, grid tablet, cetak tiket)

## Sisa Roadmap Berikutnya
1. [ ] **FASE 3A:** Notifikasi Android bersuara + banner in-app di `AppContainer.kt` saat order web baru masuk
2. [ ] **FASE 3B:** Desain ulang `web/index.html` ala QR Order Mie Gacoan + checkout **"1 Aktivitas 2 Hasil"** (WA warung + notif kasir dengan kode order sama)
