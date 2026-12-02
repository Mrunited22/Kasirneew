# HANDOVER PROYEK: iyonzkasir v2.0

- **Repo GitHub:** `Mrunited22/Kasirkubaru` (`main`)
- **Dev Environment:** GitHub Codespaces + GitHub Actions CI (build lewat CI)
- **Firebase Project:** `iyonzkasirv2` (Spark Plan)
- **Web Menu Live:** `https://iyonzkasirv2.web.app`

## Sudah Selesai
- [x] Core v2.0, Room DB (20 Entity), Auth 2 Lapis, POS, Bundling, Dapur, Kasbon/Poin/Voucher, Multi-Cabang, Thermal Printer, Barcode Scanner, Encrypted Backup `.iyonz`
- [x] `firestore.rules`, `app/google-services.json` (`iyonzkasirv2`), `web/index.html` v2 deployed
- [x] UI/UX Gelombang 1 & 2 SELESAI 100%: Tema Putih Tulang & Abu Hangat (`Theme.kt` `#F7F6F2` + `CleanCard` + `CleanFilterPill` + `.tabular()`) seragam di seluruh layar
- [x] Fix bug: Lockout PIN, status dapur Open Bill, UI tukar poin, label `"Delivery"`, filter cabang di tab Stok, `pos_success/{orderId}`, `isAvail` produk, listener thread-safe (`AppContainer`), `queueNumber` Open Bill
- [x] Optimasi Performa: `AppSound.kt` background executor, `MenuPhotoBox` Coil cache & resize, `PosV2Screen` `BoxWithConstraints` + `contentType`, fast `NavHost` transitions
- [x] Branding Logo Baru `iyonz`: Adaptive Icon, `AuthEntryScreen.kt`, `web/index.html` SVG
- [x] **Fitur Warung Sembako (Langkah 1-3) SELESAI:**
  - `BarcodeLookupHelper.kt` (kamus lokal + OpenFoodFacts / OpenBeautyFacts / UPCitemdb)
  - `SembakoPresetData.kt` & `SembakoPresetDialog.kt` (60+ produk sembako siap centang di `CatalogManageV2Screen.kt`)
  - Auto-Lookup Barcode di `CatalogDialogs.kt` + `LazyRow` semua kategori
  - **Tambah Cepat** saat scan barcode tidak ditemukan di `PosV2Screen.kt` (otomatis lookup & langsung masuk keranjang)
  - AI Import Nota/Foto/Suara (`NoteImportHelper.kt` + `NoteImportScreen.kt` + Gemini API Key lokal di `SettingsAndBackupV2Screen.kt` + Auto-Margin & Pembulatan Rp 500)

## Sisa Tugas Berikutnya
1. [ ] **Langkah 7C:** Ambil APK Release dari GitHub Actions & tes end-to-end di HP
