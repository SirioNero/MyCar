package io.github.sirionero.mycar.ui

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.PropertyValue

/**
 * The colours of the Home's map in the dark themes.
 *
 * OpenFreeMap's dark style is near black, with roads a shade lighter than the land: on a phone held
 * at arm's length the streets barely show. The style stays theirs, downloaded as it is (its layers,
 * what each draws and from which zoom); once it has loaded, myCar gives its layers these colours, by
 * their names: slate land, roads that stand out by their rank, blue water, green woods and parks,
 * names one can read. A layer the style no longer has is skipped; one it gains keeps its own colours.
 * One layer is myCar's own, drawn from the style's own tiles: grass and parks, which the dark style
 * leaves out (a city's big park was the colour of its streets' ground).
 *
 * Nothing of OpenFreeMap's style is copied in here but the names of its layers.
 */
internal object HomeMapNight {

    /** The land, and what the map shows before its first tiles arrive. */
    val LAND = 0xFF1A1D24.toInt()

    private val BUILT = 0xFF1E222B.toInt()
    private val ICE = 0xFF252B37.toInt()
    private val GREEN = 0xFF1F3829.toInt()
    private val WATER = 0xFF1A4668.toInt()
    private val BUILDING = 0xFF1E222B.toInt()
    private val BUILDING_EDGE = 0xFF262B36.toInt()
    private val ROAD_PATH = 0xFF272D39.toInt()
    private val ROAD_SMALL = 0xFF323A48.toInt()
    private val ROAD = 0xFF454F61.toInt()
    private val ROAD_BIG = 0xFF5A6679.toInt()
    private val ROAD_EDGE = 0xFF14171D.toInt()
    private val BORDER = 0xFF4A5262.toInt()
    private val BORDER_SMALL = 0xFF3A4150.toInt()
    private val WORDS = 0xFFB4BCC8.toInt()
    private val WORDS_SMALL = 0xFF8D96A5.toInt()
    private val WORDS_WATER = 0xFF6C9BCF.toInt()
    private val HALO = 0xD91A1D24.toInt()
    private val HALO_WATER = 0xD91A4668.toInt()

    /** Gives [style] its colours; how many of its layers took them. */
    fun paint(style: Style): Int {
        var painted = 0
        fun layer(id: String, vararg values: PropertyValue<*>) {
            val layer = style.getLayer(id) ?: return
            layer.setProperties(*values)
            painted++
        }
        fun fill(id: String, color: Int) = layer(id, PropertyFactory.fillColor(color))
        fun line(id: String, color: Int) = layer(id, PropertyFactory.lineColor(color))
        fun words(id: String, color: Int, halo: Int = HALO) =
            layer(id, PropertyFactory.textColor(color), PropertyFactory.textHaloColor(halo), PropertyFactory.textHaloWidth(1.2f))

        layer("background", PropertyFactory.backgroundColor(LAND))
        fill("water", WATER)
        line("waterway", WATER)
        fill("landcover_ice_shelf", ICE)
        fill("landcover_glacier", ICE)
        fill("landuse_residential", BUILT)
        fill("landcover_wood", GREEN)
        fill("landuse_park", GREEN)
        grass(style, GREEN, above = "landcover_wood")
        layer("building", PropertyFactory.fillColor(BUILDING), PropertyFactory.fillOutlineColor(BUILDING_EDGE))

        line("aeroway-taxiway", ROAD_SMALL)
        line("aeroway-runway-casing", ROAD)
        fill("aeroway-area", BUILT)
        line("aeroway-runway", ROAD_SMALL)
        fill("road_area_pier", LAND)
        line("road_pier", LAND)

        // Roads by rank: footpaths under everything, then side streets, main roads, motorways, each a step lighter.
        line("highway_path", ROAD_PATH)
        line("highway_minor", ROAD_SMALL)
        line("highway_major_casing", ROAD_EDGE)
        line("highway_major_inner", ROAD)
        line("highway_major_subtle", ROAD)
        line("highway_motorway_casing", ROAD_EDGE)
        line("highway_motorway_inner", ROAD_BIG)
        line("highway_motorway_subtle", ROAD_BIG)

        for (rail in listOf("railway_transit", "railway_minor", "railway")) {
            line(rail, ROAD_SMALL)
            line("${rail}_dashline", LAND)
        }

        line("boundary_state", BORDER_SMALL)
        line("boundary_country_z0-4", BORDER)
        line("boundary_country_z5-", BORDER)

        words("water_name", WORDS_WATER, HALO_WATER)
        words("highway_name_other", WORDS_SMALL)
        words("highway_name_motorway", WORDS_SMALL)
        for (small in listOf("place_other", "place_suburb", "place_village")) words(small, WORDS_SMALL)
        for (big in listOf("place_town", "place_city", "place_city_large", "place_state", "place_country_other", "place_country_minor", "place_country_major")) {
            words(big, WORDS)
        }
        return painted
    }

    /**
     * Grass and parks, from the style's own tiles, over the layer [above]: OpenFreeMap's grey styles
     * don't draw them. Left out without a word where the style has no such source or layer.
     */
    fun grass(style: Style, color: Int, above: String) {
        runCatching {
            if (style.getLayer(GRASS) != null || style.getSource(TILES) == null) return
            style.addLayerAbove(
                FillLayer(GRASS, TILES)
                    .withSourceLayer("landcover")
                    .withFilter(Expression.eq(Expression.get("class"), "grass"))
                    .withProperties(PropertyFactory.fillColor(color), PropertyFactory.fillOpacity(0.85f)),
                above,
            )
        }
    }

    /** The vector tiles' name in OpenFreeMap's styles, and the name of myCar's layer on them. */
    private const val TILES = "openmaptiles"
    private const val GRASS = "mycar-grass"
}
