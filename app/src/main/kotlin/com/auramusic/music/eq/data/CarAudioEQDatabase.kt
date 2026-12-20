package com.auramusic.music.eq.data

/**
 * Category for bundled vehicle and aftermarket stereo EQ profiles.
 */
enum class CarAudioCategory {
    FACTORY_VEHICLE,
    AFTERMARKET_HEAD_UNIT,
    CABIN_PRESET
}

/**
 * A single curated parametric EQ profile for a car stereo or aftermarket head unit.
 */
data class CarAudioProfileEntry(
    val modelName: String,
    val variantName: String,
    val category: CarAudioCategory,
    val audioSystem: String,
    val description: String,
    val parametricEQ: ParametricEQ
)

/**
 * Bundled offline database of parametric EQ profiles tailored for factory car stereos,
 * aftermarket head units, and universal vehicle cabin types.
 */
object CarAudioEQDatabase {

    private fun band(
        freq: Double,
        gain: Double,
        q: Double = 1.41,
        type: FilterType = FilterType.PK
    ) = ParametricEQBand(
        frequency = freq,
        gain = gain,
        q = q,
        filterType = type,
        enabled = true
    )

    // Reusable acoustic tuning templates tailored for common car cabin & speaker characteristics

    /** Stock 4/6-speaker door systems: tame 125 Hz door resonance, lift vocal clarity and off-axis highs */
    private fun stockDoorCurve(
        subBoost: Double = 2.5,
        midBassCut: Double = -2.8,
        dashGlareCut: Double = -1.8,
        airBoost: Double = 2.5
    ) = ParametricEQ(
        preamp = -3.5,
        bands = listOf(
            band(55.0, subBoost, 0.9, FilterType.LSC),
            band(125.0, midBassCut, 1.8, FilterType.PK),
            band(280.0, -1.2, 1.4, FilterType.PK),
            band(950.0, 1.2, 1.2, FilterType.PK),
            band(2800.0, dashGlareCut, 2.0, FilterType.PK),
            band(5500.0, 1.5, 1.5, FilterType.PK),
            band(11500.0, airBoost, 0.8, FilterType.HSC)
        )
    )

    /** OEM Bose systems: typically warm/boomy mid-bass and slightly recessed upper mids */
    private fun oemBoseCurve(
        subBoost: Double = 1.5,
        midBassCut: Double = -3.2,
        presenceBoost: Double = 2.0
    ) = ParametricEQ(
        preamp = -3.0,
        bands = listOf(
            band(45.0, subBoost, 0.85, FilterType.LSC),
            band(110.0, midBassCut, 1.6, FilterType.PK),
            band(240.0, -1.5, 1.5, FilterType.PK),
            band(1400.0, 1.0, 1.2, FilterType.PK),
            band(3200.0, presenceBoost, 1.8, FilterType.PK),
            band(7500.0, 1.4, 1.4, FilterType.PK),
            band(12500.0, 2.0, 0.8, FilterType.HSC)
        )
    )

    /** OEM JBL / Fender / Alpine systems: punchy lows, sometimes bright tweeters on the A-pillar */
    private fun oemPunchyCurve(
        subBoost: Double = 2.0,
        tweeterCut: Double = -2.2
    ) = ParametricEQ(
        preamp = -3.0,
        bands = listOf(
            band(50.0, subBoost, 0.9, FilterType.LSC),
            band(130.0, -2.0, 1.7, FilterType.PK),
            band(400.0, -0.8, 1.3, FilterType.PK),
            band(1200.0, 1.3, 1.2, FilterType.PK),
            band(3800.0, tweeterCut, 2.2, FilterType.PK),
            band(8000.0, -0.8, 1.6, FilterType.PK),
            band(13000.0, 1.2, 0.8, FilterType.HSC)
        )
    )

    /** OEM Harman Kardon / B&O / Burmester / Mark Levinson: refined balance with gentle cabin cleanup */
    private fun oemLuxuryCurve(
        subBoost: Double = 1.8,
        cabinCut: Double = -1.6
    ) = ParametricEQ(
        preamp = -2.5,
        bands = listOf(
            band(40.0, subBoost, 0.8, FilterType.LSC),
            band(115.0, cabinCut, 1.8, FilterType.PK),
            band(320.0, -0.8, 1.4, FilterType.PK),
            band(1600.0, 0.8, 1.2, FilterType.PK),
            band(3500.0, -1.0, 2.0, FilterType.PK),
            band(9000.0, 1.0, 1.4, FilterType.PK),
            band(14000.0, 1.5, 0.75, FilterType.HSC)
        )
    )

    /** Aftermarket head unit balanced DSP curve */
    private fun aftermarketBalancedCurve(
        subBoost: Double = 2.2,
        airBoost: Double = 1.8
    ) = ParametricEQ(
        preamp = -3.0,
        bands = listOf(
            band(48.0, subBoost, 0.85, FilterType.LSC),
            band(120.0, -2.4, 1.8, FilterType.PK),
            band(300.0, -1.0, 1.4, FilterType.PK),
            band(1200.0, 1.0, 1.2, FilterType.PK),
            band(3000.0, -1.4, 1.9, FilterType.PK),
            band(6500.0, 1.2, 1.5, FilterType.PK),
            band(12000.0, airBoost, 0.8, FilterType.HSC)
        )
    )

    /** Aftermarket head unit with dedicated subwoofer & component speakers */
    private fun aftermarketSubCurve() = ParametricEQ(
        preamp = -4.0,
        bands = listOf(
            band(42.0, 3.5, 0.8, FilterType.LSC),
            band(95.0, -2.2, 2.0, FilterType.PK),
            band(220.0, -1.5, 1.5, FilterType.PK),
            band(1100.0, 1.2, 1.2, FilterType.PK),
            band(3400.0, -1.5, 2.1, FilterType.PK),
            band(7500.0, 1.4, 1.4, FilterType.PK),
            band(13000.0, 2.0, 0.8, FilterType.HSC)
        )
    )

    /** Highway / road-noise compensation curve */
    private fun roadNoiseCompensationCurve() = ParametricEQ(
        preamp = -4.0,
        bands = listOf(
            band(60.0, 3.2, 0.9, FilterType.LSC),
            band(160.0, -2.5, 1.6, FilterType.PK),
            band(500.0, -1.2, 1.4, FilterType.PK),
            band(1800.0, 2.2, 1.3, FilterType.PK),
            band(4200.0, 1.6, 1.6, FilterType.PK),
            band(10500.0, 2.4, 0.85, FilterType.HSC)
        )
    )

    val allProfiles: List<CarAudioProfileEntry> = listOf(
        // ==================== FACTORY VEHICLES ====================

        // Toyota
        CarAudioProfileEntry(
            modelName = "Toyota Camry",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Toyota OEM",
            description = "Cleans up door panel resonance and lifts vocal clarity",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -2.8)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota Camry",
            variantName = "JBL 9-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM JBL",
            description = "Balances JBL subwoofer punch and smooths A-pillar tweeters",
            parametricEQ = oemPunchyCurve(subBoost = 1.8, tweeterCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota Corolla",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Toyota OEM",
            description = "Adds low-end warmth and reduces compact cabin midrange glare",
            parametricEQ = stockDoorCurve(subBoost = 3.0, midBassCut = -3.0, dashGlareCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota Corolla",
            variantName = "JBL 9-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM JBL",
            description = "Tames bright dash tweeters and tightens mid-bass",
            parametricEQ = oemPunchyCurve(subBoost = 2.0, tweeterCut = -2.4)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota RAV4",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Toyota OEM",
            description = "Compensates for open SUV cabin and boosts vocal presence",
            parametricEQ = stockDoorCurve(subBoost = 3.0, midBassCut = -2.5, airBoost = 2.8)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota RAV4",
            variantName = "JBL 11-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM JBL",
            description = "Tightens rear sub and smooths upper-midrange reflections",
            parametricEQ = oemPunchyCurve(subBoost = 1.6, tweeterCut = -1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota Tacoma",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Toyota OEM",
            description = "Tailored for truck cab acoustics with deeper bass fill",
            parametricEQ = stockDoorCurve(subBoost = 3.2, midBassCut = -3.0, dashGlareCut = -2.2)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota Tacoma",
            variantName = "JBL Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM JBL",
            description = "Controls cab boom and refines treble sparkle",
            parametricEQ = oemPunchyCurve(subBoost = 2.2, tweeterCut = -2.0)
        ),

        // Honda
        CarAudioProfileEntry(
            modelName = "Honda Civic",
            variantName = "Stock 8-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Honda OEM",
            description = "Reduces 125 Hz door boom and adds crisp vocal detail",
            parametricEQ = stockDoorCurve(subBoost = 2.5, midBassCut = -2.8)
        ),
        CarAudioProfileEntry(
            modelName = "Honda Civic",
            variantName = "Bose 12-Speaker Centerpoint",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Tightens Bose mid-bass and opens up recessed upper mids",
            parametricEQ = oemBoseCurve(subBoost = 1.5, midBassCut = -3.0, presenceBoost = 2.2)
        ),
        CarAudioProfileEntry(
            modelName = "Honda Accord",
            variantName = "Stock 8-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Honda OEM",
            description = "Balanced sedan tuning with cleaner bass and airy highs",
            parametricEQ = stockDoorCurve(subBoost = 2.4, midBassCut = -2.5)
        ),
        CarAudioProfileEntry(
            modelName = "Honda Accord",
            variantName = "Bose 12-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Refines Bose warmth and brings forward vocal clarity",
            parametricEQ = oemBoseCurve(subBoost = 1.4, midBassCut = -2.8, presenceBoost = 1.9)
        ),
        CarAudioProfileEntry(
            modelName = "Honda CR-V",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Honda OEM",
            description = "Fills out SUV cabin bass and clarifies speech/vocals",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.6, airBoost = 2.6)
        ),
        CarAudioProfileEntry(
            modelName = "Honda CR-V",
            variantName = "Bose 12-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Balances Bose subwoofer and enhances treble definition",
            parametricEQ = oemBoseCurve(subBoost = 1.6, midBassCut = -3.0, presenceBoost = 2.0)
        ),

        // Ford
        CarAudioProfileEntry(
            modelName = "Ford F-150",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Ford OEM",
            description = "Adds sub-bass weight and controls large truck cab resonance",
            parametricEQ = stockDoorCurve(subBoost = 3.0, midBassCut = -3.0)
        ),
        CarAudioProfileEntry(
            modelName = "Ford F-150",
            variantName = "B&O 8-Speaker / Unleashed 18-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bang & Olufsen",
            description = "Polishes B&O clarity and adds controlled low-end extension",
            parametricEQ = oemLuxuryCurve(subBoost = 2.2, cabinCut = -1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Ford Mustang",
            variantName = "Stock 6/9-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Ford OEM",
            description = "Cuts exhaust-band muddiness and sharpens midrange punch",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -3.2, dashGlareCut = -1.6)
        ),
        CarAudioProfileEntry(
            modelName = "Ford Mustang",
            variantName = "B&O 12-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bang & Olufsen",
            description = "Balanced coupe tuning with tight trunk sub integration",
            parametricEQ = oemLuxuryCurve(subBoost = 1.8, cabinCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Ford Bronco",
            variantName = "B&O 10-Speaker / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Ford / B&O",
            description = "Compensates for higher cabin road noise and removable roof",
            parametricEQ = roadNoiseCompensationCurve()
        ),

        // Chevrolet / GMC
        CarAudioProfileEntry(
            modelName = "Chevrolet Silverado / GMC Sierra",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "GM OEM",
            description = "Deepens bass response and clarifies off-axis door speakers",
            parametricEQ = stockDoorCurve(subBoost = 3.0, midBassCut = -2.8)
        ),
        CarAudioProfileEntry(
            modelName = "Chevrolet Silverado / GMC Sierra",
            variantName = "Bose 7-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Tightens Bose bass and restores upper-midrange sparkle",
            parametricEQ = oemBoseCurve(subBoost = 1.8, midBassCut = -3.2, presenceBoost = 2.1)
        ),
        CarAudioProfileEntry(
            modelName = "Chevrolet Camaro",
            variantName = "Bose 9-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Controls coupe cabin boom and opens vocal staging",
            parametricEQ = oemBoseCurve(subBoost = 1.5, midBassCut = -3.4, presenceBoost = 2.0)
        ),

        // Tesla
        CarAudioProfileEntry(
            modelName = "Tesla Model 3",
            variantName = "Standard Audio",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Tesla OEM",
            description = "Adds sub-bass presence and smooths glass-roof reflections",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.2, dashGlareCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Tesla Model 3",
            variantName = "Premium 14/17-Speaker Audio",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Tesla Premium",
            description = "Subtle audiophile refinement for Tesla's glass-cabin acoustics",
            parametricEQ = oemLuxuryCurve(subBoost = 1.5, cabinCut = -1.5)
        ),
        CarAudioProfileEntry(
            modelName = "Tesla Model Y",
            variantName = "Premium 14-Speaker Audio",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Tesla Premium",
            description = "Tightens hatchback sub-bass and smooths upper-mid glass glare",
            parametricEQ = oemLuxuryCurve(subBoost = 1.4, cabinCut = -1.8)
        ),

        // Subaru
        CarAudioProfileEntry(
            modelName = "Subaru Legacy",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Subaru OEM",
            description = "Adds warm low-end fill and smooths dash tweeter glare in the Legacy sedan cabin",
            parametricEQ = stockDoorCurve(subBoost = 3.0, midBassCut = -2.5, dashGlareCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Subaru Legacy",
            variantName = "Harman Kardon 12-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Harman Kardon",
            description = "Tightens rear-deck sub and refines upper-midrange vocal staging",
            parametricEQ = oemLuxuryCurve(subBoost = 1.8, cabinCut = -1.7)
        ),
        CarAudioProfileEntry(
            modelName = "Subaru Outback / Forester",
            variantName = "Stock 6-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Subaru OEM",
            description = "Fixes thin stock lows and smooths dash speaker harshness",
            parametricEQ = stockDoorCurve(subBoost = 3.2, midBassCut = -2.4, dashGlareCut = -2.2)
        ),
        CarAudioProfileEntry(
            modelName = "Subaru Outback / Forester",
            variantName = "Harman Kardon 12-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Harman Kardon",
            description = "Refines Harman Kardon balance for wagon/SUV cabin",
            parametricEQ = oemLuxuryCurve(subBoost = 1.6, cabinCut = -1.6)
        ),
        CarAudioProfileEntry(
            modelName = "Subaru Crosstrek / Impreza",
            variantName = "Stock 6-Speaker / Harman Kardon",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Subaru / Harman Kardon",
            description = "Balanced compact hatchback tuning with deeper bass and cleaner highs",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.6, dashGlareCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Subaru WRX",
            variantName = "Harman Kardon / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Subaru / Harman Kardon",
            description = "Cuts road/exhaust drone around 140 Hz and boosts vocal clarity",
            parametricEQ = roadNoiseCompensationCurve()
        ),

        // Mazda
        CarAudioProfileEntry(
            modelName = "Mazda3 / CX-5 / CX-50",
            variantName = "Bose 10/12-Speaker Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Enhances Mazda's kick-panel woofer clarity and air",
            parametricEQ = oemBoseCurve(subBoost = 1.4, midBassCut = -2.6, presenceBoost = 1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Mazda3 / CX-5 / CX-50",
            variantName = "Stock 6/8-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Mazda OEM",
            description = "Balanced daily-driver curve for stock Mazda speakers",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -2.6)
        ),

        // Volkswagen
        CarAudioProfileEntry(
            modelName = "Volkswagen Golf / GTI / R",
            variantName = "Fender / Harman Kardon",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Fender / HK",
            description = "Tightens hatchback spare-tire sub and smooths tweeters",
            parametricEQ = oemPunchyCurve(subBoost = 1.6, tweeterCut = -1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Volkswagen Jetta / Tiguan",
            variantName = "BeatsAudio / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "VW / BeatsAudio",
            description = "Controls heavy mid-bass and lifts vocal intelligibility",
            parametricEQ = oemBoseCurve(subBoost = 1.2, midBassCut = -3.4, presenceBoost = 2.2)
        ),

        // BMW / Mercedes / Audi
        CarAudioProfileEntry(
            modelName = "BMW 3 Series / X3 / X5",
            variantName = "HiFi / Harman Kardon",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Harman Kardon",
            description = "Balances under-seat woofers and refines upper-mid clarity",
            parametricEQ = oemLuxuryCurve(subBoost = 2.0, cabinCut = -1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Mercedes-Benz C-Class / E-Class",
            variantName = "Burmester 3D Surround",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Burmester",
            description = "Subtle warmth and treble polish for Burmester systems",
            parametricEQ = oemLuxuryCurve(subBoost = 1.6, cabinCut = -1.4)
        ),
        CarAudioProfileEntry(
            modelName = "Audi A4 / Q5",
            variantName = "Bang & Olufsen 3D",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bang & Olufsen",
            description = "Smooths B&O treble brightness and adds sub-bass depth",
            parametricEQ = oemLuxuryCurve(subBoost = 2.0, cabinCut = -1.6)
        ),

        // Hyundai / Kia
        CarAudioProfileEntry(
            modelName = "Hyundai Elantra / Sonata / Ioniq 5",
            variantName = "Bose Premium / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Hyundai / Bose",
            description = "Opens up midrange detail and tightens door bass",
            parametricEQ = oemBoseCurve(subBoost = 2.0, midBassCut = -2.6, presenceBoost = 2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Kia Telluride / EV6 / K5",
            variantName = "Harman Kardon / Meridian",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM HK / Meridian",
            description = "Balanced three-row and crossover cabin tuning",
            parametricEQ = oemLuxuryCurve(subBoost = 1.8, cabinCut = -1.7)
        ),

        // Jeep / Ram / Nissan
        CarAudioProfileEntry(
            modelName = "Jeep Wrangler",
            variantName = "Alpine 9-Speaker / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Jeep / Alpine",
            description = "Optimized for open-air/hardtop acoustics and highway noise",
            parametricEQ = roadNoiseCompensationCurve()
        ),
        CarAudioProfileEntry(
            modelName = "Ram 1500",
            variantName = "Alpine / Harman Kardon 19-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Alpine / HK",
            description = "Controls crew-cab resonance with deep, clean bass",
            parametricEQ = oemLuxuryCurve(subBoost = 2.0, cabinCut = -1.9)
        ),
        CarAudioProfileEntry(
            modelName = "Nissan Altima / Rogue",
            variantName = "Bose Premium / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Nissan / Bose",
            description = "Tightens low-mids and adds crisp vocal presence",
            parametricEQ = oemBoseCurve(subBoost = 1.8, midBassCut = -2.8, presenceBoost = 1.9)
        ),
        CarAudioProfileEntry(
            modelName = "Nissan Sentra / Pathfinder / Frontier",
            variantName = "Fender / Bose / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Nissan OEM / Fender",
            description = "Cleans up door resonance and adds sub-bass depth",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.6)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota 4Runner / Tundra / Highlander",
            variantName = "JBL Premium / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Toyota / OEM JBL",
            description = "Fills large SUV/truck cabins with tight bass and vocal clarity",
            parametricEQ = oemPunchyCurve(subBoost = 2.2, tweeterCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Toyota Prius / GR86 / Supra",
            variantName = "JBL / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Toyota / OEM JBL",
            description = "Tames compact cabin glare and adds punchy low end",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -2.8, dashGlareCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Honda Pilot / Odyssey / Ridgeline",
            variantName = "Bose / Stock Premium",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Honda / OEM Bose",
            description = "Balanced three-row and truck cabin tuning with crisp vocals",
            parametricEQ = oemBoseCurve(subBoost = 1.8, midBassCut = -2.6, presenceBoost = 2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Subaru Ascent / BRZ",
            variantName = "Harman Kardon / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Subaru / Harman Kardon",
            description = "Balances three-row SUV or coupe acoustics with clean lows",
            parametricEQ = oemLuxuryCurve(subBoost = 2.0, cabinCut = -1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Ford Explorer / Escape / Maverick / Ranger",
            variantName = "B&O / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Ford / Bang & Olufsen",
            description = "Controls door boom and enhances vocal and treble clarity",
            parametricEQ = oemLuxuryCurve(subBoost = 2.0, cabinCut = -1.9)
        ),
        CarAudioProfileEntry(
            modelName = "Chevrolet Tahoe / Suburban / GMC Yukon",
            variantName = "Bose 9/10-Speaker Centerpoint",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Fills full-size SUV interior with controlled sub-bass and air",
            parametricEQ = oemBoseCurve(subBoost = 2.0, midBassCut = -2.8, presenceBoost = 2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Chevrolet Corvette / Equinox",
            variantName = "Bose Performance / Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose",
            description = "Tightens Bose mid-bass and lifts upper-midrange detail",
            parametricEQ = oemBoseCurve(subBoost = 1.6, midBassCut = -3.0, presenceBoost = 2.1)
        ),
        CarAudioProfileEntry(
            modelName = "Dodge Charger / Challenger / Durango",
            variantName = "Alpine / Harman Kardon 19-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Alpine / HK",
            description = "Cuts exhaust-band resonance and balances high-output subs",
            parametricEQ = oemPunchyCurve(subBoost = 1.8, tweeterCut = -2.2)
        ),
        CarAudioProfileEntry(
            modelName = "Jeep Grand Cherokee / Gladiator",
            variantName = "Alpine / McIntosh 19-Speaker",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Alpine / McIntosh",
            description = "Refined clarity and deep controlled bass for Jeep cabins",
            parametricEQ = oemLuxuryCurve(subBoost = 1.8, cabinCut = -1.7)
        ),
        CarAudioProfileEntry(
            modelName = "Lexus IS / ES / RX",
            variantName = "Mark Levinson / Pioneer Stock",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Mark Levinson",
            description = "Audiophile polish preserving Mark Levinson staging with subtle bass weight",
            parametricEQ = oemLuxuryCurve(subBoost = 1.5, cabinCut = -1.4)
        ),
        CarAudioProfileEntry(
            modelName = "Acura TLX / MDX / Integra",
            variantName = "ELS Studio 3D",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM ELS Studio 3D",
            description = "Subtle cabin cleanup for Acura's studio-tuned ELS speakers",
            parametricEQ = oemLuxuryCurve(subBoost = 1.6, cabinCut = -1.5)
        ),
        CarAudioProfileEntry(
            modelName = "Volvo XC60 / XC90",
            variantName = "Harman Kardon / Bowers & Wilkins",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM HK / B&W",
            description = "Neutral Scandinavian cabin balance with airy top-end sparkle",
            parametricEQ = oemLuxuryCurve(subBoost = 1.5, cabinCut = -1.4)
        ),
        CarAudioProfileEntry(
            modelName = "Porsche 911 / Macan / Taycan",
            variantName = "Bose / Burmester High-End",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Bose / Burmester",
            description = "Tightens sports-cabin mid-bass and smooths high-frequency reflections",
            parametricEQ = oemLuxuryCurve(subBoost = 1.6, cabinCut = -1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Land Rover Defender / Range Rover",
            variantName = "Meridian Surround / Signature",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "OEM Meridian",
            description = "Balanced luxury SUV tuning with clean sub-bass extension",
            parametricEQ = oemLuxuryCurve(subBoost = 1.8, cabinCut = -1.6)
        ),
        CarAudioProfileEntry(
            modelName = "Rivian R1T / R1S",
            variantName = "Meridian / Rivian Elevation Audio",
            category = CarAudioCategory.FACTORY_VEHICLE,
            audioSystem = "Rivian / Meridian",
            description = "Smooths EV glass-cabin reflections and tightens low-end punch",
            parametricEQ = oemLuxuryCurve(subBoost = 1.8, cabinCut = -1.7)
        ),

        // ==================== AFTERMARKET HEAD UNITS ====================

        CarAudioProfileEntry(
            modelName = "Pioneer NEX Series (DMH-W4660NEX / WT7600NEX / WT8600NEX / AVH)",
            variantName = "Balanced Daily Drive",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Pioneer NEX",
            description = "Clean cabin-corrected curve for Pioneer NEX touchscreen units",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.2, airBoost = 1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Pioneer NEX Series (DMH-W4660NEX / WT7600NEX / WT8600NEX / AVH)",
            variantName = "Component Speakers + Subwoofer",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Pioneer NEX + Sub",
            description = "Deep sub-bass punch with crisp component tweeter staging",
            parametricEQ = aftermarketSubCurve()
        ),
        CarAudioProfileEntry(
            modelName = "Pioneer DEH / MVH Single-DIN Series",
            variantName = "Stock Door Speakers",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Pioneer Single-DIN",
            description = "Maximizes clarity and bass weight from built-in MOSFET amp",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.6, airBoost = 2.2)
        ),

        CarAudioProfileEntry(
            modelName = "Kenwood Excelon (DMX958XR / DMX908S / DMX1057XR / DMX7709S)",
            variantName = "Balanced Audiophile",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Kenwood Excelon",
            description = "Neutral, studio-inspired cabin tuning for Excelon DACs",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.0, airBoost = 1.5)
        ),
        CarAudioProfileEntry(
            modelName = "Kenwood Excelon (DMX958XR / DMX908S / DMX1057XR / DMX7709S)",
            variantName = "Subwoofer & High-Impact",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Kenwood Excelon + Sub",
            description = "Tuned for external amp and dedicated subwoofer setups",
            parametricEQ = aftermarketSubCurve()
        ),
        CarAudioProfileEntry(
            modelName = "Kenwood KDC / KMM Single-DIN Series",
            variantName = "Stock Door Speakers",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Kenwood Single-DIN",
            description = "Clean vocal focus and tight bass for Kenwood single-DIN decks",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -2.5, airBoost = 2.0)
        ),

        CarAudioProfileEntry(
            modelName = "Alpine iLX / Halo Series (iLX-507 / W650 / W670 / Halo9 / Halo11)",
            variantName = "Balanced Cabin",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Alpine iLX / Halo",
            description = "Smooths Alpine's energetic top end and tightens mid-bass",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.4, airBoost = 1.2)
        ),
        CarAudioProfileEntry(
            modelName = "Alpine iLX / Halo Series (iLX-507 / W650 / W670 / Halo9 / Halo11)",
            variantName = "Component + Sub Setup",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Alpine + Sub",
            description = "Punchy low end with controlled 3.5 kHz crossover region",
            parametricEQ = aftermarketSubCurve()
        ),
        CarAudioProfileEntry(
            modelName = "Alpine CDE / UTE Single-DIN Series",
            variantName = "Stock / Coaxial Speakers",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Alpine Single-DIN",
            description = "Balanced classic Alpine tuning with smooth highs",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -2.4, airBoost = 1.6)
        ),

        CarAudioProfileEntry(
            modelName = "Sony XAV Series (XAV-AX6000 / AX4000 / AX3200 / 9500ES)",
            variantName = "Balanced Daily Drive",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Sony XAV",
            description = "Clean vocal focus and tight bass for Sony XAV head units",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.2, airBoost = 1.8)
        ),
        CarAudioProfileEntry(
            modelName = "Sony XAV Series (XAV-AX6000 / AX4000 / AX3200 / 9500ES)",
            variantName = "Extra Bass / Sub-Equipped",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Sony XAV + Sub",
            description = "Deep sub extension without muddying the lower midrange",
            parametricEQ = aftermarketSubCurve()
        ),
        CarAudioProfileEntry(
            modelName = "Sony DSX / MEX Single-DIN Series",
            variantName = "Stock Door Speakers",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Sony Single-DIN",
            description = "Adds warmth and clarity to Sony single-DIN receivers",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.6, airBoost = 2.0)
        ),

        CarAudioProfileEntry(
            modelName = "JVC KW-M / KD Series (KW-M785BW / M560BT)",
            variantName = "Balanced Cabin",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "JVC",
            description = "All-around cabin correction for JVC digital media receivers",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.4, airBoost = 1.8)
        ),

        CarAudioProfileEntry(
            modelName = "Stinger HEIGH10 / HORIZON10",
            variantName = "Jeep / Truck Off-Road Audio",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Stinger",
            description = "Tuned for high-noise Jeep and truck cabins with strong vocal lift",
            parametricEQ = roadNoiseCompensationCurve()
        ),

        CarAudioProfileEntry(
            modelName = "Clarion / Nakamichi / Blaupunkt Receivers",
            variantName = "Balanced Classic Tuning",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Clarion / Nakamichi / Blaupunkt",
            description = "Warm, natural cabin balance for classic and retro-fit head units",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.2, airBoost = 1.6)
        ),

        CarAudioProfileEntry(
            modelName = "Android Head Unit (Teyes CC3 / Atoto S8 / Joying / Dasaita / DuduAuto / Eonon / Xtrons)",
            variantName = "Balanced DSP",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Android Head Unit",
            description = "Cleans up typical Android head unit mid-bass bloat and harshness",
            parametricEQ = aftermarketBalancedCurve(subBoost = 2.5, airBoost = 2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Android Head Unit (Teyes CC3 / Atoto S8 / Joying / Dasaita / DuduAuto / Eonon / Xtrons)",
            variantName = "Upgraded Speakers + Sub",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Android HU + Sub",
            description = "High-clarity tuning for aftermarket speakers and subwoofer",
            parametricEQ = aftermarketSubCurve()
        ),

        CarAudioProfileEntry(
            modelName = "Boss Audio / Jensen / Dual Receivers",
            variantName = "Stock Door Speakers",
            category = CarAudioCategory.AFTERMARKET_HEAD_UNIT,
            audioSystem = "Budget Aftermarket",
            description = "Improves vocal clarity and controls harsh upper mids",
            parametricEQ = stockDoorCurve(subBoost = 2.8, midBassCut = -2.8, dashGlareCut = -2.2)
        ),

        // ==================== UNIVERSAL CABIN PRESETS ====================

        CarAudioProfileEntry(
            modelName = "Universal Sedan Cabin",
            variantName = "Stock Speakers",
            category = CarAudioCategory.CABIN_PRESET,
            audioSystem = "Generic Cabin",
            description = "Optimized for any sedan with factory door speakers",
            parametricEQ = stockDoorCurve(subBoost = 2.6, midBassCut = -2.6)
        ),
        CarAudioProfileEntry(
            modelName = "Universal Sedan Cabin",
            variantName = "Upgraded Speakers + Subwoofer",
            category = CarAudioCategory.CABIN_PRESET,
            audioSystem = "Generic Cabin + Sub",
            description = "Balanced curve for sedans with a trunk subwoofer",
            parametricEQ = aftermarketSubCurve()
        ),
        CarAudioProfileEntry(
            modelName = "Universal SUV / Crossover Cabin",
            variantName = "Stock Speakers",
            category = CarAudioCategory.CABIN_PRESET,
            audioSystem = "Generic Cabin",
            description = "Adds bass fill and vocal lift for larger SUV interiors",
            parametricEQ = stockDoorCurve(subBoost = 3.0, midBassCut = -2.4, airBoost = 2.6)
        ),
        CarAudioProfileEntry(
            modelName = "Universal Pickup Truck Cabin",
            variantName = "Crew / Extended Cab",
            category = CarAudioCategory.CABIN_PRESET,
            audioSystem = "Generic Cabin",
            description = "Tames rear-wall reflections and adds deep low-end punch",
            parametricEQ = stockDoorCurve(subBoost = 3.2, midBassCut = -3.0, dashGlareCut = -2.0)
        ),
        CarAudioProfileEntry(
            modelName = "Universal Highway / Road Noise",
            variantName = "Convertible & High Road Noise",
            category = CarAudioCategory.CABIN_PRESET,
            audioSystem = "Road Noise Compensation",
            description = "Cuts tire/wind drone and boosts vocals for loud cabins",
            parametricEQ = roadNoiseCompensationCurve()
        )
    )

    /**
     * Search models filtered by category (CAR_AUDIO includes both FACTORY_VEHICLE and CABIN_PRESET).
     */
    fun searchModels(
        query: String,
        includeFactoryVehicles: Boolean,
        includeAftermarketUnits: Boolean
    ): Map<String, List<CarAudioProfileEntry>> {
        val filtered = allProfiles.filter { entry ->
            val categoryMatch = when (entry.category) {
                CarAudioCategory.FACTORY_VEHICLE, CarAudioCategory.CABIN_PRESET -> includeFactoryVehicles
                CarAudioCategory.AFTERMARKET_HEAD_UNIT -> includeAftermarketUnits
            }
            if (!categoryMatch) return@filter false

            if (query.isBlank()) {
                true
            } else {
                val terms = query.trim().lowercase().split("\\s+".toRegex())
                val searchable = "${entry.modelName} ${entry.variantName} ${entry.audioSystem} ${entry.description}".lowercase()
                terms.all { term -> searchable.contains(term) }
            }
        }

        return filtered.groupBy { it.modelName }
    }

    /**
     * Get all curated variants for a specific vehicle or head unit model name.
     */
    fun getVariantsForModel(modelName: String): List<CarAudioProfileEntry> {
        return allProfiles.filter { it.modelName == modelName }
    }
}
