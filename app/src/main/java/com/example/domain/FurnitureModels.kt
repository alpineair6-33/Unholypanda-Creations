package com.example.domain

enum class FurnitureCategory(val label: String) {
    LIVING("Living"),
    BEDROOM("Bedroom"),
    DINING("Dining"),
    OFFICE("Office"),
    STORAGE("Storage"),
    CUSTOM("Custom"),
}

data class FurnitureTemplate(
    val type: String,
    val label: String,
    val category: FurnitureCategory,
    val widthMeters: Double,
    val depthMeters: Double,
    val heightMeters: Double,
    val defaultColorHex: Long,
)

data class RoomFurnitureItem(
    val id: Long = 0,
    val sessionId: Long,
    val type: String,
    val label: String,
    val xMeters: Double, // Center X relative to room [0..lengthMeters]
    val zMeters: Double, // Center Z relative to room [0..widthMeters]
    val widthMeters: Double, // Local X dimension
    val depthMeters: Double, // Local Z dimension
    val heightMeters: Double, // Vertical Y dimension
    val rotationDeg: Float = 0f,
    val colorHex: Long = 0xFF38BDF8L,
) {
    val footprintSqM: Double get() = widthMeters * depthMeters
    val volumeCuM: Double get() = widthMeters * depthMeters * heightMeters
}

object FurnitureCatalog {
    val templates: List<FurnitureTemplate> = listOf(
        // Living
        FurnitureTemplate("sofa", "Sofa (3-Seat)", FurnitureCategory.LIVING, 2.20, 0.92, 0.85, 0xFF0EA5E9),
        FurnitureTemplate("loveseat", "Loveseat", FurnitureCategory.LIVING, 1.55, 0.88, 0.82, 0xFF06B6D4),
        FurnitureTemplate("armchair", "Armchair", FurnitureCategory.LIVING, 0.88, 0.86, 0.88, 0xFF14B8A6),
        FurnitureTemplate("coffee_table", "Coffee Table", FurnitureCategory.LIVING, 1.20, 0.65, 0.45, 0xFFD97706),
        FurnitureTemplate("tv_stand", "TV Console", FurnitureCategory.LIVING, 1.65, 0.45, 0.55, 0xFF64748B),
        FurnitureTemplate("rug", "Area Rug", FurnitureCategory.LIVING, 2.40, 1.70, 0.03, 0xFF475569),
        FurnitureTemplate("bookshelf", "Bookshelf", FurnitureCategory.LIVING, 0.90, 0.35, 1.90, 0xFFB45309),
        FurnitureTemplate("plant", "Floor Plant", FurnitureCategory.LIVING, 0.48, 0.48, 1.35, 0xFF10B981),
        // Bedroom
        FurnitureTemplate("bed_queen", "Queen Bed", FurnitureCategory.BEDROOM, 1.60, 2.08, 0.60, 0xFF6366F1),
        FurnitureTemplate("bed_king", "King Bed", FurnitureCategory.BEDROOM, 1.98, 2.08, 0.60, 0xFF8B5CF6),
        FurnitureTemplate("nightstand", "Nightstand", FurnitureCategory.BEDROOM, 0.52, 0.45, 0.58, 0xFFCA8A04),
        FurnitureTemplate("dresser", "Dresser", FurnitureCategory.BEDROOM, 1.35, 0.50, 0.90, 0xFFA16207),
        FurnitureTemplate("wardrobe", "Wardrobe", FurnitureCategory.BEDROOM, 1.20, 0.60, 2.10, 0xFF78716C),
        // Dining
        FurnitureTemplate("dining_table", "Dining Table", FurnitureCategory.DINING, 1.80, 0.95, 0.76, 0xFFD97706),
        FurnitureTemplate("chair", "Dining Chair", FurnitureCategory.DINING, 0.48, 0.50, 0.88, 0xFFF59E0B),
        FurnitureTemplate("island", "Kitchen Island", FurnitureCategory.DINING, 1.60, 0.85, 0.92, 0xFF94A3B8),
        FurnitureTemplate("fridge", "Refrigerator", FurnitureCategory.DINING, 0.90, 0.78, 1.80, 0xFFCBD5E1),
        // Office
        FurnitureTemplate("desk", "Work Desk", FurnitureCategory.OFFICE, 1.50, 0.75, 0.75, 0xFF0284C7),
        FurnitureTemplate("office_chair", "Office Chair", FurnitureCategory.OFFICE, 0.66, 0.66, 1.12, 0xFF334155),
        FurnitureTemplate("filing", "File Cabinet", FurnitureCategory.OFFICE, 0.48, 0.62, 1.02, 0xFF64748B),
        // Storage
        FurnitureTemplate("shelf_rack", "Storage Rack", FurnitureCategory.STORAGE, 1.22, 0.48, 1.85, 0xFFF97316),
        FurnitureTemplate("box_lg", "Large Box", FurnitureCategory.STORAGE, 0.60, 0.48, 0.48, 0xFFEAB308),
        FurnitureTemplate("workbench", "Workbench", FurnitureCategory.STORAGE, 1.80, 0.70, 0.92, 0xFF10B981),
        // Custom
        FurnitureTemplate("custom_box", "Custom Object", FurnitureCategory.CUSTOM, 1.00, 1.00, 0.80, 0xFF22D3EE),
    )

    val paletteColors: List<Long> = listOf(
        0xFF22D3EE, // Cyan
        0xFF0EA5E9, // Sky
        0xFF6366F1, // Indigo
        0xFF8B5CF6, // Violet
        0xFF10B981, // Emerald
        0xFFF59E0B, // Amber
        0xFFF97316, // Orange
        0xFFEF4444, // Coral
        0xFF94A3B8, // Slate
        0xFFD97706, // Wood Amber
    )
}
