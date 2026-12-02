package com.iyonzkasir.data.local

data class SembakoPresetCategory(
    val name: String,
    val colorHex: String,
    val icon: String
)

data class SembakoPresetItem(
    val name: String,
    val categoryName: String,
    val defaultSellPrice: Long,
    val defaultCostPrice: Long,
    val trackStock: Boolean = true,
    val barcode: String = ""
)

object SembakoPresetData {

    val categories = listOf(
        SembakoPresetCategory("Beras & Tepung", "#C8870A", "🌾"),
        SembakoPresetCategory("Minyak, Gula & Telur", "#E85D22", "🍳"),
        SembakoPresetCategory("Mie & Instan", "#DC2626", "🍜"),
        SembakoPresetCategory("Bumbu & Kecap", "#1F7A4C", "🧂"),
        SembakoPresetCategory("Kopi, Teh & Susu", "#78716C", "☕"),
        SembakoPresetCategory("Minuman & Galon", "#0284C7", "💧"),
        SembakoPresetCategory("Gas & Rumah Tangga", "#0E7C71", "🧴"),
        SembakoPresetCategory("Rokok & Jajanan", "#475569", "🍪")
    )

    val items = listOf(
        // Beras & Tepung
        SembakoPresetItem("Beras Premium 5 kg", "Beras & Tepung", 76000L, 71000L),
        SembakoPresetItem("Beras Medium 5 kg", "Beras & Tepung", 68000L, 63500L),
        SembakoPresetItem("Beras Eceran 1 kg", "Beras & Tepung", 15000L, 13800L),
        SembakoPresetItem("Tepung Terigu Segitiga Biru 1 kg", "Beras & Tepung", 14000L, 12200L),
        SembakoPresetItem("Tepung Beras Rose Brand 500g", "Beras & Tepung", 9000L, 7500L),
        SembakoPresetItem("Tepung Tapioka 500g", "Beras & Tepung", 8000L, 6500L),
        SembakoPresetItem("Tepung Bumbu Sajiku 80g", "Beras & Tepung", 3000L, 2300L),

        // Minyak, Gula & Telur
        SembakoPresetItem("Minyakita 1 Liter", "Minyak, Gula & Telur", 17000L, 15500L),
        SembakoPresetItem("Minyak Goreng Pouch 1 Liter", "Minyak, Gula & Telur", 19000L, 17500L),
        SembakoPresetItem("Minyak Goreng Pouch 2 Liter", "Minyak, Gula & Telur", 37000L, 34500L),
        SembakoPresetItem("Gula Pasir 1 kg", "Minyak, Gula & Telur", 18000L, 16500L),
        SembakoPresetItem("Gula Pasir 500g", "Minyak, Gula & Telur", 9500L, 8500L),
        SembakoPresetItem("Gula Merah 500g", "Minyak, Gula & Telur", 12000L, 10000L),
        SembakoPresetItem("Telur Ayam 1 kg", "Minyak, Gula & Telur", 29000L, 26500L),
        SembakoPresetItem("Telur Ayam 1/2 kg", "Minyak, Gula & Telur", 15000L, 13500L),
        SembakoPresetItem("Telur Ayam Eceran (1 Butir)", "Minyak, Gula & Telur", 2000L, 1650L),

        // Mie & Instan
        SembakoPresetItem("Indomie Goreng 85g", "Mie & Instan", 3500L, 2900L, barcode = "8998866200011"),
        SembakoPresetItem("Indomie Soto Mie 70g", "Mie & Instan", 3500L, 2850L, barcode = "8998866200301"),
        SembakoPresetItem("Indomie Ayam Bawang 69g", "Mie & Instan", 3500L, 2850L, barcode = "8998866200318"),
        SembakoPresetItem("Indomie Kari Ayam 72g", "Mie & Instan", 3500L, 2900L, barcode = "8998866200325"),
        SembakoPresetItem("Mie Sedaap Goreng", "Mie & Instan", 3500L, 2850L),
        SembakoPresetItem("Mie Sedaap Soto", "Mie & Instan", 3500L, 2850L),
        SembakoPresetItem("Pop Mie Cup Ayam", "Mie & Instan", 6000L, 4800L),
        SembakoPresetItem("Bihun Jagung", "Mie & Instan", 6000L, 4800L),

        // Bumbu & Kecap
        SembakoPresetItem("Kecap Manis Bango 135ml", "Bumbu & Kecap", 11000L, 9500L, barcode = "8991002101135"),
        SembakoPresetItem("Kecap Manis ABC 135ml", "Bumbu & Kecap", 9500L, 8000L),
        SembakoPresetItem("Saos Sambal ABC 135ml", "Bumbu & Kecap", 9000L, 7500L),
        SembakoPresetItem("Garam Halus 250g", "Bumbu & Kecap", 3500L, 2500L),
        SembakoPresetItem("Royco Ayam Sachet", "Bumbu & Kecap", 1000L, 450L),
        SembakoPresetItem("Masako Sapi Sachet", "Bumbu & Kecap", 1000L, 450L),
        SembakoPresetItem("Ladaku Merica Bubuk Sachet", "Bumbu & Kecap", 1500L, 950L),
        SembakoPresetItem("Santan Kara 65ml", "Bumbu & Kecap", 4500L, 3500L),
        SembakoPresetItem("Mentega Blue Band 200g", "Bumbu & Kecap", 11000L, 9500L),

        // Kopi, Teh & Susu
        SembakoPresetItem("Kapal Api Special Mix Sachet", "Kopi, Teh & Susu", 2000L, 1450L, barcode = "8992761136031"),
        SembakoPresetItem("Good Day Cappuccino Sachet", "Kopi, Teh & Susu", 2500L, 1850L),
        SembakoPresetItem("Kopi ABC Susu Sachet", "Kopi, Teh & Susu", 2000L, 1400L),
        SembakoPresetItem("Teh Sariwangi Celup (Box 25)", "Kopi, Teh & Susu", 7500L, 6200L),
        SembakoPresetItem("Teh Celup Sosro / Poci", "Kopi, Teh & Susu", 6500L, 5300L),
        SembakoPresetItem("SKM Frisian Flag Kaleng 370g", "Kopi, Teh & Susu", 13000L, 11300L),
        SembakoPresetItem("Susu Dancow Sachet", "Kopi, Teh & Susu", 4000L, 3300L),
        SembakoPresetItem("Milo Sachet 22g", "Kopi, Teh & Susu", 2500L, 1900L),

        // Minuman & Galon
        SembakoPresetItem("Isi Ulang Galon RO", "Minuman & Galon", 6000L, 3500L, trackStock = false),
        SembakoPresetItem("Isi Ulang Galon Aqua 19L", "Minuman & Galon", 21000L, 18000L),
        SembakoPresetItem("Galon Le Minerale 15L", "Minuman & Galon", 22000L, 19000L),
        SembakoPresetItem("Aqua Botol 600ml", "Minuman & Galon", 4000L, 2800L, barcode = "8992775001012"),
        SembakoPresetItem("Le Minerale 600ml", "Minuman & Galon", 3500L, 2500L, barcode = "8996001600269"),
        SembakoPresetItem("Aqua Botol 1500ml", "Minuman & Galon", 6500L, 5000L, barcode = "8992775002019"),
        SembakoPresetItem("Teh Pucuk Harum 350ml", "Minuman & Galon", 4000L, 2900L, barcode = "8996001301135"),
        SembakoPresetItem("Floridina Orange 350ml", "Minuman & Galon", 3500L, 2600L),

        // Gas & Rumah Tangga
        SembakoPresetItem("Gas Elpiji 3 kg (Isi)", "Gas & Rumah Tangga", 22000L, 18500L),
        SembakoPresetItem("Sunlight Jeruk Nipis 210ml", "Gas & Rumah Tangga", 5500L, 4300L, barcode = "8999999036676"),
        SembakoPresetItem("Deterjen Daia / Soklin 800g", "Gas & Rumah Tangga", 18000L, 15500L),
        SembakoPresetItem("Deterjen Rinso Sachet", "Gas & Rumah Tangga", 1000L, 700L),
        SembakoPresetItem("Sabun Mandi Lifebuoy Batang", "Gas & Rumah Tangga", 5000L, 4000L),
        SembakoPresetItem("Pepsodent Pasta Gigi 75g", "Gas & Rumah Tangga", 7000L, 5600L),
        SembakoPresetItem("Sampo Clear / Sunsilk Sachet", "Gas & Rumah Tangga", 1000L, 650L),

        // Rokok & Jajanan
        SembakoPresetItem("Rokok Surya 12", "Rokok & Jajanan", 27000L, 25000L),
        SembakoPresetItem("Rokok Gudang Garam Filter 12", "Rokok & Jajanan", 27000L, 25000L),
        SembakoPresetItem("Rokok Sampoerna Mild 16", "Rokok & Jajanan", 35000L, 32800L),
        SembakoPresetItem("Rokok Djarum Super 12", "Rokok & Jajanan", 26500L, 24500L),
        SembakoPresetItem("Biskuit Roma Kelapa", "Rokok & Jajanan", 11000L, 9200L),
        SembakoPresetItem("Snack / Chiki Eceran", "Rokok & Jajanan", 2000L, 1400L)
    )
}
