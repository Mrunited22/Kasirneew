# HANDOVER PROYEK: iyonzkasir v2.0

- **Repo GitHub:** `Mrunited22/Kasirkubaru` (`main`)
- **Dev Environment:** GitHub Codespaces (tanpa `./gradlew`) + Build via GitHub Actions CI
- **Firebase Project:** `iyonzkasirv2` (Spark Plan)
- **Web Menu Live:** `https://iyonzkasirv2.web.app`

## Sudah Selesai
- [x] Core v2.0, Auth 2 Lapis, POS, Bundling, Dapur, Kasbon/Poin/Voucher, Multi-Cabang, Thermal Printer, Barcode Scanner, Encrypted Backup `.iyonz`, Fitur Warung Sembako & AI Import Nota/Suara
- [x] **FASE 1 SELESAI:**
  - `BusinessConfig.kt` (6 preset mode usaha + saklar fitur independen + custom beranda config + Firestore sync)
  - Room DB `v1 -> v2` (`MIGRATION_1_2` aman): `StoreTableEntity`, `ProductEntity` (`unit`, `wholesaleMinQty`, `wholesalePrice`), `qty` & `stockQty` desimal (`Double`)
  - `BusinessSetupScreen.kt` (Setup Awal 2 Langkah: Profil Toko lengkap + Pilih Jenis Usaha)
  - `BusinessSettingsScreen.kt` (`Kelola > Mode & Fitur Usaha`)
  - Penyesuaian flag bisnis di `PosV2State`, `PosV2Screen`, `PosCheckoutScreen`, `ActivityHubV2Screen`, `HomeV2Screen`, `ManageHubV2Screen`, `ReceiptFormatter`, `CatalogManageV2Screen`, `CatalogDialogs`

## Sisa Roadmap Berikutnya
1. [ ] **FASE 2A:** Upgrade `Theme.kt` (header siluet bertekstur, hero card bertekstur grid/lengkung, squircle icon palette) + Bottom Nav `MainActivity.kt` (tombol tengah `Kasir` menonjol)
2. [ ] **FASE 2B:** Upgrade `HomeV2Screen.kt` (Pusaka-style + modal **Atur Beranda** + widget Meja/Dapur/Stok Menipis/Kasbon/Terlaris)
3. [ ] **FASE 2C:** Upgrade `PosV2Screen.kt` & `PosCheckoutScreen.kt` (Moka/Majoo style: Grid / List Padat / Daftar Meja Visual, Split Screen Tablet, Custom Nominal, Nego Harga, Struk Dapur Checker)
4. [ ] **FASE 2D:** Shortcut Kamera AI di `CatalogManageV2Screen.kt`, `KitchenV2Screen.kt` (timer & filter status proses), cleanup model Gemini di `NoteImportHelper.kt`
5. [ ] **FASE 3A:** Notifikasi Android bersuara + banner in-app di `AppContainer.kt` saat order web baru masuk
6. [ ] **FASE 3B:** Desain ulang `web/index.html` ala QR Order Mie Gacoan + checkout **"1 Aktivitas 2 Hasil"** (WA warung + notif kasir)
